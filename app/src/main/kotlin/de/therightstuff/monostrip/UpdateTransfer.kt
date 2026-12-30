package de.therightstuff.monostrip

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

private val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())

fun installedPackage(context: Context): PackageInfo =
    context.packageManager.getPackageInfo(context.packageName, flags)

private fun PackageInfo.identity() = ApkIdentity(packageName, versionName, longVersionCode,
    signingInfo?.apkContentsSigners.orEmpty().map { it.toCharsString() }.toSet())

class VerificationFailure : Exception()

class UpdateTransfer(private val http: OkHttpClient = client) {
    companion object {
        private val client by lazy {
            OkHttpClient.Builder().retryOnConnectionFailure(false).followRedirects(false)
                .callTimeout(30, TimeUnit.SECONDS).build()
        }
    }

    @Volatile private var call: Call? = null
    @Volatile private var cancelled = false

    fun cancel() {
        cancelled = true
        call?.cancel()
    }

    private var retryAt = 0L

    fun latest(): ReleaseResponse {
        val json = text("https://api.github.com/repos/agross/monostrip/releases/latest", 1024 * 1024)
        return ReleaseResponse(json, retryAt)
    }

    private fun text(url: String, limit: Int): String {
        val out = ByteArrayOutputStream()
        get(url, out, limit) {}
        return out.toString("UTF-8")
    }

    fun download(context: Context, offer: Offer, file: File, progress: (Long) -> Unit) {
        val sum = text(offer.url + ".sha256", 1024)
        val digest = MessageDigest.getInstance("SHA-256")
        file.parentFile!!.mkdirs()
        DigestOutputStream(file.outputStream(), digest).use {
            get(offer.url, it, 64 * 1024 * 1024, progress)
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        val valid = runCatching {
            val apk = context.packageManager.getPackageArchiveInfo(file.path, flags) ?: return@runCatching false
            verified(installedPackage(context).identity(), apk.identity(), offer, sum, hash)
        }.getOrDefault(false)
        if (!valid) throw VerificationFailure()
    }

    private fun get(url: String, out: OutputStream, limit: Int, progress: (Long) -> Unit) {
        var request = Request.Builder().url(url).header("User-Agent", "MonoStrip").build()
        repeat(2) {
            val active = http.newCall(request)
            if (limit > 1024 * 1024) active.timeout().timeout(3, TimeUnit.MINUTES)
            call = active
            if (cancelled) throw IOException()
            active.execute().use { response ->
                retryDeadline(response)?.let {
                    if (response.code != 200) throw DeferredCheck(it)
                    retryAt = it
                }
                if (response.isRedirect && request.url.host == "github.com") {
                    val link = response.header("Location") ?: throw IOException()
                    val target = request.url.resolve(link) ?: throw IOException()
                    if (!target.isHttps || target.host != "release-assets.githubusercontent.com" || target.port != 443)
                        throw IOException()
                    request = request.newBuilder().url(target).build()
                    return@use
                }
                if (response.code == 404 && url.endsWith(".sha256")) throw VerificationFailure()
                if (response.code != 200) throw IOException()
                val input = response.body!!.byteStream()
                val buffer = ByteArray(32768)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) return
                    total += count
                    if (total > limit) {
                        if (url.endsWith(".sha256")) throw VerificationFailure()
                        throw IOException()
                    }
                    out.write(buffer, 0, count)
                    progress(total)
                }
            }
        }
        throw IOException()
    }

    private fun retryDeadline(response: Response): Long? {
        val delay = response.header("Retry-After")?.let { value ->
            value.toLongOrNull()?.let { System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(it) }
                ?: runCatching { ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME)
                    .toInstant().toEpochMilli() }.getOrNull()
        }
        val reset = if (response.header("X-RateLimit-Remaining") == "0" || response.code in listOf(403, 429))
            response.header("X-RateLimit-Reset")?.toLongOrNull()?.let { TimeUnit.SECONDS.toMillis(it) }
        else null
        return listOfNotNull(delay, reset).maxOrNull()?.takeIf { it > System.currentTimeMillis() }
    }
}
