package de.therightstuff.monostrip

import android.content.*

class StopPolling : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val p = context.getSharedPreferences("strip", 0)
        if (p.getString("source", "logs") != "poll") return
        p.edit().putBoolean("auto", false).apply()
        Strip.active?.schedule()
        context.getSystemService(android.app.NotificationManager::class.java)?.cancel(Polling.ID)
        Strip.changed?.run()
    }
}
