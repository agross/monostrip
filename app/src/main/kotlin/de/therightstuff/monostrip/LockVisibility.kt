package de.therightstuff.monostrip

import android.app.Notification
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService.Ranking
import android.service.notification.StatusBarNotification

internal fun StatusBarNotification.otherProfile() = userId != -1 && user != android.os.Process.myUserHandle()

class LockVisibility(val enabled: Boolean, val allowPrivate: Boolean, val allowSilent: Boolean) {
    enum class Result { HIDE, REDACT, SHOW }

    companion object {
        const val SHOW = "lock_screen_show_notifications"
        const val PRIVATE = "lock_screen_allow_private_notifications"
        const val SILENT = "lock_screen_show_silent_notifications"
        val KEYS = arrayOf(SHOW, PRIVATE, SILENT)

        fun read(context: Context): LockVisibility {
            val hidden = LockVisibility(false, false, false)
            return try {
                val settings = context.contentResolver
                val disabled = context.getSystemService(DevicePolicyManager::class.java)
                    ?.getKeyguardDisabledFeatures(null) ?: return hidden
                LockVisibility(
                    Settings.Secure.getInt(settings, SHOW, 0) == 1 &&
                        disabled and DevicePolicyManager.KEYGUARD_DISABLE_SECURE_NOTIFICATIONS == 0,
                    Settings.Secure.getInt(settings, PRIVATE, 0) == 1 &&
                        disabled and DevicePolicyManager.KEYGUARD_DISABLE_UNREDACTED_NOTIFICATIONS == 0,
                    Settings.Secure.getInt(settings, SILENT, 0) == 1
                )
            } catch (_: SecurityException) {
                hidden
            }
        }
    }

    fun forItem(item: StatusBarNotification, rank: Ranking?): Result {
        val channel = rank?.channel ?: return Result.HIDE
        if (item.otherProfile()) return Result.HIDE
        return evaluate(item.notification.visibility, rank.lockscreenVisibilityOverride,
            channel.lockscreenVisibility, rank.importance)
    }

    fun evaluate(visibility: Int, override: Int, channel: Int, importance: Int): Result {
        if (!enabled || visibility == Notification.VISIBILITY_SECRET ||
            override == Notification.VISIBILITY_SECRET || channel == Notification.VISIBILITY_SECRET ||
            (!allowSilent && importance < NotificationManager.IMPORTANCE_DEFAULT)) return Result.HIDE
        if (override == Notification.VISIBILITY_PRIVATE || channel == Notification.VISIBILITY_PRIVATE ||
            (!allowPrivate && visibility != Notification.VISIBILITY_PUBLIC)) return Result.REDACT
        return Result.SHOW
    }
}