package de.therightstuff.monostrip;

import android.content.*;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.os.*;
import android.provider.Settings;
import android.telephony.CarrierConfigManager;
import java.io.*;
import java.util.concurrent.*;

// Main-thread state. Only the bounded, targeted SystemUI read runs on the worker.
final class AutoOffset {
    private final Context context;
    private final Runnable redraw;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Runnable measure=this::measure;
    private boolean enabled, fullRead, busy;
    private int width, generation;
    private BarBounds.Layout layout;
    String status="Waiting for status bar";

    private final ContentObserver settings=new ContentObserver(main) {
        @Override public void onChange(boolean self) { invalidate(false); }
    };
    private final BroadcastReceiver changes=new BroadcastReceiver() {
        public void onReceive(Context c,Intent intent) {
            if (!enabled) return;
            if (Intent.ACTION_TIME_TICK.equals(intent.getAction())) {
                // SystemUI updates its clock on the same broadcast. Let it lay out first.
                if (context.getSystemService(android.app.KeyguardManager.class).isKeyguardLocked()) return;
                if (!busy && !main.hasCallbacks(measure)) request();
                return;
            }
            invalidate(false);
        }
    };

    AutoOffset(Context c,Runnable redraw) {
        context=c;
        this.redraw=redraw;
        var resolver=c.getContentResolver();
        resolver.registerContentObserver(Settings.System.getUriFor(Settings.System.TIME_12_24),false,settings);
        for (String key : new String[]{"clock_seconds","icon_blacklist","carrier_info_settings_show"})
            resolver.registerContentObserver(Settings.Secure.getUriFor(key),false,settings);
        IntentFilter filter=new IntentFilter(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(CarrierConfigManager.ACTION_CARRIER_CONFIG_CHANGED);
        c.registerReceiver(changes,filter,Context.RECEIVER_NOT_EXPORTED);
    }

    static boolean granted(Context c) {
        return c.checkSelfPermission("android.permission.DUMP")==PackageManager.PERMISSION_GRANTED &&
            c.checkSelfPermission("android.permission.PACKAGE_USAGE_STATS")==PackageManager.PERMISSION_GRANTED;
    }

    void invalidate(boolean clear) {
        generation++;
        fullRead=true;
        if (clear) layout=null;
        if (enabled) request();
    }

    void setEnabled(boolean use,int displayWidth) {
        if (enabled==use && width==displayWidth) return;
        enabled=use;
        main.removeCallbacks(measure);
        if (width!=displayWidth) layout=null;
        width=displayWidth;
        generation++;
        fullRead=true;
        if (use) request();
    }

    private void request() {
        if (busy) return;
        main.removeCallbacks(measure);
        main.postDelayed(measure,300); // Coalesce events and let SystemUI finish layout.
    }

    BarBounds.Edge edge(boolean locked) {
        if (!enabled || layout==null) return null;
        return locked ? layout.locked() : layout.unlocked();
    }

    private void measure() {
        if (!enabled || busy) return;
        int token=generation, pixels=width;
        busy=true;
        boolean includeLock=fullRead;
        fullRead=false;
        worker.execute(()->{
            BarBounds.Layout result=read(pixels,includeLock);
            main.post(()->{
                busy=false;
                if (!enabled) return;
                if (token!=generation) { request(); return; }
                if (includeLock || layout==null) layout=result;
                else layout=new BarBounds.Layout(result==null ? null : result.unlocked(),layout.locked());
                redraw.run();
            });
        });
    }

    static BarBounds.Layout read(int width,boolean includeLock) {
        try {
            IBinder activity=(IBinder)Class.forName("android.os.ServiceManager")
                .getMethod("getService",String.class).invoke(null,"activity");
            if (activity==null) return null;
            ParcelFileDescriptor[] pipe=ParcelFileDescriptor.createPipe();
            try (BufferedReader in=new BufferedReader(new InputStreamReader(
                    new ParcelFileDescriptor.AutoCloseInputStream(pipe[0])))) {
                try (ParcelFileDescriptor writer=pipe[1]) {
                    String[] args={"service","com.android.systemui/.SystemUIService",
                        "StatusBarWindowController-0","NotificationShadeWindowControllerImpl"};
                    activity.dumpAsync(writer.getFileDescriptor(),includeLock ? args : java.util.Arrays.copyOf(args,3));
                }
                return BarBounds.read(in,width);
            }
        } catch (ReflectiveOperationException | IOException | RemoteException | RuntimeException e) {
            return null;
        }
    }

    void close() {
        setEnabled(false,0);
        context.getContentResolver().unregisterContentObserver(settings);
        context.unregisterReceiver(changes);
        worker.shutdownNow();
    }
}
