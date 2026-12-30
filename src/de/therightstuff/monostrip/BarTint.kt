package de.therightstuff.monostrip

import android.view.WindowInsetsController
import java.util.regex.*

object BarTint {
    const val PREFIX = "onSystemBarAttributesChanged displayId=0 "
    private val EVENT = Pattern.compile("^${PREFIX}appearance=(-?[0-9]+)(?: |$)")

    @JvmStatic fun parse(line: String): Boolean? {
        val match = EVENT.matcher(line)
        if (!match.find()) return null
        val flags = match.group(1).toIntOrNull() ?: return null
        return flags and WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS != 0
    }
}
