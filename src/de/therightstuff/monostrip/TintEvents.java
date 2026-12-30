package de.therightstuff.monostrip;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.util.function.Consumer;

final class TintEvents {
    static String status = "Start log access to follow SystemUI";
    private final Context context;
    private final Consumer<Boolean> tint;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean enabled;
    private volatile int generation;
    private volatile Process reader;
    private boolean started;
    boolean started() { return started; }

    TintEvents(Context context, Consumer<Boolean> tint) {
        this.context = context;
        this.tint = tint;
    }
    private void state(String value) {
        status = value;
        if (Strip.changed != null) Strip.changed.run();
    }
    void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        if (!enabled) close();
        else state("Stopped · Device logs");
    }
    // Android permits a new log session only while the app is in the foreground.
    void start() {
        if (!enabled) { state("Enable automatic color and turn off the dark background"); return; }
        if (started) return;
        if (context.checkSelfPermission("android.permission.READ_LOGS") != PackageManager.PERMISSION_GRANTED) {
            state("Grant READ_LOGS via ADB first"); return;
        }
        int uid;
        try { uid = context.getPackageManager().getApplicationInfo("com.android.systemui",0).uid; }
        catch (PackageManager.NameNotFoundException e) { state("SystemUI unavailable"); return; }
        int id = ++generation;
        started = true;
        state("Waiting · Log access unconfirmed");
        new Thread(() -> watch(id,uid),"StatusBarEvents").start();
    }
    private void watch(int id,int uid) {
        Process process = null;
        try {
            process = new ProcessBuilder("/system/bin/logcat","-b","main","-T","10000","--uid="+uid,
                "-v","raw","-e","^"+BarTint.PREFIX,"-s","CommandQueueLogger:D").start();
            synchronized (this) {
                if (id != generation) return;
                reader = process;
            }
            try (BufferedReader lines = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                Boolean last = null;
                String line;
                while (id == generation && (line=lines.readLine()) != null) {
                    Boolean dark = BarTint.parse(line);
                    if (dark == null || dark.equals(last)) continue;
                    last = dark;
                    main.post(() -> {
                        if (id != generation) return;
                        state("Active · Device logs");
                        tint.accept(dark);
                    });
                }
            }
        } catch (IOException | SecurityException ignored) {
            // Do not store system logs or automatically repeat consent prompts.
        } finally {
            if (process != null) process.destroy();
            main.post(() -> {
                if (generation != id) return;
                reader = null;
                started = false;
                state("Log access stopped · tap Start log access");
            });
        }
    }
    synchronized void close() {
        generation++;
        if (reader != null) reader.destroy();
        reader = null;
        started = false;
        state("Stopped · Device logs");
    }
}
