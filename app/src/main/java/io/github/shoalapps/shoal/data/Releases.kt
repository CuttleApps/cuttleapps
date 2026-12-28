package io.github.shoalapps.shoal.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

/** Finding, downloading and checking Cuttle Apps releases on GitHub. */
object Releases {
    data class Release(val app: ShoalApp, val build: Int, val apkUrl: String, val pageUrl: String, val channel: Channel = Channel.NIGHTLY,
        /** The APK's checksum, when the release itself says it. */
        val sha256: String? = null)

    /** How much of a download has arrived; [total] is null when the server doesn't say. */
    data class Progress(val done: Long, val total: Long?) {
        val fraction get() = if (total != null) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
    }

    private val chosenChannel get() = Channels.offered(Channel.of(io.github.shoalapps.shoal.Graph.store.settings.value.channel))

    /**
     * Where an app's releases are now. GitHub sends old addresses on after an organisation or
     * repository is renamed, but only until someone else takes the old name, so the address the
     * last check ended up at is used from then on. What's downloaded must still have our signature.
     */
    private fun repoOf(app: ShoalApp): String =
        runCatching { org.json.JSONObject(saved.getString(app.packageName, null) ?: "").getString("page") }.getOrNull()?.let(::repoIn) ?: app.repo

    /** Downloads the app's newest release in any browser. */
    fun shareLink(app: ShoalApp) = "https://github.com/${repoOf(app)}/releases/latest/download/${app.asset}"

    /** "owner/name" from a release page's address, or null if it isn't one. */
    internal fun repoIn(page: String): String? =
        Regex("""https://github\.com/([\w.-]+/[\w.-]+)/releases/.*""").matchEntire(page)?.groupValues?.get(1)

    /** The website, which moves with the GitHub organisation. */
    fun website(): String = siteOf(repoOf(Catalog.manager))
    internal fun siteOf(repo: String) = "https://${repo.substringBefore('/').lowercase()}.github.io"

    private val saved get() = io.github.shoalapps.shoal.Graph.app.getSharedPreferences("offline-releases", Context.MODE_PRIVATE)
    /** The release found by the last check, if that was for the channel chosen now. */
    fun cached(app: ShoalApp, channel: Channel = chosenChannel): Release? = runCatching {
        val o = org.json.JSONObject(saved.getString(app.packageName, null) ?: return null)
        Release(app, o.getInt("build"), o.getString("apk"), o.getString("page"), Channel.of(o.optString("channel")), o.optString("sha256").ifEmpty { null })
    }.getOrNull()?.takeIf { it.channel == channel }
    private fun remember(release: Release) {
        saved.edit().putString(release.app.packageName, org.json.JSONObject().put("build", release.build)
            .put("apk", release.apkUrl).put("page", release.pageUrl).put("channel", release.channel.key).put("sha256", release.sha256).toString()).apply()
    }

    /** The build number in a release tag like "build-23", or null for anything else. */
    fun buildOf(tagOrUrl: String): Int? = Regex("""build-(\d+)""").find(tagOrUrl)?.groupValues?.get(1)?.toIntOrNull()

    /**
     * The latest release, from the redirect github.com/…/releases/latest sends, which isn't subject
     * to the API's rate limits.
     */
    suspend fun latest(
        http: OkHttpClient,
        app: ShoalApp,
        channel: Channel = chosenChannel,
    ): Release? = withContext(Dispatchers.IO) {
        if (!NetworkPolicy.allowed()) return@withContext cached(app, channel)
        // A private app has one line of releases, whatever the channel.
        if (app.isPrivate) return@withContext PrivateApps.latest(http, app).let { Release(app, it.versionCode, it.apkUrl, "", channel, it.apkSha256.lowercase()) }.also(::remember)
        if (channel != Channel.NIGHTLY) return@withContext forChannel(http, app, channel)?.also(::remember)
        val (tag, page) = (latestTag(http, repoOf(app)) ?: latestTag(http, app.repo)) ?: return@withContext null
        val build = buildOf(tag) ?: return@withContext null
        // Asks for the APK at the release's real address, so a renamed repository costs no redirect.
        val repo = page.substringAfter("github.com/").substringBefore("/releases/")
        Release(app, build, "https://github.com/$repo/releases/download/$tag/${app.asset}", page).also(::remember)
    }

    /**
     * The tag and page of a repository's latest release. A renamed repository answers with a
     * redirect to its new name first, so those are followed rather than taken for "no release".
     */
    internal fun latestTag(http: OkHttpClient, repo: String): Pair<String, String>? {
        val client = http.newBuilder().followRedirects(false).followSslRedirects(false).build()
        var url = "https://github.com/$repo/releases/latest"
        repeat(4) {
            val page = client.newCall(Request.Builder().url(url).head().build()).execute().use { it.header("Location") } ?: return null
            val tag = page.substringAfterLast("/tag/", "")
            if (tag.isNotEmpty()) return tag to page
            url = if (page.startsWith("http")) page else "https://github.com$page"
        }
        return null
    }

    /**
     * A repository's releases from GitHub's API as JSON, and which repository that was. The API knows nothing of an
     * organisation's old name, unlike github.com, so that's asked where the [known] one went, or else the [original].
     */
    internal fun askApi(http: OkHttpClient, known: String, original: String, perPage: Int): Pair<String, String> {
        fun ask(repo: String) = http.newCall(Request.Builder().url("https://api.github.com/repos/$repo/releases?per_page=$perPage").build()).execute()
            .use { it.code to if (it.isSuccessful) it.body?.string() else null }
        val (code, answer) = ask(known)
        if (answer != null) return known to answer
        // Too many questions from this address, which another name doesn't change.
        if (code != 403 && code != 429) {
            val moved = (latestTag(http, known) ?: latestTag(http, original))?.let { (_, page) -> repoIn(page) }
            if (moved != null && moved != known) ask(moved).second?.let { return moved to it }
        }
        throw java.io.IOException("GitHub's API answered $code")
    }

    private const val LISTED = 100

    /** Beta and Stable need each build's age, which only the API gives. */
    private fun forChannel(http: OkHttpClient, app: ShoalApp, channel: Channel): Release? {
        val (repo, answer) = askApi(http, repoOf(app), app.repo, LISTED)
        val builds = org.json.JSONArray(answer).let { entries ->
            (0 until entries.length()).mapNotNull { i ->
                val e = entries.getJSONObject(i)
                val build = e.optString("tag_name").takeIf { it.matches(Regex("build-[0-9]+")) }?.let(::buildOf) ?: return@mapNotNull null
                if (e.optBoolean("draft")) return@mapNotNull null
                val published = runCatching { java.time.Instant.parse(e.optString("published_at")).toEpochMilli() }.getOrNull() ?: return@mapNotNull null
                val assets = e.optJSONArray("assets")
                val apk = assets?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.optString("name") in listOf(app.asset, app.oldAsset) }?.optString("browser_download_url") }
                PublishedBuild(build, published, e.optBoolean("prerelease"), apk, e.optString("html_url"))
            }
        }
        val pick = Channels.pick(builds, channel, System.currentTimeMillis(), listIsFull = builds.size >= LISTED) ?: return null
        val apk = pick.apkUrl ?: "https://github.com/$repo/releases/download/build-${pick.build}/${app.asset}"
        return Release(app, pick.build, apk, pick.pageUrl, channel)
    }

    /** What one build changed; [message] is null if its description doesn't say. */
    @Serializable
    data class Note(val build: Int, val message: String?, val published: Long = 0, val prerelease: Boolean = false)

    /** The notes of an app's recent builds. [Changelog] keeps them, so this isn't asked at every check. */
    suspend fun notes(http: OkHttpClient, app: ShoalApp): List<Note> = withContext(Dispatchers.IO) {
        check(NetworkPolicy.allowed()) { "Release notes need an allowed network" }
        if (app.isPrivate) return@withContext PrivateApps.latest(http, app).let { listOf(Note(it.versionCode, it.notes?.let(::releaseMessage), it.published)) }
        try {
            listed(http, app)
        } catch (e: java.io.IOException) {
            android.util.Log.w("CuttleApps", "GitHub's API gave no notes for ${app.name}, so its feed is read: $e")
            feed(http, app)
        }
    }

    /** From GitHub's API, which says the most about each build. */
    private fun listed(http: OkHttpClient, app: ShoalApp): List<Note> =
        org.json.JSONArray(askApi(http, repoOf(app), app.repo, perPage = 30).second).let { entries ->
            (0 until entries.length()).mapNotNull { index ->
                val entry = entries.getJSONObject(index)
                val build = notedBuild(entry.optString("tag_name"), entry.optBoolean("draft")) ?: return@mapNotNull null
                val published = runCatching { java.time.Instant.parse(entry.optString("published_at")).toEpochMilli() }.getOrDefault(0L)
                Note(build, releaseMessage(entry.optString("body", "")), published, entry.optBoolean("prerelease"))
            }.distinctBy { it.build }.sortedByDescending { it.build }
        }

    /** For when GitHub's API can't be reached, or has answered too many people at this address. */
    private fun feed(http: OkHttpClient, app: ShoalApp): List<Note> =
        http.newCall(Request.Builder().url("https://github.com/${repoOf(app)}/releases.atom").build()).execute().use { response ->
            check(response.isSuccessful) { "Couldn't load release notes" }
            ReleaseFeed.read(response.body?.string() ?: error("Missing release notes"))
        }

    /** The build a release's notes describe, or null if the release shouldn't be listed. */
    internal fun notedBuild(tag: String, draft: Boolean): Int? =
        tag.takeIf { it.matches(Regex("build-[0-9]+")) && !draft }?.let(::buildOf)

    /** Just the changes from a release's description, or null if it doesn't list any. */
    internal fun releaseMessage(body: String): String? = body.replace("\r\n", "\n").trim()
        .replace(notesHeading, "").trim()
        .replace(installParagraph, "")
        .trim().takeIf { it.isNotEmpty() && it != "null" }

    /** Our own heading above these already says this. */
    private val notesHeading = Regex("""^#{1,6}[ \t]+What['’]s new[ \t]*(\n|$)""", RegexOption.IGNORE_CASE)

    /** The closing "Install CuttleApps.apk below. …", which older releases have as their whole description. */
    private val installParagraph = Regex("""(^|\n[ \t]*\n)[ \t]*Install `?[\w\-]+\.apk`? below[.,][^\n]*$""")

    /** The installed build (version code), or null if the app isn't installed. */
    fun installedBuild(context: Context, app: ShoalApp): Int? = runCatching {
        PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(app.packageName, 0)).toInt()
    }.getOrNull()

    /**
     * Clears out downloads nothing needs any more: APKs no newer than what's installed, and part
     * files left behind a day ago or more. Recent ones may still be in use, or carried on from.
     */
    fun cleanUp(dir: File, installed: Map<String, Int>, now: Long) {
        for (file in dir.listFiles().orEmpty()) {
            val apk = Regex("""(.+)-(\d+)\.apk""").matchEntire(file.name)?.groupValues
            val unneeded = if (apk != null) (apk[2].toIntOrNull() ?: 0) <= (installed[apk[1]] ?: -1)
                else isPart(file) && now - file.lastModified() > 24 * 60 * 60 * 1000L
            if (unneeded) file.delete()
        }
    }

    /**
     * Where a release's APK may be, best first: the small one for this phone's processor, named like
     * CuttleTube-arm64-v8a.apk, then the one for every phone. Not every app or release has the small
     * ones, releases from before the rename only have the old name, and those after it stop having it.
     */
    internal fun downloadUrls(release: Release, abi: String?): List<String> {
        if (release.app.isPrivate) return listOf(release.apkUrl)
        val folder = release.apkUrl.substringBeforeLast('/')
        val small = if (abi.isNullOrEmpty()) emptyList() else listOfNotNull(release.app.asset, release.app.oldAsset).map { "$folder/${it.removeSuffix(".apk")}-$abi.apk" }
        return (small + release.apkUrl + listOfNotNull(release.app.asset, release.app.oldAsset).map { "$folder/$it" }).distinct()
    }

    /** How big a release's download is for this phone, or null if that can't be told. Asks for its first byte only. */
    suspend fun size(http: OkHttpClient, release: Release, abi: String? = Build.SUPPORTED_ABIS?.firstOrNull()): Long? = withContext(Dispatchers.IO) {
        for (url in downloadUrls(release, abi)) {
            http.newCall(PrivateApps.request(release.app, url).header("Range", "bytes=0-0").build()).execute().use { answer ->
                if (answer.code != 404) {
                    val total = if (answer.code == 206) answer.header("Content-Range")?.substringAfterLast('/') else answer.header("Content-Length").takeIf { answer.isSuccessful }
                    return@withContext total?.toLongOrNull()?.takeIf { it > 0 }
                }
            }
        }
        null
    }

    /**
     * Downloads a release's APK into the cache, reporting progress from 0 to 1. If the connection
     * drops it tries again by itself, and what has arrived is kept for the next try to carry on from.
     */
    suspend fun download(http: OkHttpClient, release: Release, dir: File,
        allowDownload: () -> Boolean = NetworkPolicy::downloadsAllowed,
        online: () -> Boolean = NetworkPolicy::online,
        abi: String? = Build.SUPPORTED_ABIS?.firstOrNull(),
        verified: (File) -> Boolean = { verify(io.github.shoalapps.shoal.Graph.app, it, release.app) == null },
        onCall: (okhttp3.Call) -> Unit = {},
        retryDelay: Long = 2_000,
        patience: Long = 20_000,
        onRetry: (Exception, Long) -> Unit = { _, _ -> },
        onProgress: (Progress) -> Unit): File = withContext(Dispatchers.IO) {
        val out = File(dir, "${release.app.packageName}-${release.build}.apk")
        if (out.isFile && verified(out)) return@withContext out
        // Between two networks, such as just after leaving Wi-Fi, there's none for a moment.
        var waits = 0
        while (!allowDownload()) {
            if (online() || ++waits > 5) throw Paused()
            delay(retryDelay)
        }
        // A connection can go quiet without ending, often on mobile data. Asking again soon beats waiting on it.
        val impatient = http.newBuilder().readTimeout(patience, java.util.concurrent.TimeUnit.MILLISECONDS).build()
        val part = Part(dir, release)
        part.forgetOthers()
        val urls = downloadUrls(release, abi)
        var failures = 0
        while (true) {
            val before = part.file.length()
            try {
                fetch(impatient, release.app, urls, part, allowDownload, patience, onCall, onProgress)
                break
            } catch (e: Exception) {
                // Only a transfer that can be carried on leaves anything behind.
                if (!part.resumable) part.forget()
                ensureActive()
                if (!part.resumable || e !is java.io.IOException && e !is Paused) throw e
                failures = if (part.file.length() > before) 1 else failures + 1
                if (failures > MAX_FAILURES) throw e
                onRetry(e, part.file.length())
                // The next try gets a connection of its own.
                http.connectionPool.evictAll()
                delay(retryDelay * failures)
                // Moving between networks takes a moment.
                for (wait in 1..10) if (!allowDownload()) delay(retryDelay)
                if (!allowDownload()) throw Paused()
            }
        }
        val saved = part.file.renameTo(out)
        part.forget()
        check(saved) { "Couldn't save the download" }
        out
    }

    private const val MAX_FAILURES = 4

    /** Fewer bytes than this in all the time it's given, and a connection isn't worth waiting for. */
    private const val TRICKLE = 16 * 1024

    /** Nothing may be downloaded now; [NetworkPolicy.whyNot] says why. */
    class Paused : IllegalStateException("Download paused")

    /** An unfinished download, and the server's tag for the exact file it's the start of. */
    private class Part(private val dir: File, private val release: Release) {
        val file = File(dir, "${release.app.packageName}-${release.build}.part")
        private val tagFile = File(dir, "${file.name}.tag")
        val tag: String? get() = runCatching { tagFile.readText() }.getOrNull()?.takeIf { it.isNotEmpty() }
        val resumable get() = tag != null

        fun start(tag: String?) {
            forget()
            if (tag != null) tagFile.writeText(tag)
        }

        fun forget() {
            tagFile.delete()
            file.delete()
        }

        /** Unfinished downloads of this app's other builds. */
        fun forgetOthers() {
            dir.listFiles().orEmpty()
                .filter { it.name.startsWith("${release.app.packageName}-") && isPart(it) && it != file && it != tagFile }
                .forEach { it.delete() }
        }
    }

    private fun isPart(file: File) = file.name.endsWith(".part") || file.name.endsWith(".part.tag")

    /** Drops an app's unfinished download, for one you cancelled. */
    fun forgetPart(dir: File, app: ShoalApp) {
        dir.listFiles().orEmpty().filter { it.name.startsWith("${app.packageName}-") && isPart(it) }.forEach { it.delete() }
    }

    /** One go at downloading into [part], carrying on from what it holds if the server still has that same file. */
    private suspend fun fetch(http: OkHttpClient, app: ShoalApp, urls: List<String>, part: Part, allowDownload: () -> Boolean, patience: Long,
        onCall: (okhttp3.Call) -> Unit, onProgress: (Progress) -> Unit) = coroutineScope {
        fun get(from: Long): okhttp3.Response {
            fun ask(url: String) = http.newCall(
                PrivateApps.request(app, url).apply { if (from > 0) header("Range", "bytes=$from-") }.build(),
            ).also(onCall).execute()
            var answer = ask(urls.first())
            for (next in urls.drop(1)) {
                if (answer.code != 404) break
                answer.close()
                answer = ask(next)
            }
            return answer
        }
        val tag = part.tag
        var done = if (tag != null) part.file.length() else 0L
        var answer = get(done)
        if (done > 0) {
            val same = answer.code == 206 && answer.header("ETag") == tag && answer.header("Content-Range")?.startsWith("bytes $done-") == true
            if (!same) {
                // A different file by now, or one that can't be continued: from the start again.
                if (answer.code == 206 || answer.code == 416) {
                    answer.close()
                    part.forget()
                    answer = get(0)
                }
                done = 0
            }
        }
        answer.use { resp ->
            check(resp.isSuccessful) { "Download failed (${resp.code})" }
            val body = resp.body ?: error("Empty download")
            val total = body.contentLength().takeIf { it > 0 }?.plus(done)
            if (done == 0L) part.start(resp.header("ETag")?.takeIf { it.startsWith('"') && total != null && resp.header("Accept-Ranges") == "bytes" })
            java.io.FileOutputStream(part.file, true).use { sink ->
                body.byteStream().use { src ->
                    val buf = ByteArray(64 * 1024)
                    // A few bytes now and then would keep a connection that's as good as dead going for hours.
                    var since = System.nanoTime()
                    var had = done
                    while (true) {
                        ensureActive()
                        if (!allowDownload()) throw Paused()
                        val n = src.read(buf)
                        if (n < 0) break
                        sink.write(buf, 0, n)
                        done += n
                        onProgress(Progress(done, total))
                        if (System.nanoTime() - since > patience * 1_000_000) {
                            if (done - had < TRICKLE && part.resumable) throw java.io.IOException("The connection slowed to a trickle")
                            since = System.nanoTime()
                            had = done
                        }
                    }
                }
            }
        }
    }

    /**
     * Checks a downloaded APK is the app it should be and is signed with the Cuttle Apps release key.
     * Returns why not, or null when it's fine.
     */
    fun verify(context: Context, apk: File, app: ShoalApp): String? {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val info = pm.getPackageArchiveInfo(apk.path, flags) ?: return "The download isn't a valid app"
        if (info.packageName != app.packageName) return "The download is a different app (${info.packageName})"
        val certs = if (Build.VERSION.SDK_INT >= 28) {
            val s = info.signingInfo ?: return "The download isn't signed"
            if (s.hasMultipleSigners()) s.apkContentsSigners else s.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION") info.signatures
        } ?: return "The download isn't signed"
        val ok = certs.any { sha256(it.toByteArray()) == Catalog.RELEASE_CERT_SHA256 }
        return if (ok) null else "The download isn't signed by Cuttle Apps, so it wasn't installed"
    }

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02X".format(it) }
}
