package de.therightstuff.monostrip

import android.os.Process
import android.service.notification.StatusBarNotification

internal fun StatusBarNotification.otherProfile() = userId != -1 && user != Process.myUserHandle()

/** Test builds only. Retain only callback totals across snapshots. */
internal class ProfileCounts {
    class Counts {
        var posted = 0
        var active = 0
        var eligible = 0
        var recovered = 0
        var fallback = 0
        var failed = 0

        fun resetSnapshot() {
            active = 0
            eligible = 0
            recovered = 0
            fallback = 0
            failed = 0
        }

        override fun toString() = "$posted posted · $active active · $eligible eligible · $recovered recovered · " +
            "$fallback fallback · $failed failed loads"
    }

    private val personal = Counts()
    private val other = Counts()
    private val global = Counts()

    fun resetSnapshot() {
        personal.resetSnapshot()
        other.resetSnapshot()
        global.resetSnapshot()
    }

    operator fun get(item: StatusBarNotification) = when {
        item.userId == -1 -> global
        item.otherProfile() -> other
        else -> personal
    }

    override fun toString() = "\nPersonal: $personal\nOther profiles: $other" +
        if (global.active > 0 || global.posted > 0) "\nAll users: $global" else ""
}
