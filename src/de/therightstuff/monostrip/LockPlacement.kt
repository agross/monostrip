package de.therightstuff.monostrip

object LockPlacement {
    // At 560 dpi this starts just beyond the OnePlus 15 carrier label.
    const val DEFAULT_X_DP = 101

    // Transparent auto placement starts at the first icon box. Manual and pill
    // layouts retain their padded cells so existing offsets keep their meaning.
    @JvmRecord data class Row(val padding: Int, val cell: Int, val spacing: Int) {
        companion object {
            @JvmStatic fun create(automatic: Boolean, pill: Boolean, padding: Int, size: Int, stride: Int) =
                if (automatic && !pill) Row(0, size, stride - size) else Row(padding, stride, 0)
        }

        fun width(count: Int) = 2 * padding + count * cell + maxOf(0, count - 1) * spacing

        fun fit(count: Int, left: Int, end: Int): Int {
            val available = maxOf(0, end - left - 2 * padding)
            return minOf(count, (available + spacing) / (cell + spacing))
        }
    }
}
