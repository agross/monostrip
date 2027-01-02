package de.therightstuff.monostrip

import android.app.*
import android.app.admin.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.Icon
import android.view.MotionEvent
import android.view.WindowInsets

private var focused: TouchActivity? = null
private var tapped = false

class TouchActivity : Activity() {
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        focused = if (hasFocus) this else null
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // Acknowledge the tap without depending on another notification update.
        if (event.action == MotionEvent.ACTION_UP) tapped = true
        return true
    }
}

class ProfileAdmin : DeviceAdminReceiver()

class Publisher : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "posted") {
            val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
            if (manager.activeNotifications.any { it.id == 1 }) resultCode = Activity.RESULT_OK
            return
        }
        if (intent.action == "deny" || intent.action == "allow") {
            val policy = requireNotNull(context.getSystemService(DevicePolicyManager::class.java))
            val admin = ComponentName(context, ProfileAdmin::class.java)
            check(policy.setPermittedCrossProfileNotificationListeners(admin,
                if (intent.action == "deny") emptyList() else null))
            resultCode = Activity.RESULT_OK
            return
        }
        if (intent.action == "prepareTap") {
            if (focused == null) return
            tapped = false
            publish(context, "post")
            resultCode = Activity.RESULT_OK
            return
        }
        if (intent.action == "hideBar" || intent.action == "showBar") {
            val controller = focused?.window?.insetsController ?: return
            val bars = WindowInsets.Type.statusBars()
            if (intent.action == "hideBar") controller.hide(bars) else controller.show(bars)
            resultCode = Activity.RESULT_OK
            return
        }
        if (intent.action == "tapped") {
            resultCode = if (tapped) Activity.RESULT_OK else Activity.RESULT_CANCELED
            return
        }
        publish(context, requireNotNull(intent.action))
        resultCode = Activity.RESULT_OK
    }
}

private fun publish(context: Context, mode: String) {
    val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
    if (mode == "clear") return manager.cancelAll()
    val quiet = mode == "ambient"
    val channel = if (quiet) "ambient" else "visible"
    val importance = if (quiet) NotificationManager.IMPORTANCE_MIN else NotificationManager.IMPORTANCE_DEFAULT
    manager.createNotificationChannel(NotificationChannel(channel, channel, importance).apply {
        setSound(null, null)
    })

    fun icon(vertical: Boolean): Icon {
        val bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (vertical) canvas.rotate(90f, 24f, 24f)
        canvas.drawRect(2f, 18f, 46f, 30f, Paint().apply { color = Color.WHITE })
        return Icon.createWithBitmap(bitmap)
    }

    val builder = Notification.Builder(context, channel)
        .setContentTitle("Synthetic").setSmallIcon(icon(mode == "update"))
        .setVisibility(Notification.VISIBILITY_PUBLIC)
    when (mode) {
        "resource" -> builder.setSmallIcon(R.drawable.work_bar)
        "original" -> builder.addExtras(android.os.Bundle().apply {
            putParcelable("oplus_small_icon", Icon.createWithResource(context, R.drawable.work_bar))
        })
        "unqualified", "missing" -> builder.addExtras(android.os.Bundle().apply {
            val id = if (mode == "missing") 0x7fffffff else R.drawable.work_bar
            putParcelable("oplus_small_icon", Icon.createWithResource("", id))
        })
        "group" -> builder.setGroup("group").setGroupSummary(true)
        "child" -> builder.setGroup("group")
        "private" -> builder.setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(Notification.Builder(context, channel).setSmallIcon(icon(true)).build())
        "secret" -> builder.setVisibility(Notification.VISIBILITY_SECRET)
        "fallback" -> builder.addExtras(android.os.Bundle().apply {
            putParcelable("oplus_small_icon", Icon.createWithContentUri("content://invalid/icon"))
        })
        "post", "update", "ambient" -> Unit
        else -> error("Unknown fixture")
    }
    manager.notify(if (mode == "child") 2 else 1, builder.build())
}
