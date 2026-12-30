package de.therightstuff.monostrip

object TintTest {
    private fun check(line: String, expected: Boolean?) {
        check(BarTint.parse(line) == expected) { line }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val prefix = "onSystemBarAttributesChanged displayId=0 appearance="
        check(prefix + "0 packageName=test", false)
        check(prefix + "8 packageName=test", true)
        check(prefix + "16", false)
        check(prefix + "24", true)
        check(prefix + "-1", true)
        check(prefix + "8x", null)
        check(prefix + "2147483648", null)
        check(prefix.replace("displayId=0", "displayId=1") + "8", null)
        check("unrelated appearance=8", null)
        println("9 event parsing checks passed")
    }
}
