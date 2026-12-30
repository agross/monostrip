package de.therightstuff.monostrip

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/** Supplies a window token only. Notification data stays in Strip. */
class LockOverlay : AccessibilityService() {
    companion object {
        @JvmField var connected: LockOverlay? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = this
        notifyConnection()
    }

    private fun disconnect() {
        if (connected !== this) return
        connected = null
        notifyConnection()
    }

    private fun notifyConnection() {
        Strip.active?.overlayChanged()
        Strip.changed?.run()
    }

    override fun onUnbind(intent: Intent): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}
