package io.github.shoalapps.shoal

import io.github.shoalapps.shoal.data.Attempt
import io.github.shoalapps.shoal.data.Catalog
import io.github.shoalapps.shoal.data.Checksum
import io.github.shoalapps.shoal.data.Releases
import io.github.shoalapps.shoal.data.UpdateHistory
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ChecksumTest {
    @get:Rule val dir = TemporaryFolder()

    private val abc = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val other = "0".repeat(64)
    private val release = Releases.Release(Catalog.video, 9, "https://github.com/ShoalApps/angelfish/releases/download/build-9/Angelfish.apk", "")
    private val api = "https://api.github.com/repos/ShoalApps/angelfish/releases/tags/build-9"
    private val page = "https://github.com/ShoalApps/angelfish/releases/expanded_assets/build-9"
    private fun file() = dir.newFile().apply { writeText("abc") }

    private fun github(vararg answers: Pair<String, String>) = OkHttpClient.Builder().addInterceptor { chain ->
        val answer = answers.toMap()[chain.request().url.toString()]
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_2).message("").code(if (answer == null) 403 else 200).body(answer.orEmpty().toResponseBody()).build()
    }.build()

    private fun json(vararg files: Pair<String, String?>) =
        files.joinToString(",", """{"assets":[""", "]}") { (name, sum) -> """{"name":"$name","digest":${sum?.let { "\"sha256:$it\"" }}}""" }

    @Test fun aDownloadIsComparedWithWhatGitHubPublishes() = runBlocking {
        val http = github(api to json("CuttleTube.apk" to other, "CuttleTube-arm64-v8a.apk" to abc))
        assertEquals(Checksum.Result(abc, matched = true), Checksum.check(http, release, file()))
    }

    @Test fun anotherFileIsTurnedDown() {
        val http = github(api to json("CuttleTube.apk" to other))
        val e = assertThrows(Checksum.Mismatch::class.java) { runBlocking { Checksum.check(http, release, file()) } }
        assertEquals(Checksum.WRONG, e.message)
    }

    @Test fun theReleasePageIsReadWhenTheApiSaysNothing() = runBlocking {
        val html = """<li><a href="/ShoalApps/angelfish/releases/download/build-9/CuttleTube.apk">CuttleTube.apk</a><span>sha256:$abc</span></li>"""
        assertTrue(Checksum.check(github(page to html), release, file()).matched)
    }

    @Test fun withoutAPublishedChecksumItSaysSo() = runBlocking {
        assertEquals(Checksum.Result(abc, matched = false), Checksum.check(github(), release, file()))
        // One app file has none, and this may be that one.
        assertEquals(emptySet<String>(), Checksum.fromApi(json("CuttleTube.apk" to other, "CuttleTube-x86.apk" to null)))
        assertEquals(setOf(other), Checksum.fromApi(json("CuttleTube.apk" to other, "notes.txt" to null)))
        assertEquals(emptySet<String>(), Checksum.fromPage("<html>Something else</html>"))
    }

    @Test fun theHistoryKeepsIt() {
        val result = Checksum.Result(abc, matched = true)
        assertEquals(result, UpdateHistory.success(Catalog.video, Attempt(8, 9, 0, checksum = result), 9, 1).checksum)
        assertEquals("ba78 16bf 8f01", Checksum.grouped(abc).take(14))
    }
}
