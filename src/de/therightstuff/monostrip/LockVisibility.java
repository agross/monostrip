package de.therightstuff.monostrip;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.admin.DevicePolicyManager;
import android.content.Context;
import android.provider.Settings;
import android.service.notification.NotificationListenerService.Ranking;
import android.service.notification.StatusBarNotification;

final class LockVisibility {
    static final String SHOW="lock_screen_show_notifications";
    static final String PRIVATE="lock_screen_allow_private_notifications";
    static final String SILENT="lock_screen_show_silent_notifications";
    static final String[] KEYS={SHOW,PRIVATE,SILENT};
    enum Result { HIDE, REDACT, SHOW }

    final boolean enabled, allowPrivate, allowSilent;

    LockVisibility(boolean enabled,boolean allowPrivate,boolean allowSilent) {
        this.enabled=enabled;
        this.allowPrivate=allowPrivate;
        this.allowSilent=allowSilent;
    }

    static LockVisibility read(Context context) {
        try {
            var settings=context.getContentResolver();
            int disabled=context.getSystemService(DevicePolicyManager.class).getKeyguardDisabledFeatures(null);
            return new LockVisibility(
                Settings.Secure.getInt(settings,SHOW,0)==1 &&
                    (disabled & DevicePolicyManager.KEYGUARD_DISABLE_SECURE_NOTIFICATIONS)==0,
                Settings.Secure.getInt(settings,PRIVATE,0)==1 &&
                    (disabled & DevicePolicyManager.KEYGUARD_DISABLE_UNREDACTED_NOTIFICATIONS)==0,
                Settings.Secure.getInt(settings,SILENT,0)==1);
        } catch (SecurityException e) {
            return new LockVisibility(false,false,false);
        }
    }

    Result forItem(StatusBarNotification item, Ranking rank) {
        if (rank==null || rank.getChannel()==null ||
            (item.getUserId()!=-1 && !android.os.Process.myUserHandle().equals(item.getUser()))) return Result.HIDE;
        return evaluate(item.getNotification().visibility,rank.getLockscreenVisibilityOverride(),
            rank.getChannel().getLockscreenVisibility(),rank.getImportance());
    }

    Result evaluate(int visibility,int override,int channel,int importance) {
        if (!enabled || visibility==Notification.VISIBILITY_SECRET ||
            override==Notification.VISIBILITY_SECRET || channel==Notification.VISIBILITY_SECRET ||
            (!allowSilent && importance<NotificationManager.IMPORTANCE_DEFAULT)) return Result.HIDE;
        if (override==Notification.VISIBILITY_PRIVATE || channel==Notification.VISIBILITY_PRIVATE ||
            (!allowPrivate && visibility!=Notification.VISIBILITY_PUBLIC)) return Result.REDACT;
        return Result.SHOW;
    }
}
