package de.therightstuff.monostrip

import android.content.SharedPreferences

object VerticalOffsets {
    const val INSIDE = 13
    const val BELOW = 44

    fun initialLandscape(portrait: Int) = if (portrait == INSIDE) 9 else portrait

    fun read(prefs: SharedPreferences, landscape: Boolean): Int {
        val portrait = prefs.getInt("y", BELOW)
        return if (landscape) prefs.getInt("landscapeY", initialLandscape(portrait)) else portrait
    }
}
