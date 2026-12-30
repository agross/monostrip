package de.therightstuff.monostrip

object LockPlacement {
    // At 560 dpi this starts just beyond the OnePlus 15 carrier label.
    const val DEFAULT_X_DP = 101

    data class Cutout(val left: Int, val top: Int, val right: Int, val bottom: Int, val onLeft: Boolean = false)
    data class Position(val x: Int, val count: Int)

    // Transparent auto placement starts at the first icon box. Manual and pill
    // layouts retain their padded cells so existing offsets keep their meaning.
    data class Row(val padding: Int, val cell: Int, val spacing: Int) {
        companion object {
            fun create(automatic: Boolean, pill: Boolean, padding: Int, size: Int, stride: Int) =
                if (automatic && !pill) Row(0, size, stride - size) else Row(padding, stride, 0)
        }

        fun width(count: Int) = 2 * padding + count * cell + maxOf(0, count - 1) * spacing

        fun place(count: Int, manual: Int, edge: BarBounds.Edge?, gap: Int,
                  width: Int, navLeft: Int, navRight: Int, top: Int, height: Int,
                  cutouts: List<Cutout>, clearance: Int): Position {
            var left = maxOf(navLeft, edge?.let { it.right + gap } ?: manual)
            var end = minOf(width - navRight, edge?.limit ?: width)
            for (cutout in cutouts) {
                if (cutout.bottom <= top || cutout.top >= top + height) continue
                if (cutout.onLeft || cutout.right <= left) {
                    left = maxOf(left, cutout.right + clearance)
                } else {
                    end = minOf(end, cutout.left - clearance)
                }
            }
            return Position(left, fit(count, left, end))
        }

        fun fit(count: Int, left: Int, end: Int): Int {
            val available = maxOf(0, end - left - 2 * padding)
            return minOf(count, (available + spacing) / (cell + spacing))
        }
    }
}