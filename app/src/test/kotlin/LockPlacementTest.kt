package de.therightstuff.monostrip

class LockPlacementTest {
    private fun check(expected: Int, actual: Int) {
        check(actual == expected) { actual }
    }

    @org.junit.Test
    fun landscapeDefaults() {
        check(9, VerticalOffsets.initialLandscape(13))
        check(44, VerticalOffsets.initialLandscape(44))
        check(17, VerticalOffsets.initialLandscape(17))
    }

    @org.junit.Test
    fun landscapeBounds() {
        val row = LockPlacement.Row(5, 20, 0)
        fun place(camera: LockPlacement.Cutout? = null, y: Int = 10, edge: BarBounds.Edge? = null) =
            row.place(5, 8, edge, 4, 140, 10, 20, y, 22, listOfNotNull(camera), 4)
        val left = LockPlacement.Cutout(0, 31, 26, 60, onLeft = true)
        val right = LockPlacement.Cutout(84, 5, 140, 60)
        check(place() == LockPlacement.Position(10, 5))
        check(place(left) == LockPlacement.Position(30, 4))
        check(place(left.copy(left = 12)) == place(left))
        check(place(left, 9) == place())
        check(place(right) == LockPlacement.Position(10, 3))
        check(place(right.copy(left = 83)).count == 2)
        check(place(right, 60) == place())
        check(place(right, edge = BarBounds.Edge(46, 100)) == LockPlacement.Position(50, 1))
        check(place(right, edge = BarBounds.Edge(47, 100)).count == 0)
        check(place(edge = BarBounds.Edge(46, 79)).count == 0)
        check(place(LockPlacement.Cutout(44, 0, 65, 50)).count == 1)
    }

    @org.junit.Test
    fun placeLockIcons() {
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
    }
}
