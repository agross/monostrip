package de.therightstuff.monostrip;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

public class Main extends Activity {
    SharedPreferences p;
    LinearLayout body;
    TextView stats, tintLabel;
    Button listener,overlay,sourceAction,lockButton;
    TextView lockInfo;
    Switch autoSwitch;
    TextView sourceHelp, readerStatus, intervalLabel;
    Button quickAction;
    SeekBar intervalBar;
    final int mint=0xFF99EAD4, muted=0xFFABBCB8, white=0xFFF2F7F6;
    int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    TextView text(String s,int size,int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setPadding(0,dp(6),0,dp(6));
        body.addView(t); return t;
    }
    Button button(String s,Runnable action) {
        Button b = new Button(this); b.setText(s); b.setAllCaps(false);
        b.setTextColor(mint); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF213432));
        b.setOnClickListener(v->action.run()); body.addView(b,-1,dp(52)); return b;
    }
    void toggle(String key,String label,boolean def) {
        Switch s = new Switch(this); s.setText(label); s.setTextSize(16); s.setTextColor(white);
        if (key.equals("auto")) autoSwitch=s;
        s.setChecked(p.getBoolean(key,def));
        s.setOnCheckedChangeListener((v,on)->{p.edit().putBoolean(key,on).apply(); update();});
        body.addView(s,-1,dp(46));
    }
    void slider(String key,String title,int min,int max,int def) {
        TextView t=text("",15,white);
        SeekBar bar=new SeekBar(this); bar.setMin(min); bar.setMax(max);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b,int v,boolean user) {
                t.setText(title+"    "+v+(key.equals("count")?"":" dp"));
                if (user) { p.edit().putInt(key,v).apply(); update(); }
            }
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
        bar.setProgress(p.getInt(key,def));
        t.setText(title+"    "+bar.getProgress()+(key.equals("count")?"":" dp"));
        body.addView(bar,-1,dp(36));
    }
    void update() { if (Strip.active!=null) Strip.active.schedule(); }
    void chooseSource() {
        RadioGroup group=new RadioGroup(this);
        String[] keys={"logs","shizuku","poll"};
        String[] names={"Device logs · READ_LOGS","Shizuku · SystemUI events","Polling · DUMP"};
        for (int i=0;i<keys.length;i++) {
            RadioButton radio=new RadioButton(this);
            radio.setText(names[i]); radio.setTextColor(white); radio.setTextSize(15);
            radio.setId(View.generateViewId());
            radio.setTag(keys[i]);
            group.addView(radio,-1,dp(43));
            if (keys[i].equals(p.getString("source","logs"))) group.check(radio.getId());
        }
        group.setOnCheckedChangeListener((g,id)->{
            String key=(String)g.findViewById(id).getTag();
            p.edit().putString("source",key).apply();
            permissions(); update();
            if (key.equals("poll") && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},8);
        });
        body.addView(group);
        intervalLabel=text("",15,white);
        intervalBar=new SeekBar(this);
        intervalBar.setMax((Polling.MAX_MS-Polling.MIN_MS)/Polling.STEP_MS);
        intervalBar.setContentDescription("Polling interval in milliseconds");
        intervalBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar,int v,boolean user) {
                int ms=Polling.MIN_MS+v*Polling.STEP_MS;
                showInterval(ms);
                if (user) {
                    p.edit().putInt("pollMs",ms).apply();
                    update();
                }
            }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        int ms=Polling.interval(p);
        intervalBar.setProgress((ms-Polling.MIN_MS)/Polling.STEP_MS);
        showInterval(ms);
        body.addView(intervalBar,-1,dp(42));
        sourceHelp=text("",14,muted);
        sourceAction=button("",this::controlReader);
    }
    void showInterval(int ms) {
        intervalLabel.setText("Polling interval    "+ms+" ms");
        intervalBar.setStateDescription(ms+" milliseconds");
    }
    void controlReader() {
        Strip s=Strip.active;
        if (s==null) return;
        String key=p.getString("source","logs");
        if (!p.getBoolean("auto",true)) {
            autoSwitch.setChecked(true);
            return;
        }
        switch (key) {
            case "logs":
                if (s.events.started()) s.stopLogs(); else s.events.start();
                break;
            case "shizuku":
                if (s.shizuku.started()) autoSwitch.setChecked(false); else s.shizuku.authorize();
                break;
            case "poll":
                if (!Polling.allowed(this)) startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
                else autoSwitch.setChecked(false);
                break;
        }
    }
    void permissions() {
        boolean l=getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this,Strip.class));
        listener.setVisibility(l?View.GONE:View.VISIBLE);
        overlay.setVisibility(Settings.canDrawOverlays(this)?View.GONE:View.VISIBLE);
        stats.setText(Strip.stats);
        boolean connected=LockOverlay.connected!=null;
        lockButton.setText(connected ? "Disable lock screen overlay" : "Open accessibility settings");
        lockInfo.setText(connected ? (LockVisibility.read(this).enabled ?
            "Connected · Only eligible icons appear while locked." : "Connected · Lock screen notifications are disabled.") :
            "Off · Enable MonoStrip lock screen in Accessibility. The service draws icons only and cannot read the screen or control gestures.");
        autoSwitch.setChecked(p.getBoolean("auto",true));
        Strip s=Strip.active;
        String source=p.getString("source","logs");
        int showInterval=source.equals("poll") ? View.VISIBLE : View.GONE;
        intervalLabel.setVisibility(showInterval);
        intervalBar.setVisibility(showInterval);
        String status, action;
        switch (source) {
            case "shizuku":
                status=ShizukuEvents.status;
                sourceHelp.setText("Start Shizuku after reboot. Stop disconnects MonoStrip and switches to manual color.");
                action=s!=null && s.shizuku.started() ? "Stop Shizuku listener" : "Connect Shizuku";
                break;
            case "poll":
                status=Polling.status;
                sourceHelp.setText("Shorter intervals use more power. Requires DUMP and an ongoing notification. Stop switches to manual color.");
                action=!Polling.allowed(this) ? "Notification settings" :
                    s!=null && s.polling.running() ? "Stop polling" : "Disable polling";
                break;
            default:
                status=TintEvents.status;
                sourceHelp.setText("Requires READ_LOGS via ADB. Stopping closes the current session. Android may ask again when you restart.");
                action=s!=null && s.events.started() ? "Stop log access" : "Start log access";
        }
        boolean available=s!=null && p.getBoolean("enabled",true) && !p.getBoolean("pill",true)
            && Settings.canDrawOverlays(this);
        if (!available) status=s==null ? "Inactive · Notification listener unavailable" :
            !p.getBoolean("enabled",true) ? "Inactive · Strip hidden" :
            p.getBoolean("pill",true) ? "Inactive · Dark background" : "Inactive · Allow overlays";
        else if (!autoSwitch.isChecked()) { status="Stopped · Manual color"; action="Enable automatic color"; }
        readerStatus.setText(status);
        for (Button b : new Button[]{quickAction,sourceAction}) {
            b.setVisibility(available ? View.VISIBLE : View.GONE);
            b.setText(action);
        }
        tintLabel.setText(status+"\n"+Strip.tintState);
    }
    protected void onResume() { super.onResume(); Strip.changed=this::permissions; permissions(); update(); }
    protected void onPause() { Strip.changed=null; super.onPause(); }
    void preset(int x,int y,boolean pill) {
        p.edit().putInt("x",x).putInt("y",y).putInt("size",pill?16:14).putInt("count",pill?4:3)
            .putBoolean("dark",false).putBoolean("pill",pill).apply(); update(); recreate();
    }
    public void onCreate(Bundle b) {
        super.onCreate(b);
        p=getSharedPreferences("strip",0);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(0xFF101817);
        body=new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        scroll.setOnApplyWindowInsetsListener((v,in)->{
            Insets i=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            body.setPadding(dp(22),i.top+dp(32),dp(22),i.bottom+dp(28)); return in;
        });
        FrameLayout root=new FrameLayout(this);
        root.addView(scroll);
        View backdrop=new View(this);
        root.addView(backdrop,-1,0);
        root.setOnApplyWindowInsetsListener((v,in)->{
            backdrop.getLayoutParams().height=in.getInsets(WindowInsets.Type.statusBars()).top;
            backdrop.requestLayout();
            return in;
        });
        setContentView(root);
        text("MonoStrip",32,white).setTypeface(Typeface.DEFAULT_BOLD);
        stats=text("",15,mint); stats.setMinLines(2);
        readerStatus=text("",16,mint);
        quickAction=button("",this::controlReader);
        listener=button("Allow notification access",()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        overlay=button("Allow display over other apps",()->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
        toggle("enabled","Show strip",true);
        toggle("originals","Recovered icons only",false);
        text("LOCK SCREEN",12,mint).setLetterSpacing(0.12f);
        lockInfo=text("",14,muted);
        slider("lockX","Lock screen · from left",0,320,LockPlacement.DEFAULT_X_DP);
        lockButton=button("",()->{
            LockOverlay service=LockOverlay.connected;
            if (service!=null) service.disableSelf();
            else startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        });
        text("PLACEMENT",12,mint).setLetterSpacing(0.12f);
        button("Below status bar",()->preset(14,44,true));
        button("Inside status bar",()->preset(101,13,false));
        text("To hide native icons, choose Do not show in the phone’s Status bar settings.",14,muted);
        slider("x","Unlocked · from left",0,320,14);
        slider("y","From top",0,180,44);
        slider("size","Icon size",10,28,16);
        slider("count","Maximum icons",1,8,4);
        toggle("pill","Dark background",true);
        text("ICON COLOR",12,mint).setLetterSpacing(0.12f);
        toggle("auto","Automatic icon color",true);
        chooseSource();
        tintLabel=text("",14,mint);
        toggle("dark","Black icons in manual mode",false);
        button("Test light / dark status bar",()->{
            WindowInsetsController c=getWindow().getInsetsController();
            int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
            boolean light=(c.getSystemBarsAppearance() & mask)==0;
            c.setSystemBarsAppearance(light?mask:0,mask);
            backdrop.setBackgroundColor(light?Color.WHITE:Color.TRANSPARENT);
        });
        text("Portrait only. Lock screen icons follow notification privacy settings. No network access or notification history.",14,muted);
    }
}
