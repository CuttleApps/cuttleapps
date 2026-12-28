package io.github.shoalapps.shoal.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** A download's SHA-256 beside those GitHub publishes with a release. This is on top of [Releases.verify], which checks who signed it. */
object Checksum {
    /** [sum] is the download's own, in small letters. [matched] is false if GitHub's couldn't be read to compare it with. */
    @Serializable
    data class Result(val sum: String, val matched: Boolean)

    const val WRONG = "The download doesn't match the checksum on GitHub, so it was deleted and not installed"

    class Mismatch : IllegalStateException(WRONG)

    /** Compares [apk] with what's published. Throws [Mismatch] if it's none of the release's files. */
    suspend fun check(http: OkHttpClient, release: Releases.Release, apk: File): Result = withContext(Dispatchers.IO) {
        val sum = of(apk)
        release.sha256?.let { if (sum != it) throw Mismatch() else return@withContext Result(sum, matched = true) }
        val known = published(http, release)
        if (known.isNotEmpty() && sum !in known) {
            Log.w("CuttleApps", "${release.app.name}'s download has the checksum $sum, which isn't one of build ${release.build}'s")
            throw Mismatch()
        }
        Log.i("CuttleApps", if (known.isEmpty()) "No checksum to compare ${release.app.name}'s download with" else "${release.app.name}'s download matches the checksum on GitHub: $sum")
        Result(sum, known.isNotEmpty())
    }

    fun of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { source ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = source.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** In groups of four, which are easier to compare by eye. */
    fun grouped(sum: String): String = sum.chunked(4).joinToString(" ")

    /**
     * The checksums of all of a release's files, or none if GitHub can't be asked. Its API answers only so many questions
     * from one address, and doesn't know an organisation's old name, so the list on the release's page is read when it says nothing.
     */
    internal fun published(http: OkHttpClient, release: Releases.Release): Set<String> {
        // An install shouldn't have to wait long for this.
        val quick = http.newBuilder().callTimeout(20, TimeUnit.SECONDS).build()
        val (repo, tag) = Regex("""https://github\.com/([\w.-]+/[\w.-]+)/releases/download/([^/]+)/.*""").matchEntire(release.apkUrl)?.destructured ?: return emptySet()
        fun ask(url: String) = quick.newCall(Request.Builder().url(url).build()).execute().use { if (it.isSuccessful) it.body?.string() else null }
        val ways = listOf(
            "https://api.github.com/repos/$repo/releases/tags/$tag" to ::fromApi,
            "https://github.com/$repo/releases/expanded_assets/$tag" to ::fromPage,
        )
        for ((url, read) in ways) runCatching { ask(url)?.let(read) }
            .onFailure { Log.w("CuttleApps", "No checksums from $url: $it") }
            .getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }
        return emptySet()
    }

    /** None unless every app file has one, as the download could be the one without. */
    internal fun fromApi(answer: String): Set<String> {
        val files = Json.parseToJsonElement(answer).jsonObject["assets"]?.jsonArray.orEmpty().map { it.jsonObject }.filter { it.text("name")?.endsWith(".apk") == true }
        val sums = files.map { file -> file.text("digest")?.let(::sumIn) ?: return emptySet() }
        return sums.toSet()
    }

    internal fun fromPage(page: String): Set<String> {
        val files = Regex("""href="[^"]*/releases/download/[^"]+\.apk"""").findAll(page).map { it.value }.toSet().size
        val sums = SUM.findAll(page).map { it.groupValues[1].lowercase() }.toSet()
        // The same file can be there under two names, so there may be fewer sums, but never none.
        return if (files == 0) emptySet() else sums
    }

    private fun JsonObject.text(name: String) = this[name]?.jsonPrimitive?.contentOrNull
    private fun sumIn(digest: String) = SUM.matchEntire(digest)?.groupValues?.get(1)?.lowercase()
    private val SUM = Regex("""sha256:([0-9a-fA-F]{64})""")
}
