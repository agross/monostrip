package de.therightstuff.monostrip

data class ReleaseResponse(val json: String, val retryAt: Long = 0)

data class CheckState(val offer: Offer? = null, val retryAt: Long = 0, val failed: Boolean = false) {
    fun check(installed: String, now: Long, fetch: () -> ReleaseResponse): CheckState {
        val cached = offer?.takeIf { newer(it.version, installed) }
        if (now < retryAt) return CheckState(cached, retryAt, true)
        return try {
            val response = fetch()
            try {
                CheckState(selectRelease(response.json, installed), response.retryAt)
            } catch (_: RuntimeException) {
                CheckState(cached, response.retryAt, true)
            }
        } catch (e: DeferredCheck) {
            CheckState(cached, e.until, true)
        } catch (_: Exception) {
            CheckState(cached, failed = true)
        }
    }
}

data class ApkIdentity(val name: String, val version: String?, val code: Long, val signers: Set<String>)

fun verified(installed: ApkIdentity, apk: ApkIdentity, offer: Offer, checksum: String, digest: String): Boolean {
    val line = checksum.removeSuffix("\n").removeSuffix("\r")
    return digest.matches(Regex("[0-9a-f]{64}")) && line == "$digest  ${offer.file}" &&
        installed.name == apk.name && apk.version == offer.version && apk.code > installed.code &&
        installed.signers.isNotEmpty() && installed.signers == apk.signers
}

class DeferredCheck(val until: Long) : Exception()

internal enum class Notice { KEEP, CLEAR, POST }

internal fun CheckState.notice(posted: String?, enabled: Boolean): Notice = when {
    failed || offer?.version == posted -> Notice.KEEP
    offer != null && enabled -> Notice.POST
    posted != null -> Notice.CLEAR
    else -> Notice.KEEP
}
