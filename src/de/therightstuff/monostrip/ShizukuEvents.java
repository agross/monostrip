package de.therightstuff.monostrip;

import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import rikka.shizuku.Shizuku;

final class ShizukuEvents implements ServiceConnection {
    static String status = "Waiting for Shizuku";
    private final Context context;
    private final java.util.function.Consumer<Boolean> tint;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Shizuku.UserServiceArgs args;
    private boolean bound, closed, enabled;
    boolean started() { return bound; }
    private final Shizuku.OnBinderReceivedListener ready = this::connect;
    private final Shizuku.OnBinderDeadListener dead = () -> { bound=false; state("Start Shizuku to resume updates"); };
    private final Shizuku.OnRequestPermissionResultListener permission = (code,result) -> connect();

    ShizukuEvents(Context context, java.util.function.Consumer<Boolean> tint) {
        this.context=context;
        this.tint=tint;
        args=new Shizuku.UserServiceArgs(new ComponentName(context,TintService.class))
            .daemon(false).processNameSuffix("tint").version(9);
        Shizuku.addBinderDeadListener(dead,main);
        Shizuku.addRequestPermissionResultListener(permission,main);
        Shizuku.addBinderReceivedListenerSticky(ready,main);
    }
    private void state(String value) {
        status=value;
        if (Strip.changed!=null) Strip.changed.run();
    }
    void setEnabled(boolean value) {
        if (enabled==value) return;
        enabled=value;
        if (value) connect();
        else { unbind(); state("Listener paused"); }
    }
    void connect() {
        if (closed || bound || !enabled) return;
        try {
            if (!Shizuku.pingBinder()) { state("Start Shizuku to resume updates"); return; }
            if (Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED) {
                state("Authorize MonoStrip in Shizuku"); return;
            }
            state("Connecting to Shizuku");
            bound=true;
            Shizuku.bindUserService(args,this);
        } catch (RuntimeException e) { bound=false; state("Shizuku unavailable"); }
    }
    void authorize() {
        if (!Shizuku.pingBinder()) { state("Start Shizuku to resume updates"); return; }
        if (Shizuku.checkSelfPermission()!=0) Shizuku.requestPermission(7);
        else connect();
    }
    private final IBinder callback = new Binder() {
        @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code<TintService.BLACK || code>TintService.READY) return false;
            main.post(() -> event(code));
            return true;
        }
    };
    private void event(int code) {
        if (!bound || closed) return;
        if (code==TintService.FAILED) { unbind(); state("Listener stopped · reconnect"); return; }
        if (code==TintService.READY) { state("Waiting · Shizuku connected"); return; }
        if (!"Active · Shizuku".equals(status)) state("Active · Shizuku");
        if (code==TintService.BLACK || code==TintService.WHITE) tint.accept(code==TintService.BLACK);
    }
    public void onServiceConnected(ComponentName name, IBinder binder) {
        if (closed || !bound) return;
        Parcel p=Parcel.obtain();
        try {
            p.writeStrongBinder(callback);
            p.writeInt(context.getPackageManager().getApplicationInfo("com.android.systemui",0).uid);
            binder.transact(TintService.WATCH,p,null,IBinder.FLAG_ONEWAY);
        } catch (Exception e) { unbind(); state("Could not start listener"); }
        finally { p.recycle(); }
    }
    public void onServiceDisconnected(ComponentName name) { if (!bound) return; bound=false; state("Listener disconnected"); }
    private void unbind() {
        if (!bound) return;
        bound=false;
        try { Shizuku.unbindUserService(args,this,true); } catch (RuntimeException ignored) {}
    }
    void close() {
        closed=true;
        Shizuku.removeBinderReceivedListener(ready);
        Shizuku.removeBinderDeadListener(dead);
        Shizuku.removeRequestPermissionResultListener(permission);
        unbind();
    }
}
