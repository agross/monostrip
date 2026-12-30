package de.therightstuff.monostrip

import de.therightstuff.monostrip.TileMask.SIZE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TileMaskTest {
    private fun tile(background: Int, foreground: Int) = IntArray(SIZE * SIZE) { i ->
        if (i / SIZE in 16..47 && i % SIZE in 26..37) foreground else background
    }

    private fun recover(background: Int, foreground: Int) {
        val pixels = tile(background, foreground)
        for (i in pixels.indices) {
            val x = i % SIZE - 31.5
            val y = i / SIZE - 31.5
            if (x * x + y * y > 32 * 32) pixels[i] = 0
        }
        assertEquals(TileMask.Crop(12, 12, 40), TileMask.extract(pixels))
        assertEquals(255, pixels[32 * SIZE + 32] ushr 24)
        assertEquals(0, pixels[32 * SIZE + 20] ushr 24)
    }

    @Test fun lightGlyph() = recover(0xff62c7aa.toInt(), -1)
    @Test fun darkGlyph() = recover(-1, 0xff111111.toInt())
    @Test fun contrastingColors() = recover(0xffff0000.toInt(), 0xff00ff00.toInt())

    @Test fun keepsTransparentIcons() {
        assertNull(TileMask.extract(tile(0, -1)))
    }

    @Test fun keepsFlatAndLowContrastTiles() {
        val gray = 0xff222222.toInt()
        assertNull(TileMask.extract(tile(gray, gray)))
        assertNull(TileMask.extract(tile(gray, 0xff333333.toInt())))
    }

    @Test fun keepsUnevenBackgrounds() {
        val pixels = tile(0xff000000.toInt(), -1)
        pixels.fill(0xff00ff00.toInt(), 0, pixels.size / 2)
        assertNull(TileMask.extract(pixels))
    }

    @Test fun preservesAntialiasing() {
        val pixels = tile(0xff000000.toInt(), -1)
        val edge = 32 * SIZE + 25
        pixels[edge] = 0xff888888.toInt()
        assertNotNull(TileMask.extract(pixels))
        assertEquals(128, pixels[edge] ushr 24)
    }
}
