package de.therightstuff.monostrip

object PollingTest {
    private fun check(lines: String, center: Int, expected: Boolean?) {
        val result = Polling.parse(lines.reader().buffered(), center)
        check(result == expected) { result.toString() }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val regions =
            "mLastStatusBarAppearanceRegions=\n" +
                "AppearanceRegion{LIGHT_STATUS_BARS bounds=[0,0][600,2772]}\n" +
                "AppearanceRegion{ bounds=[600,0][1272,2772]}\n"
        check(regions, 300, true)
        check(regions, 600, false)
        check(regions, 1272, null)
        check("mLastStatusBarAppearanceRegions=\nother", 0, null)
        println("4 polling checks passed")
    }
}
