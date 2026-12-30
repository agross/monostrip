package de.therightstuff.monostrip;

import android.os.*;
import java.io.*;

// Non-daemon Shizuku user service. Only the icon color crosses into the app.
public final class TintService extends Binder {
    static final int WATCH = FIRST_CALL_TRANSACTION, BLACK = WATCH + 1, WHITE = WATCH + 2, FAILED = WATCH + 3, READY = WATCH + 4;
    private volatile java.lang.Process reader;

    public TintService() {}
    @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        if (code == rikka.shizuku.ShizukuApiConstants.USER_SERVICE_TRANSACTION_destroy) { shutdown(); return true; } // Shizuku destroy
        if (code != WATCH) return super.onTransact(code, data, reply, flags);
        IBinder callback = data.readStrongBinder();
        int uid = data.readInt();
        if (callback == null || uid < 0 || reader != null) return false;
        callback.linkToDeath(this::shutdown, 0);
        new Thread(() -> watch(callback,uid), "StatusBarEvents").start();
        return true;
    }
    private void shutdown() {
        java.lang.Process p = reader;
        if (p != null) p.destroy();
        System.exit(0);
    }
    private void signal(IBinder callback,int code) throws RemoteException {
        Parcel p = Parcel.obtain();
        try { callback.transact(code,p,null,FLAG_ONEWAY); } finally { p.recycle(); }
    }
    private void watch(IBinder callback, int uid) {
        try {
            reader = new ProcessBuilder("/system/bin/logcat","-b","main","-T","10000","--uid="+uid,
                "-v","raw","-e","^"+BarTint.PREFIX,"-s","CommandQueueLogger:D").start();
            try (BufferedReader lines = new BufferedReader(new InputStreamReader(reader.getInputStream()))) {
                // Replay recent filtered events for startup, then block waiting for changes.
                signal(callback,READY);
                Boolean sent = null;
                String line;
                while ((line=lines.readLine())!=null) {
                    Boolean dark = BarTint.parse(line);
                    if (dark != null && !dark.equals(sent)) {
                        signal(callback, dark ? BLACK : WHITE);
                        sent = dark;
                    }
                }
            }
        } catch (IOException | RemoteException ignored) {
        } finally {
            if (reader != null) reader.destroy();
            reader = null;
            try { signal(callback,FAILED); } catch (RemoteException ignored) {}
        }
    }
}
