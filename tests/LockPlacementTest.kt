package de.therightstuff.monostrip

object LockPlacementTest {
    private fun check(expected: Int, actual: Int) {
        check(actual == expected) { actual }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val left = Math.round(LockPlacement.DEFAULT_X_DP * 3.5f)
        val manual = LockPlacement.Row.create(false, false, 18, 49, 63)
        check(354, left)
        check(3, manual.fit(8, left, 583))
        check(1, manual.fit(1, left, 583))
        check(0, manual.fit(4, 500, 583))
        check(3, manual.fit(4, left, 579))
        check(2, manual.fit(4, left, 578))
        check(4, manual.fit(4, left, 1272))
        val transparent = LockPlacement.Row.create(true, false, 18, 49, 63)
        check(0, transparent.padding)
        check(49, transparent.cell)
        check(14, transparent.spacing)
        check(238, transparent.width(4))
        check(4, transparent.fit(8, 246, 484))
        check(3, transparent.fit(8, 246, 483))
        check(0, transparent.fit(1, 246, 294))
        check(1, transparent.fit(1, 246, 295))
        check(3, transparent.fit(8, 352, 583))
        check(288, manual.width(4))
        check(288, LockPlacement.Row.create(true, true, 18, 49, 63).width(4))
        println("18 placement checks passed")
    }
}
