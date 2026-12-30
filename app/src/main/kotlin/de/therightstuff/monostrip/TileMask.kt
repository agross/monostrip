package de.therightstuff.monostrip

import kotlin.math.abs

internal object TileMask {
    const val SIZE = 64
    data class Crop(val x: Int, val y: Int, val size: Int)

    // Sample the outer band of the tile, ignoring transparent corners.
    private fun outer(i: Int): Boolean {
        val dx = 2 * (i % SIZE) + 1 - SIZE
        val dy = 2 * (i / SIZE) + 1 - SIZE
        return dx * dx + dy * dy >= 54 * 54
    }

    private fun distance(a: Int, b: Int) = maxOf(
        abs((a shr 16 and 255) - (b shr 16 and 255)),
        abs((a shr 8 and 255) - (b shr 8 and 255)),
        abs((a and 255) - (b and 255))
    )

    // Reuse the scratch pixels for the mask. A null crop keeps the original drawable.
    fun extract(pixels: IntArray): Crop? {
        var opaque = 0
        var samples = 0
        var red = 0
        var green = 0
        var blue = 0
        for ((i, p) in pixels.withIndex()) {
            if (p ushr 24 < 240) continue
            opaque++
            if (!outer(i)) continue
            samples++
            red += p shr 16 and 255
            green += p shr 8 and 255
            blue += p and 255
        }
        if (opaque < pixels.size * 7 / 10 || samples < 100) return null
        val background = (red / samples shl 16) or (green / samples shl 8) or (blue / samples)
        var peak = 0
        var outliers = 0
        for ((i, p) in pixels.withIndex()) {
            if (p ushr 24 < 240) continue
            val contrast = distance(p, background)
            if (contrast > 20 && outer(i)) outliers++
            peak = maxOf(peak, contrast)
        }
        if (outliers * 20 > samples || peak < 64) return null

        var left = SIZE
        var top = SIZE
        var right = 0
        var bottom = 0
        var ink = 0
        for ((i, p) in pixels.withIndex()) {
            // Normalize contrast while keeping antialiased edge pixels.
            val strength = ((distance(p, background) - 16) * 255 / (peak - 16)).coerceIn(0, 255)
            val alpha = strength * (p ushr 24) / 255
            pixels[i] = (alpha shl 24) or 0xffffff
            if (alpha < 96) continue
            ink++
            left = minOf(left, i % SIZE)
            right = maxOf(right, i % SIZE)
            top = minOf(top, i / SIZE)
            bottom = maxOf(bottom, i / SIZE)
        }
        if (ink < opaque / 30 || ink > opaque / 2) return null
        val span = maxOf(right - left, bottom - top) + 1
        val size = minOf(SIZE, span + span / 4)
        return Crop(
            ((left + right + 1 - size) / 2).coerceIn(0, SIZE - size),
            ((top + bottom + 1 - size) / 2).coerceIn(0, SIZE - size),
            size
        )
    }
}
