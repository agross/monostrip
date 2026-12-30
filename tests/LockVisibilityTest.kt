package de.therightstuff.monostrip

import de.therightstuff.monostrip.LockVisibility.Result.*

object LockVisibilityTest {
    private const val NONE = -1000
    private const val SECRET = -1
    private const val PRIVATE = 0
    private const val PUBLIC = 1

    private fun check(expected: LockVisibility.Result, result: LockVisibility.Result) {
        check(expected == result) { "Expected $expected got $result" }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val allow = LockVisibility(true, true, true)
        val redact = LockVisibility(true, false, false)
        val disabled = LockVisibility(false, true, true)
        check(HIDE, disabled.evaluate(PUBLIC, NONE, NONE, 4))
        check(HIDE, allow.evaluate(SECRET, NONE, NONE, 4))
        check(HIDE, allow.evaluate(PUBLIC, SECRET, NONE, 4))
        check(HIDE, allow.evaluate(PRIVATE, NONE, SECRET, 4))
        check(HIDE, redact.evaluate(PUBLIC, NONE, NONE, 2))
        check(SHOW, allow.evaluate(PUBLIC, NONE, NONE, 2))
        check(SHOW, allow.evaluate(PRIVATE, NONE, NONE, 3))
        check(REDACT, redact.evaluate(PRIVATE, NONE, NONE, 3))
        check(SHOW, redact.evaluate(PUBLIC, NONE, NONE, 3))
        check(REDACT, allow.evaluate(PUBLIC, PRIVATE, NONE, 3))
        check(REDACT, allow.evaluate(PUBLIC, NONE, PRIVATE, 3))
        check(HIDE, allow.evaluate(SECRET, PUBLIC, PUBLIC, 3))
        println("12 lock screen checks passed")
    }
}
