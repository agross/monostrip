package de.therightstuff.monostrip;

import android.app.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.regex.*;

final class Polling {
    static final int MIN_MS=200, MAX_MS=5000, STEP_MS=100, DEFAULT_MS=800;
    static int interval(SharedPreferences prefs) {
        return Math.max(MIN_MS,Math.min(MAX_MS,prefs.getInt("pollMs", DEFAULT_MS)));
    }
    private int intervalMs;
    boolean running() { return job!=null && !job.isDone(); }
    static final int ID = 800;
    static final String CHANNEL = "polling";
    private static final Pattern REGION = Pattern.compile(
        "AppearanceRegion\\{(.*?)bounds=\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]");
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Context context;
    private final NotificationManager manager;
    private final Consumer<Boolean> tint;
    private IBinder window;
    private ScheduledFuture<?> job;
    private int generation;
    private volatile int center;
    static String status = "Polling paused";

    Polling(Context c, Consumer<Boolean> tint) {
        context=c;
        this.tint=tint;
        manager=c.getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Status bar polling",NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);
        manager.createNotificationChannel(channel);
        manager.cancel(ID);
    }
    static boolean allowed(Context c) {
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
        return nm.areNotificationsEnabled() && (channel==null || channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    private void showNotice(int ms) {
        int flags=PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent open=PendingIntent.getActivity(context,0,new Intent(context,Main.class)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),flags);
        PendingIntent stop=PendingIntent.getBroadcast(context,0,new Intent(context,StopPolling.class),flags);
        manager.notify(ID,new Notification.Builder(context,CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle("MonoStrip is polling the status bar")
            .setContentText("Checking icon color every "+ms+" ms")
            .setContentIntent(open).setDeleteIntent(stop)
            .addAction(new Notification.Action.Builder(null,"Stop polling",stop).build())
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).build());
    }
    void start(int x, int ms) {
        center=x;
        if (context.checkSelfPermission("android.permission.DUMP")!=0) {
            stop(); status="Grant DUMP via ADB to poll"; return;
        }
        if (!allowed(context)) { stop(); status="Allow notifications to start polling"; return; }
        if (running() && ms==intervalMs) return;
        try { showNotice(ms); }
        catch (SecurityException e) { stop(); status="Notification unavailable · polling paused"; return; }
        if (job!=null) job.cancel(false);
        intervalMs=ms;
        int id=++generation;
        status="Active · Polling every "+ms+" ms";
        job=worker.scheduleWithFixedDelay(() -> {
            Boolean dark=read(center);
            main.post(() -> {
                if (id!=generation) return;
                if (!allowed(context)) { stop(); status="Notifications disabled · polling paused"; tint.accept(null); }
                else tint.accept(dark);
            });
        },0,ms,TimeUnit.MILLISECONDS);
    }
    void stop() {
        if (job==null) return;
        generation++;
        job.cancel(false);
        job=null;
        manager.cancel(ID);
        status="Polling paused";
    }
    void close() { stop(); worker.shutdownNow(); }

    private Boolean read(int x) {
        try {
            if (window==null || !window.isBinderAlive())
                window=(IBinder)Class.forName("android.os.ServiceManager").getMethod("getService",String.class).invoke(null,"window");
            if (window==null) return null;
            ParcelFileDescriptor[] pipe=ParcelFileDescriptor.createPipe();
            try (BufferedReader in=new BufferedReader(new InputStreamReader(new ParcelFileDescriptor.AutoCloseInputStream(pipe[0])))) {
                try (ParcelFileDescriptor writer=pipe[1]) {
                    window.dumpAsync(writer.getFileDescriptor(),new String[]{"displays"});
                }
                Boolean result=parse(in,x);
                while (in.skip(8192)>0) {}
                return result;
            }
        } catch (ReflectiveOperationException | IOException | RemoteException | RuntimeException e) { return null; }
    }
    static Boolean parse(BufferedReader in,int x) throws IOException {
        boolean regions=false;
        String line;
        while ((line=in.readLine())!=null) {
            if (line.contains("mLastStatusBarAppearanceRegions=")) { regions=true; continue; }
            if (!regions) continue;
            Matcher m=REGION.matcher(line);
            if (!m.find()) break;
            if (Integer.parseInt(m.group(2))<=x && x<Integer.parseInt(m.group(4))
                && Integer.parseInt(m.group(3))<=0 && Integer.parseInt(m.group(5))>0)
                return m.group(1).contains("LIGHT_STATUS_BARS");
        }
        return null;
    }
}
