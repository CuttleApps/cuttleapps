package io.github.shoalapps.shoal.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Apps that aren't public. Whoever makes one gives out a code, locked with a passphrase, that says where its releases
 * are; nothing in Cuttle Apps names them. Each release is described by a small encrypted file, the manifest. What's
 * downloaded must be signed with the same key as every other Cuttle app, so a code can't bring in anyone else's.
 */
object PrivateApps {
    @Serializable
    data class Enrolment(
        val v: Int,
        val name: String,
        val packageName: String,
        val manifestUrl: String,
        /** The manifest's AES-256 key, in Base64. */
        val manifestKey: String,
        /** Lets GitHub hand over files from a private repository. Only ever sent to GitHub's API. */
        val token: String? = null,
    ) {
        // Never in a log or an error report.
        override fun toString() = "Enrolment($packageName)"
    }

    @Serializable
    data class Manifest(
        val packageName: String,
        val versionCode: Int,
        val apkUrl: String,
        val apkSha256: String,
        val notes: String? = null,
        val published: Long = 0,
    )

    enum class Problem(val message: String) {
        NOT_A_CODE("That isn't a code for a private app"),
        WRONG_PASSPHRASE("The passphrase doesn't open this code"),
        NOT_OURS("This code isn't for a Cuttle app"),
    }
    class Refused(val problem: Problem) : IllegalArgumentException(problem.message)

    /** GitHub no longer accepts the token in the code. */
    class Locked : java.io.IOException("This app's code has expired. Add it again with a new one.")

    private const val PREFIX = "shoal-enrol-1"
    private const val ROUNDS = 600_000
    private const val OURS = "io.github.shoalapps."
    private const val API = "api.github.com"
    private val MAGIC = "SPM1".toByteArray()
    private val json = Json { ignoreUnknownKeys = true }
    private val list = ListSerializer(Enrolment.serializer())

    private var prefs: SharedPreferences? = null
    private var enrolled by mutableStateOf<List<Enrolment>>(emptyList())

    val apps: List<ShoalApp> get() = enrolled.map(::appOf)

    fun init(context: Context) {
        val kept = context.getSharedPreferences("private-apps", Context.MODE_PRIVATE).also { prefs = it }
        enrolled = runCatching { json.decodeFromString(list, kept.getString("apps", null) ?: "[]") }.getOrDefault(emptyList())
    }

    internal fun appOf(e: Enrolment) = ShoalApp(e.name, e.packageName, repo = "", asset = "", description = "Added with a private code", isPrivate = true)

    /** Adds the app a code is for, or replaces what was known about it. Slow on purpose: see [open]. */
    suspend fun add(code: String, passphrase: String): ShoalApp = withContext(Dispatchers.Default) {
        val found = open(code, passphrase)
        withContext(Dispatchers.Main) { save(enrolled.filter { it.packageName != found.packageName } + found) }
        appOf(found)
    }

    fun remove(app: ShoalApp) = save(enrolled.filter { it.packageName != app.packageName })

    private fun save(now: List<Enrolment>) {
        enrolled = now
        prefs?.edit()?.putString("apps", json.encodeToString(list, now))?.apply()
    }

    /** Reads a code. The many rounds make guessing its passphrase slow. */
    internal fun open(code: String, passphrase: String): Enrolment {
        // Messaging apps like to break long lines.
        val parts = code.filterNot(Char::isWhitespace).split('.')
        if (parts.size != 4 || parts[0] != PREFIX) throw Refused(Problem.NOT_A_CODE)
        val (salt, iv, sealed) = try { parts.drop(1).map { Base64.getUrlDecoder().decode(it) } } catch (_: IllegalArgumentException) { throw Refused(Problem.NOT_A_CODE) }
        if (salt.size != 16 || iv.size != 12 || sealed.size <= 16) throw Refused(Problem.NOT_A_CODE)
        if (passphrase.isEmpty()) throw Refused(Problem.WRONG_PASSPHRASE)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(passphrase.toCharArray(), salt, ROUNDS, 256)).encoded
        val plain = try { unseal(key, iv, PREFIX.toByteArray(), sealed) } catch (_: java.security.GeneralSecurityException) { throw Refused(Problem.WRONG_PASSPHRASE) }
        val found = try { json.decodeFromString(Enrolment.serializer(), String(plain)) } catch (_: IllegalArgumentException) { throw Refused(Problem.NOT_A_CODE) }
        val keyFits = runCatching { Base64.getDecoder().decode(found.manifestKey).size == 32 }.getOrDefault(false)
        if (found.v != 1 || found.name.isBlank() || !keyFits || !secure(found.manifestUrl)) throw Refused(Problem.NOT_A_CODE)
        // A code mustn't take over an app that everyone has.
        if (!found.packageName.startsWith(OURS) || Catalog.public.any { it.packageName == found.packageName }) throw Refused(Problem.NOT_OURS)
        return found
    }

    /** The manifest is best published in Base64: GitHub's API takes some encrypted files for text, and changes them. */
    internal fun read(published: ByteArray, packageName: String, key: String): Manifest {
        val file = if (published.size >= MAGIC.size && published.copyOf(MAGIC.size).contentEquals(MAGIC)) published
            else runCatching { Base64.getMimeDecoder().decode(published) }.getOrDefault(ByteArray(0))
        check(file.size > MAGIC.size + 12 + 16 && file.copyOf(MAGIC.size).contentEquals(MAGIC)) { "The release information can't be read" }
        val iv = file.copyOfRange(MAGIC.size, MAGIC.size + 12)
        val plain = unseal(Base64.getDecoder().decode(key), iv, MAGIC + packageName.toByteArray(), file.copyOfRange(MAGIC.size + 12, file.size))
        val manifest = json.decodeFromString(Manifest.serializer(), String(plain))
        check(manifest.packageName == packageName && secure(manifest.apkUrl) && manifest.apkSha256.matches(Regex("[0-9a-fA-F]{64}"))) { "The release information is wrong" }
        return manifest
    }

    private fun unseal(key: ByteArray, iv: ByteArray, about: ByteArray, sealed: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            updateAAD(about)
            doFinal(sealed)
        }

    private fun secure(url: String) = url.toHttpUrlOrNull()?.isHttps == true

    private fun of(app: ShoalApp) = enrolled.firstOrNull { it.packageName == app.packageName }

    /** What the latest release is, from the app's manifest. */
    fun latest(http: OkHttpClient, app: ShoalApp): Manifest = latest(http, of(app) ?: error("${app.name} isn't followed any more"))

    internal fun latest(http: OkHttpClient, e: Enrolment): Manifest =
        http.newCall(request(e.manifestUrl, e.token, "application/vnd.github.raw+json")).execute().use { answer ->
            // GitHub says 404 for a private repository the token can't see.
            if (e.token != null && answer.code in listOf(401, 403, 404)) throw Locked()
            if (!answer.isSuccessful) throw java.io.IOException("The release information answered ${answer.code}")
            read(answer.body?.bytes() ?: ByteArray(0), e.packageName, e.manifestKey)
        }

    /** A request for one of [app]'s files, with what GitHub needs to hand it over. Public apps' need nothing. */
    fun request(app: ShoalApp, url: String): Request.Builder =
        if (!app.isPrivate) Request.Builder().url(url) else request(url, of(app)?.token, "application/octet-stream").newBuilder()

    /** OkHttp drops the token itself when GitHub sends the download on to another server. */
    internal fun request(url: String, token: String?, accept: String): Request = Request.Builder().url(url).header("Accept", accept).apply {
        val to = url.toHttpUrlOrNull()
        if (!token.isNullOrEmpty() && to != null && to.isHttps && to.host == API) header("Authorization", "Bearer $token")
    }.build()
}
