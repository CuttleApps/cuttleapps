package io.github.shoalapps.shoal

import io.github.shoalapps.shoal.data.Catalog
import io.github.shoalapps.shoal.data.Checksum
import io.github.shoalapps.shoal.data.PrivateApps
import io.github.shoalapps.shoal.data.PrivateApps.Problem
import io.github.shoalapps.shoal.data.Releases
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.util.Base64

/** The codes and the manifest here were made with PrivateRelease.java, the tool app makers use, and a key made only for this. */
class PrivateAppsTest {
    private val passphrase = "correct horse battery"
    private val code = "shoal-enrol-1.I_oDp_J5Api698Zq5fCqpw.bBNC2TwAvQeIDCy7.GfxdGDtFdkIe_JnQWRmQqvrC3yIyEfb7ysKjCF9eFRd0L36HMZfBy9-WDwugWzt7UMndgHXaqS-HAFdBcUkmvFsIxg1MextM1jvjPbJU9UdZRj2K4zRaW99jTPT0hTRG6Z2ruQQOTrNDJ2QDddQewbR-Xb7JFeRDenseBmdh9A108MMs0ZluPpvd3DwRQr9_OdwM_WsxvxSIUqgDEC19Y55qHdX1x4Gpb8I7uRN83EpSR5ukSWqRYjeFsjJcFcoJ9wzOWwOWbNS-8gOl5xCo94ay7cQ9LC7ijmPjA5IoPuhscmmUf2tlupsmaIcdRae_HEHajsQ"
    private val taken = "shoal-enrol-1.dM2s5pKqvuRcWMCpvVVX7g.L8RzsJCPPHYZ1zvT.FkvOB4SW4Kns6jyDGAAYCInGm84pkX6K3a89XV3A19B_F34CBJbM7G843He6UH8iWR74UcrA_kvUWHdUuC9NzUXx8L6AR_JqhrO2PqW-MFYkPxDUgOCFkkAzwwPRwbThh1odR_-rnhohwsz6uRsJIv5gfLktzMyH8ytwDGZvsPsmanrq-0-_QQqg0vRtOfHmsAzu4RSqqwLRERStaOvVzUIWXNW770X7jY-Vto5eVhtDWBv_8aZCyQGpE6w"
    private val key = "gGJhNX9Q4WRwNkSUjUJasz0I/raeBQUD8mutgpNkAc8="
    private val manifest: ByteArray = Base64.getDecoder().decode("U1BNMfkYdGfi22gGlt7+WJIXPX8ghMZxZQ1vw3ACRxoI+fIOw9EbTlRW1Jv2+d6eGrxxU3iR5d+gz2d991o57cvzWcEDopJcdiufa1m9stBHqyHjou3vle2awNFi7K7tU+jqIFTbMd2HkFLy/0PpxHqMVJL1ooFfvNrW9LtKFWb+2JY8YriJ9335oOy6Qa9JOUeS9oHum2Z41tb2+CtXhAkGVS2XCQ9PXpLfNkUrKJH0NwQm0Vd2vgJHExRi/FY2Hv5+OYH5hNM2ur2NDc6CGvIbnwoxl4cVBbr92LlqysUr12B18L8Ia6zcnL52c1LdSE80m2N0Vtu+8Ss25Qr8ZuVYe+Mx4xxpwiISfx5M8/qc3P/7kZ/y3KOm2JGglet7HaLqmiH/")
    private val app = "io.github.shoalapps.test"

    private fun problem(code: String, passphrase: String = this.passphrase) = assertThrows(PrivateApps.Refused::class.java) { PrivateApps.open(code, passphrase) }.problem

    @Test fun aCodeOpensWithItsPassphrase() {
        // Broken over lines, as a message might.
        val found = PrivateApps.open(" " + code.chunked(60).joinToString("\n") + "\n", passphrase)
        assertEquals(listOf("Test App", app, key, "test-token"), listOf(found.name, found.packageName, found.manifestKey, found.token))
        assertFalse("test-token" in found.toString())
    }

    @Test fun otherCodesAreTurnedDown() {
        assertEquals(Problem.WRONG_PASSPHRASE, problem(code, "correct horse batter"))
        assertEquals(Problem.WRONG_PASSPHRASE, problem(code, ""))
        assertEquals(Problem.NOT_A_CODE, problem("hello"))
        assertEquals(Problem.NOT_A_CODE, problem("shoal-enrol-1.!.!.!"))
        assertEquals(Problem.NOT_A_CODE, problem(code.substringBeforeLast('.') + ".AAAA"))
    }

    @Test fun aCodeCannotTakeOverAPublicApp() = assertEquals(Problem.NOT_OURS, problem(taken))

    @Test fun aManifestSaysWhatTheReleaseIs() {
        val found = PrivateApps.read(manifest, app, key)
        assertEquals(listOf(7, "https://api.github.com/repos/o/r/releases/assets/1", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"), listOf(found.versionCode, found.apkUrl, found.apkSha256))
        assertEquals("- Films\n- Shows", Releases.releaseMessage(found.notes!!))
    }

    @Test fun aManifestCanBePublishedAsText() =
        assertEquals(PrivateApps.read(manifest, app, key), PrivateApps.read((Base64.getEncoder().encodeToString(manifest) + "\n").toByteArray(), app, key))

    @Test fun aChangedOrSwappedManifestIsTurnedDown() {
        val changed = manifest.clone().also { it[40] = (it[40] + 1).toByte() }
        assertThrows(java.security.GeneralSecurityException::class.java) { PrivateApps.read(changed, app, key) }
        assertThrows(java.security.GeneralSecurityException::class.java) { PrivateApps.read(manifest, "io.github.shoalapps.other", key) }
        assertThrows(IllegalStateException::class.java) { PrivateApps.read(ByteArray(0), app, key) }
    }

    @Test fun theTokenOnlyGoesToGitHubsApi() {
        fun sent(url: String) = PrivateApps.request(url, "test-token", "*/*").header("Authorization")
        assertEquals("Bearer test-token", sent("https://api.github.com/repos/o/r/releases/assets/1"))
        for (url in listOf("http://api.github.com/a", "https://api.github.com.example.com/a", "https://example.com/api.github.com", "https://github.com/a")) assertNull(url, sent(url))
        assertNull(PrivateApps.request(Catalog.video, "https://api.github.com/a").build().header("Authorization"))
    }

    @Test fun theLatestReleaseIsAskedForWithTheToken() {
        var asked: Request? = null
        fun http(code: Int) = OkHttpClient.Builder().addInterceptor { chain ->
            asked = chain.request()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_2).message("").code(code).body(manifest.toResponseBody()).build()
        }.build()
        val enrolment = PrivateApps.open(code, passphrase)
        assertEquals(7, PrivateApps.latest(http(200), enrolment).versionCode)
        assertEquals("Bearer test-token", asked?.header("Authorization"))
        assertThrows(PrivateApps.Locked::class.java) { PrivateApps.latest(http(404), enrolment) }
    }

    @Test fun aPrivateDownloadMustMatchItsManifest() = runBlocking {
        val found = PrivateApps.read(manifest, app, key)
        val release = Releases.Release(PrivateApps.appOf(PrivateApps.open(code, passphrase)), 7, found.apkUrl, "", sha256 = found.apkSha256)
        // It has one address, so nothing else is guessed at.
        assertEquals(listOf(found.apkUrl), Releases.downloadUrls(release, "arm64-v8a"))
        val file = File.createTempFile("app", ".apk").apply { deleteOnExit() }
        file.writeText("abc")
        assertEquals(Checksum.Result(found.apkSha256, matched = true), Checksum.check(OkHttpClient(), release, file))
        file.writeText("abd")
        assertThrows(Checksum.Mismatch::class.java) { runBlocking { Checksum.check(OkHttpClient(), release, file) } }
        Unit
    }
}
