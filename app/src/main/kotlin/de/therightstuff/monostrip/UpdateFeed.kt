package de.therightstuff.monostrip

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.Strictness

data class Offer(val version: String, val notes: String) {
    val file = "monostrip-$version.apk"
    val url = "https://github.com/agross/monostrip/releases/download/$version/$file"
}

private fun components(version: String): List<Int> {
    require(version.length in 1..100)
    return version.split('.').map { part ->
        require(part.all { it in '0'..'9' })
        part.toInt()
    }
}

fun newer(version: String, installed: String): Boolean {
    val next = components(version)
    val current = components(installed)
    for (i in 0 until maxOf(next.size, current.size)) {
        val order = next.getOrElse(i) { 0 }.compareTo(current.getOrElse(i) { 0 })
        if (order != 0) return order > 0
    }
    return false
}

fun selectRelease(json: String, installed: String): Offer? {
    val release = GsonBuilder().setStrictness(Strictness.STRICT).create()
        .fromJson(json, JsonObject::class.java)
    for (flag in listOf("draft", "prerelease")) {
        val value = release.getAsJsonPrimitive(flag)
        require(value != null && value.isBoolean && !value.asBoolean)
    }
    val tag = release.getAsJsonPrimitive("tag_name")
    require(tag != null && tag.isString)
    val notes = release.get("body")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
    val offer = Offer(tag.asString, notes)
    val assets = requireNotNull(release.getAsJsonArray("assets"))
    if (!newer(offer.version, installed)) return null
    require(assets.any {
        val asset = it.asJsonObject
        asset.get("name")?.asString == offer.file && asset.get("browser_download_url")?.asString == offer.url
    })
    return offer
}
