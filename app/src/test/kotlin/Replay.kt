package de.therightstuff.monostrip

import java.io.File

object Replay {
    @JvmStatic
    fun main(args: Array<String>) {
        val seen = mutableSetOf<String>()
        for (state in File(args[0]).readText().split(Regex("State [0-9]+:"))) {
            if (state.isBlank()) continue
            val values =
                state
                    .lineSequence()
                    .filter { it.startsWith("/\\ ") }
                    .associate { line ->
                        val (key, value) = line.substring(3).split(" = ", limit = 2)
                        key to value.replace("<<", "").replace(">>", "").replace("\"", "")
                    }
            val prefs = values.getValue("prefs")
            val visibility = values.getValue("visibility")
            val importance = values.getValue("importance").toInt()
            seen.add("$prefs/$visibility/$importance")
            val p = prefs.split(", ").map(String::toBoolean)
            val v = visibility.split(", ").map(String::toInt)
            val policy = LockVisibility(p[0], p[1], p[2])
            val actual = policy.evaluate(v[0], v[1], v[2], importance)
            check(actual.name == values["result"]) {
                "Kotlin returned $actual for TLC state $state"
            }
        }
        check(seen.size == 768) { "Expected 768 inputs, got ${seen.size}" }
        println("All 768 lock policy inputs agree with Kotlin")
    }
}