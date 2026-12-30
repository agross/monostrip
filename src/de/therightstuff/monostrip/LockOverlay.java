package de.therightstuff.monostrip;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

/** Supplies a window token only. Notification data stays in Strip. */
public final class LockOverlay extends AccessibilityService {
    static LockOverlay connected;

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        connected = this;
        notifyConnection();
    }
    private void disconnect() {
        if (connected != this) return;
        connected = null;
        notifyConnection();
    }
    private void notifyConnection() {
        if (Strip.active != null) Strip.active.overlayChanged();
        if (Strip.changed != null) Strip.changed.run();
    }
    @Override public boolean onUnbind(Intent intent) {
        disconnect();
        return super.onUnbind(intent);
    }
    @Override public void onDestroy() { disconnect(); super.onDestroy(); }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}
    @Override public void onInterrupt() {}
}
