package de.therightstuff.monostrip;

import android.content.*;

public final class StopPolling extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        SharedPreferences p = context.getSharedPreferences("strip",0);
        if (!"poll".equals(p.getString("source","logs"))) return;
        p.edit().putBoolean("auto",false).apply();
        if (Strip.active != null) Strip.active.schedule();
        context.getSystemService(android.app.NotificationManager.class).cancel(Polling.ID);
        if (Strip.changed != null) Strip.changed.run();
    }
}
