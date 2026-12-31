package de.therightstuff.monostrip

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log

internal object UpdateNotice {
    private const val CHANNEL = "updates"
    private const val ID = 801
    private const val POSTED = "notifiedVersion"
    const val OPEN = "de.therightstuff.monostrip.OPEN_UPDATES"

    fun prepare(activity: Activity) {
        val prefs = Updates.store(activity)
        if (!prefs.getBoolean("askedForNotifications", false)) {
            prefs.edit().putBoolean("askedForNotifications", true).apply()
            if (activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 9)
        }
    }

    fun clear(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(ID)
        Updates.store(context).edit().remove(POSTED).apply()
    }

    fun publish(context: Context, state: CheckState) {
        val prefs = Updates.store(context)
        val posted = prefs.getString(POSTED, null)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        try {
            val enabled = manager.areNotificationsEnabled() &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
                manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
            when (state.notice(posted, enabled)) {
                Notice.KEEP -> return
                Notice.CLEAR -> return clear(context)
                Notice.POST -> Unit
            }
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT))
            val version = requireNotNull(state.offer).version
            val intent = Intent(context, Main::class.java).setAction(OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val open = PendingIntent.getActivity(context, ID, intent, PendingIntent.FLAG_IMMUTABLE)
            manager.notify(ID, Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.mono_m)
                .setContentTitle("MonoStrip $version is available")
                .setContentText("Tap to review the update")
                .setContentIntent(open).setAutoCancel(true).build())
            prefs.edit().putString(POSTED, version).apply()
        } catch (e: SecurityException) {
            Log.w("MonoStrip", "Update notification blocked by Android: ${e.javaClass.simpleName}")
        }
    }
}
