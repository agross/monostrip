package de.therightstuff.monostrip

class PollingTest {
    private fun check(lines: String, center: Int, expected: Boolean?) {
        val result = Polling.parse(lines.reader().buffered(), center)
        check(result == expected) { result.toString() }
    }

    @org.junit.Test
    fun ignoreSampleEvenAfterReturningToTheOriginalCenter() {
        val samples = Polling.Samples()
        samples.move(300)
        val pending = samples.generation
        samples.move(300)
        check(samples.generation == pending)
        samples.move(640)
        check(samples.center == 640 && samples.generation != pending)
        samples.move(300)
        check(samples.generation != pending)
    }

    @org.junit.Test
    fun choosePollingTint() {
        val regions =
            "mLastStatusBarAppearanceRegions=\n" +
                "AppearanceRegion{LIGHT_STATUS_BARS bounds=[0,0][600,2772]}\n" +
                "AppearanceRegion{ bounds=[600,0][1272,2772]}\n"
        check(regions, 300, true)
        check(regions, 600, false)
        check(regions, 1272, null)
        check("mLastStatusBarAppearanceRegions=\nother", 0, null)
    }
}
