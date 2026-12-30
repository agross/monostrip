package de.therightstuff.monostrip

// Only used during a wake transition. A delayed or missing USER_PRESENT
// broadcast must not leave the strip hidden until the next notification.
object WakeCheck {
    fun nextDelay(elapsedMs: Long): Long = when {
        elapsedMs < 2000 -> 50
        elapsedMs < 10000 -> 150
        else -> 400
    }
}
