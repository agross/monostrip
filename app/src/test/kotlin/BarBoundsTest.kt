package de.therightstuff.monostrip

class BarBoundsTest {
    private fun view(depth: Int, id: String, bounds: String, visible: String) =
        "  ".repeat(depth) +
            "android.view.View{abc $visible.ED..... ........ $bounds #7f0a0001 app:id/$id alpha=1.0 viewInfo = }\n"

    private fun check(dump: String, normal: BarBounds.Edge?, lock: BarBounds.Edge?) {
        val actual = BarBounds.read(dump.reader().buffered(), 1272)
        check(actual == BarBounds.Layout(normal, lock)) { actual }
    }

    @org.junit.Test
    fun sameSizeFlipDiscardsBothEdgesAndPendingRead() {
        val cache = BarBounds.Cache()
        cache.update(2400, 1)
        val old = BarBounds.Layout(BarBounds.Edge(90, 800), BarBounds.Edge(120, 800))
        val token = cache.generation
        check(cache.accept(token, old, true))
        check(!cache.update(2400, 1) && cache.layout == old)
        cache.update(2400, 3)
        check(cache.layout == null)
        check(!cache.accept(token, old, true))
        check(cache.layout == null)
        check(cache.accept(cache.generation, old.copy(locked = null), true))
    }

    @org.junit.Test
    fun parseBarBounds() {
        val base =
            view(1, "status_bar_start_side_container", "0,31-583,135", "V") +
                view(2, "status_bar_start_side_content", "84,0-232,104", "V")
        val clock =
            view(3, "clock_for_fake", "0,0-148,104", "V") + view(4, "clock", "0,0-148,104", "V")
        val lock =
            view(1, "keyguard_status_bar_contents", "73,31-583,135", "V") +
                view(2, "wrapper", "0,0-265,104", "V") +
                view(3, "keyguard_carrier_text", "0,0-265,104", "V") +
                view(3, "keyguard_status_bar_clock", "0,0-159,104", "I")
        val operator = view(3, "operator_name", "150,0-190,104", "V")
        check(base + clock + operator, BarBounds.Edge(274, 583), null)
        check(base + operator, BarBounds.Edge(274, 583), null)
        val container = view(1, "status_bar_start_side_container", "0,31-583,135", "V")
        check(container + view(2, "operator_name", "0,0-274,104", "V") + base.removePrefix(container) + clock,
            BarBounds.Edge(274, 583), null)
        check(base + clock + lock, BarBounds.Edge(232, 583), BarBounds.Edge(338, 583))
        check(base + clock.replaceFirst("V[.]ED".toRegex(), "G.ED"), BarBounds.Edge(84, 583), null)
        check(base + clock.replace("alpha=1.0", "alpha=0.0"), BarBounds.Edge(84, 583), null)
        check(
            base + view(3, "operator_name", "0,0-190,104", "V") + clock,
            BarBounds.Edge(274, 583),
            null,
        )
        check(
            lock
                .replace(
                    "265,104 #7f0a0001 app:id/keyguard_carrier_text alpha=1.0",
                    "265,104 #7f0a0001 app:id/keyguard_carrier_text alpha=0.0",
                )
                .replace("I.ED", "V.ED"),
            null,
            BarBounds.Edge(232, 583),
        )
        check(base + view(1, "other", "0,0-300,100", "V") + clock, null, null)
        check(base.replace("583", "1900") + clock, null, null)
        check("Permission Denial", null, null)
    }
}
