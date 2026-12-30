package de.therightstuff.monostrip;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.service.notification.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class Strip extends NotificationListenerService {
    static Strip active;
    static int shown;
    static String stats = "Waiting for notification access";
    static Runnable changed;
    private WindowManager wm;
    private LockOverlay lockHost;

    void overlayChanged() {
        if (lockHost != null && lockHost != LockOverlay.connected) hide();
        schedule();
    }
    private LinearLayout row;
    private final Handler handler = new Handler(Looper.getMainLooper());
    TintEvents events;
    ShizukuEvents shizuku;
    Polling polling;
    AutoOffset offsets;
    private Boolean lastLocked;
    private String source = "";
    private Boolean currentDark;
    static String tintState = "";
    private void onTint(Boolean dark) {
        String state = dark == null ? "Auto unavailable · using manual color" : dark ? "Automatic · black" : "Automatic · white";
        if (state.equals(tintState)) return;
        tintState = state;
        currentDark = dark;
        boolean black = dark != null ? dark : getSharedPreferences("strip",0).getBoolean("dark",false);
        if (row != null) for (int i=0; i<row.getChildCount(); i++)
            ((ImageView)row.getChildAt(i)).setColorFilter(black ? Color.BLACK : Color.WHITE, PorterDuff.Mode.SRC_IN);
        if (changed != null) changed.run();
    }
    private final Runnable render = this::refresh;
    private final android.database.ContentObserver lockSettings = new android.database.ContentObserver(handler) {
        @Override public void onChange(boolean selfChange) {
            if (active == Strip.this && keyguard.isKeyguardLocked()) {
                handler.removeCallbacks(render);
                refresh();
            }
        }
    };
    private long wakeStarted;
    private PowerManager power;
    private KeyguardManager keyguard;
    private final Runnable unlockCheck = this::checkUnlock;

    private void checkUnlock() {
        if (active != this || !power.isInteractive()) return;
        if (keyguard.isKeyguardLocked()) {
            waitForUnlock();
            return;
        }
        handler.removeCallbacks(render);
        refresh();
    }
    private void waitForUnlock() {
        if (!handler.hasCallbacks(unlockCheck)) {
            long elapsed = SystemClock.uptimeMillis() - wakeStarted;
            handler.postDelayed(unlockCheck, WakeCheck.nextDelay(elapsed));
        }
    }
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
            if (active != Strip.this) return;
            handler.removeCallbacks(unlockCheck);
            handler.removeCallbacks(render);
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction()) && !power.isInteractive()) {
                hide();
                offsets.setEnabled(false,getResources().getDisplayMetrics().widthPixels);
                report("Strip paused");
                return;
            }
            wakeStarted = SystemClock.uptimeMillis();
            refresh();
        }
    };
    public void onCreate() {
        super.onCreate();
        events = new TintEvents(this, this::onTint);
        shizuku = new ShizukuEvents(this, this::onTint);
        polling = new Polling(this, this::onTint);
        offsets = new AutoOffset(this,this::schedule);
        wm = getSystemService(WindowManager.class);
        power = getSystemService(PowerManager.class);
        keyguard = getSystemService(KeyguardManager.class);
        for (String key : LockVisibility.KEYS)
            getContentResolver().registerContentObserver(Settings.Secure.getUriFor(key),false,lockSettings);
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screen, f, RECEIVER_NOT_EXPORTED);
    }
    public void onListenerConnected() { active = this; schedule(); }
    public void onListenerDisconnected() { stop(); }
    public void onDestroy() { getContentResolver().unregisterContentObserver(lockSettings); unregisterReceiver(screen); stop(); events.close(); shizuku.close(); polling.close(); offsets.close(); super.onDestroy(); }
    private void stop() {
        offsets.setEnabled(false,0);
        handler.removeCallbacks(unlockCheck);
        handler.removeCallbacks(render);
        source=""; currentDark=null; tintState="";
        events.setEnabled(false);
        shizuku.setEnabled(false);
        hide();
        if (active == this) { active = null; report("Listener disconnected"); }
    }
    public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); offsets.invalidate(true); schedule(); }
    public void onNotificationPosted(StatusBarNotification n) { schedule(); }
    public void onNotificationRemoved(StatusBarNotification n) { schedule(); }
    public void onNotificationRankingUpdate(RankingMap m) { schedule(); }
    @Override public void onSilentStatusBarIconsVisibilityChanged(boolean hideSilent) { schedule(); }
    void schedule() {
        // Coalesce bursts without postponing the first pending frame.
        if (!handler.hasCallbacks(render)) handler.postDelayed(render, 80);
    }
    void stopLogs() {
        events.close();
        currentDark=null;
        tintState="";
        schedule();
    }
    private void report(String s) { report(s,0); }
    private void report(String s,int count) {
        stats = s;
        shown = count;
        if (changed != null) changed.run();
    }
    private void hide() {
        polling.stop();

        if (row != null) {
            try { wm.removeViewImmediate(row); }
            catch (IllegalArgumentException detached) { /* Service already unbound. */ }
            row = null;
        }
        lockHost = null;
        wm = getSystemService(WindowManager.class);
    }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private Drawable load(Icon icon) {
        if (icon == null || icon.getType() == Icon.TYPE_URI || icon.getType() == Icon.TYPE_URI_ADAPTIVE_BITMAP) return null;
        try {
            Drawable d = icon.loadDrawable(this);
            return d == null ? null : d.mutate();
        } catch (RuntimeException e) { return null; }
    }
    private boolean isOwnNotification(StatusBarNotification item) {
        if (getPackageName().equals(item.getPackageName())) return true;
        // Android posts the overlay warning on behalf of this app.
        String alert = "com.android.server.wm.AlertWindowNotification - " + getPackageName();
        return "android".equals(item.getPackageName())
            && (alert.equals(item.getTag()) || alert.equals(item.getNotification().getChannelId()));
    }
    private void refresh() {
        if (active != this) return;
        SharedPreferences p = getSharedPreferences("strip",0);
        boolean listen = p.getBoolean("enabled",true) && p.getBoolean("auto",true)
            && !p.getBoolean("pill",true) && Settings.canDrawOverlays(this);
        String next = listen ? p.getString("source","logs") : "";
        if (!next.equals(source)) {
            polling.stop();
            events.setEnabled(false);
            shizuku.setEnabled(false);
            currentDark = null;
            tintState = "";
            source = next;
            events.setEnabled(source.equals("logs"));
            shizuku.setEnabled(source.equals("shizuku"));
        }
        if (!p.getBoolean("enabled",true) || !Settings.canDrawOverlays(this)
            || !power.isInteractive()
            || getResources().getConfiguration().orientation != Configuration.ORIENTATION_PORTRAIT) {
            handler.removeCallbacks(unlockCheck);
            offsets.setEnabled(false,getResources().getDisplayMetrics().widthPixels);
            hide(); report("Strip paused"); return;
        }
        boolean locked=keyguard.isKeyguardLocked();
        WindowMetrics metrics = wm.getCurrentWindowMetrics();
        int width = metrics.getBounds().width();
        int y = dp(p.getInt("y",44));
        boolean inside=y < metrics.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top;
        boolean automatic=p.getBoolean("autoOffset",true) && inside && AutoOffset.granted(this);
        offsets.setEnabled(automatic,width);
        if (lastLocked!=null && lastLocked!=locked) offsets.invalidate(false);
        lastLocked=locked;
        BarBounds.Edge edge=offsets.edge(locked);
        int left=edge==null ? dp(locked ? p.getInt("lockX",LockPlacement.DEFAULT_X_DP) : p.getInt("x",14))
            : edge.right()+dp(p.getInt("offsetGap",0));
        offsets.status=!inside ? "Below the status bar · manual offsets" :
            edge==null ? "Using manual offsets until bounds are available" :
            (locked ? "Lock screen" : "Status bar")+" · "+Math.round(left/getResources().getDisplayMetrics().density)+" dp from left";
        // Never attach an unfiltered row to the accessibility window.
        LockOverlay target=locked ? LockOverlay.connected : null;
        if (target!=lockHost) hide();
        LockVisibility lock=locked ? LockVisibility.read(this) : null;
        if (locked) {
            waitForUnlock();
            if (target==null) { hide(); report("Lock screen overlay off"); return; }
            if (!lock.enabled) { hide(); report("Lock screen notifications disabled"); return; }
        } else handler.removeCallbacks(unlockCheck);
        StatusBarNotification[] all;
        try { all = getActiveNotifications(); } catch (RuntimeException e) { all = null; }
        if (all == null) { hide(); report("Waiting for notifications"); return; }
        ArrayList<Drawable> icons = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        RankingMap rankings = getCurrentRanking();
        Ranking rank = new Ranking();
        boolean hideSilent = getSystemService(NotificationManager.class).shouldHideSilentStatusBarIcons();
        int saved = 0, loaded = 0, eligible = 0;
        for (StatusBarNotification item : all) {
            if (isOwnNotification(item)) continue;
            boolean ranked=rankings!=null && rankings.getRanking(item.getKey(),rank);
            if (ranked) {
                if (rank.isSuspended() || rank.isAmbient()) continue;
                if ((rank.getSuppressedVisualEffects() & NotificationManager.Policy.SUPPRESSED_EFFECT_STATUS_BAR) != 0) continue;
                if (hideSilent && rank.getImportance() < NotificationManager.IMPORTANCE_DEFAULT) continue;
            }
            LockVisibility.Result decision=locked ? lock.forItem(item,ranked ? rank : null) : LockVisibility.Result.SHOW;
            if (decision==LockVisibility.Result.HIDE) continue;
            eligible++;
            Notification n = item.getNotification();
            if (decision==LockVisibility.Result.REDACT) {
                // Dynamic icons can reveal private information. Never load the private original.
                Drawable safe=n.publicVersion==null ? null : load(n.publicVersion.getSmallIcon());
                if (safe==null) safe=getDrawable(android.R.drawable.ic_lock_lock);
                if (safe!=null && seen.add(item.getUserId()+"/"+item.getPackageName())) icons.add(safe.mutate());
                continue;
            }
            Drawable d = null;
            try {
                Icon original = n.extras.getParcelable("oplus_small_icon", Icon.class);
                if (original != null) { saved++; d = load(original); if (d != null) loaded++; }
                if (d == null && !p.getBoolean("originals",false)) d = load(n.getSmallIcon());
            } catch (RuntimeException ignored) { continue; }
            if (d != null && seen.add(item.getUserId()+"/"+item.getPackageName())) icons.add(d);
        }
        int count = Math.min(icons.size(),p.getInt("count",4));
        int size = p.getInt("size",16);
        boolean pill = p.getBoolean("pill",true);
        var geometry=LockPlacement.Row.create(edge!=null,pill,dp(5),dp(size),dp(size+4));
        if (locked || edge!=null) {
            int end = edge==null ? width : edge.limit();
            DisplayCutout cutout = metrics.getWindowInsets().getDisplayCutout();
            if (cutout != null) {
                Rect camera = cutout.getBoundingRectTop();
                if (!camera.isEmpty() && y < camera.bottom && left < camera.right)
                    end = Math.min(end,camera.left - dp(4));
            }
            // Drop excess icons rather than moving the strip back over the carrier.
            count = geometry.fit(count,left,end);
            if (count==0 && !icons.isEmpty()) { hide(); report("No room at this offset"); return; }
        }
        String status = eligible+" eligible  ·  "+saved+" saved  ·  "+loaded+" recovered";
        if (count == 0) { hide(); report(status+"\nNo matching icons"); return; }
        if (locked != keyguard.isKeyguardLocked() || !power.isInteractive()) { hide(); schedule(); return; }
        if (row == null) {
            lockHost=target;
            Context host=locked ? target : this;
            wm=(WindowManager)host.getSystemService(Context.WINDOW_SERVICE);
            row=new LinearLayout(host);
            row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        row.removeAllViews();
        boolean auto = p.getBoolean("auto",true);
        boolean follow = auto && !pill;
        if (!follow) {
            currentDark = null;
            tintState = !auto ? "Manual" : "Automatic · white on dark background";
        }
        if (follow && currentDark == null) tintState = "Using manual color until an update arrives";
        boolean black = auto && pill ? false : currentDark != null ? currentDark : p.getBoolean("dark",false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(pill ? 0xEB121918 : Color.TRANSPARENT);
        bg.setCornerRadius(dp(24)); row.setBackground(bg);
        row.setPadding(geometry.padding(),dp(3),geometry.padding(),dp(3));
        for (int i=0;i<count;i++) {
            ImageView v = new ImageView(this);
            v.setImageDrawable(icons.get(i));
            v.setColorFilter(black ? Color.BLACK : Color.WHITE, PorterDuff.Mode.SRC_IN);
            v.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams cell=new LinearLayout.LayoutParams(geometry.cell(),dp(size));
            if (i>0) cell.setMarginStart(geometry.spacing());
            row.addView(v,cell);
        }
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2,-2,
            locked ? WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY :
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,flags,PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.setFitInsetsTypes(0);
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        lp.x = (locked || edge!=null) ? left : Math.min(left,Math.max(0,width-geometry.width(count)));
        lp.y = y;
        lp.alpha = Math.min(0.8f,getSystemService(android.hardware.input.InputManager.class).getMaximumObscuringOpacityForTouch());
        lp.setTitle(locked ? "MonoStripLock" : "MonoStrip");
        try {
            if (row.isAttachedToWindow()) wm.updateViewLayout(row,lp); else wm.addView(row,lp);
            if (locked) polling.stop();
            else if (source.equals("poll")) polling.start(lp.x + geometry.width(count)/2, Polling.interval(p));
            report(status,count);
        } catch (RuntimeException e) { hide(); report("Overlay unavailable · "+e.getClass().getSimpleName()); }
    }
}
