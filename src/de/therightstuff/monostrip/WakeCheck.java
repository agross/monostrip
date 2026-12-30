package de.therightstuff.monostrip;

// Only used during a wake transition. A delayed or missing USER_PRESENT
// broadcast must not leave the strip hidden until the next notification.
final class WakeCheck {
    static int nextDelay(long elapsedMs) {
        if (elapsedMs < 2000) return 50;
        if (elapsedMs < 10000) return 150;
        return 400;
    }
}
