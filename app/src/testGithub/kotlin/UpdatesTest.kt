package de.therightstuff.monostrip

import org.junit.Assert.*
import org.junit.Test
import okhttp3.ResponseBody.Companion.toResponseBody

class UpdatesTest {
    private val url = "https://github.com/agross/monostrip/releases/download/0.100.0/monostrip-0.100.0.apk"
    private val release = """{"tag_name":"0.100.0","draft":false,"prerelease":false,"body":"Changes",
        "assets":[{"name":"monostrip-0.100.0-fdroid.apk","browser_download_url":"${url.removeSuffix(".apk")}-fdroid.apk"},
        {"name":"monostrip-0.100.0.apk","browser_download_url":"$url"}]}"""

    @Test fun requireChecksumAndSameSignedUpgrade() {
        val offer = Offer("0.100.0", "")
        val installed = ApkIdentity("de.therightstuff.monostrip", "0.99", 1099, setOf("A"))
        val apk = installed.copy(version = offer.version, code = 1100)
        val hash = "a".repeat(64)
        val sum = "$hash  monostrip-0.100.0.apk\n"
        assertTrue(verified(installed, apk, offer, sum, hash))
        for (invalid in listOf(apk.copy(name = "other"), apk.copy(version = "0.101"),
            apk.copy(code = 1099), apk.copy(signers = setOf("B")), apk.copy(signers = emptySet()))) {
            assertFalse(verified(installed, invalid, offer, sum, hash))
        }
        for (bad in listOf("", "invalid", sum.replace("0.100", "0.99"), sum + sum, sum.replace(hash, "b".repeat(64)))) {
            assertFalse(verified(installed, apk, offer, bad, hash))
        }
    }

    @Test fun rateLimitHeadersBlockTheNextRequestNotTheLastSuccessfulOne() {
        val reset = System.currentTimeMillis() / 1000 + 300
        var calls = 0
        val client = okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
            calls++
            assertEquals("https://api.github.com/repos/agross/monostrip/releases/latest", chain.request().url.toString())
            okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1)
                .code(200).message("OK").header("X-RateLimit-Remaining", "0")
                .header("X-RateLimit-Reset", reset.toString())
                .body(release.toResponseBody()).build()
        }.build()
        val result = CheckState().check("0.99", 0) { UpdateTransfer(client).latest() }
        assertEquals(Offer("0.100.0", "Changes"), result.offer)
        assertEquals(reset * 1000, result.retryAt)
        result.check("0.99", reset * 1000 - 1) { UpdateTransfer(client).latest() }
        assertEquals(1, calls)
    }

    @Test fun throttledCheckKeepsCachedOfferUntilLaterDeadline() {
        val reset = System.currentTimeMillis() / 1000 + 300
        val client = okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
            okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1)
                .code(429).message("Slow down").header("Retry-After", "60")
                .header("X-RateLimit-Reset", reset.toString()).body("".toResponseBody()).build()
        }.build()
        val offer = Offer("0.99", "old")
        val result = CheckState(offer).check("0.98", 0) { UpdateTransfer(client).latest() }
        assertEquals(CheckState(offer, reset * 1000, true), result)
    }

    @Test fun cancelledTransferDoesNotStartAnotherRequest() {
        val client = okhttp3.OkHttpClient.Builder().addInterceptor { error("unexpected network access") }.build()
        val transfer = UpdateTransfer(client)
        transfer.cancel()
        assertThrows(java.io.IOException::class.java) { transfer.latest() }
    }

    @Test fun offlineRecoveryAndDeadline() {
        val cached = CheckState(Offer("0.99", ""))
        val limited = cached.check("0.98", 1) { throw DeferredCheck(500) }
        assertTrue(limited.failed)
        assertEquals(cached.offer, limited.offer)
        assertEquals(limited, limited.copy().check("0.98", 499) { fail(); ReleaseResponse(release) })
        assertEquals(cached.offer, limited.check("0.98", 500) { error("offline") }.offer)
        assertNull(limited.check("0.99", 500) { error("offline") }.offer)
        assertEquals(CheckState(Offer("0.100.0", "Changes")), limited.check("0.98", 500) { ReleaseResponse(release) })
        assertEquals(CheckState(), limited.check("0.100", 500) { ReleaseResponse(release) })
    }

    @Test fun stableReleaseOnlyFromThisProject() {
        val offer = selectRelease(release, "0.99")
        assertEquals(Offer("0.100.0", "Changes"), offer)
        assertEquals(url, offer?.url)
        assertNull(selectRelease(release, "0.100"))
        assertNull(selectRelease(release, "1"))
        for (invalid in listOf("{}", release.replace("false", "true"), release.replace("agross", "other"),
            release.replace("0.100.0", "0.100-beta"), release.replace(url, "$url.exe"))) {
            assertThrows(IllegalArgumentException::class.java) { selectRelease(invalid, "0.99") }
        }
    }
}