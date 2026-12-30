package de.therightstuff.monostrip;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

public class Main extends Activity {
    SharedPreferences p;
    LinearLayout page, body;
    TextView summary, stats, tintLabel;
    Button listener,overlay,sourceAction,lockButton;
    TextView lockInfo,offsetInfo;
    Button remeasure;
    Switch autoSwitch;
    TextView sourceHelp, readerStatus, intervalLabel;
    Button quickAction;
    SeekBar intervalBar;
    int primary, onPrimary, muted, ink, surface;
    static final Typeface SEMIBOLD = Typeface.create(Typeface.DEFAULT,600,false);
    int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    GradientDrawable rounded(int color,int radius) {
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }
    LinearLayout column() {
        LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    void group(String title) {
        body=page;
        TextView caption=text(title,12,muted);
        caption.setAccessibilityHeading(true);
        caption.setTypeface(Typeface.DEFAULT_BOLD);
        caption.setLetterSpacing(0.08f);
        caption.setPadding(dp(2),dp(18),0,dp(6));
        body=column();
        body.setPadding(dp(14),dp(6),dp(14),dp(6));
        body.setBackground(rounded(getColor(R.color.surface_container),20));
        page.addView(body,-1,-2);
    }
    void overview() {
        int foreground=getColor(R.color.on_primary_container);
        LinearLayout panel=new LinearLayout(this);
        panel.setGravity(Gravity.CENTER_VERTICAL);
        panel.setBackground(rounded(getColor(R.color.primary_container),24));
        panel.setPadding(dp(20),dp(16),dp(20),dp(16));
        page.addView(panel,-1,-2);
        body=column();
        panel.addView(body,new LinearLayout.LayoutParams(0,-2,1));
        TextView tag=text("NOTIFICATION ICONS",11,foreground);
        tag.setLetterSpacing(0.09f);
        tag.setTypeface(Typeface.DEFAULT_BOLD);
        summary=text("",23,foreground);
        summary.setTypeface(Typeface.DEFAULT_BOLD);
        stats=text("",14,foreground);
        stats.setPadding(0,0,dp(8),dp(4));
        ImageView badge=new ImageView(this);
        badge.setBackgroundResource(R.drawable.strip_badge);
        badge.setImageResource(R.drawable.mono_m);
        badge.setImageTintList(ColorStateList.valueOf(onPrimary));
        panel.addView(badge,dp(64),dp(64));
    }
    TextView text(String s,int size,int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setPadding(0,dp(6),0,dp(6));
        body.addView(t); return t;
    }
    Button button(String s,Runnable action) {
        Button b = new Button(this); b.setText(s); b.setAllCaps(false);
        b.setTextColor(onPrimary);
        b.setBackgroundTintList(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf((onPrimary & 0x00ffffff) | 0x33000000),
            rounded(primary,100),null));
        b.setMinHeight(dp(50));
        b.setPadding(dp(16),dp(10),dp(16),dp(10));
        b.setStateListAnimator(null);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
        params.setMargins(0,dp(5),0,dp(5));
        b.setOnClickListener(v->action.run()); body.addView(b,params); return b;
    }
    void toggle(String key,String label,boolean def) {
        Switch s = new Switch(this); s.setText(label); s.setTextSize(16); s.setTextColor(ink);
        s.setTypeface(SEMIBOLD);
        s.setSwitchPadding(dp(10));
        s.setMinHeight(dp(60));
        if (key.equals("auto")) autoSwitch=s;
        s.setChecked(p.getBoolean(key,def));
        s.setOnCheckedChangeListener((v,on)->{p.edit().putBoolean(key,on).apply(); update();});
        body.addView(s,-1,-2);
    }
    void slider(String key,String title,int min,int max,int def) {
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(row,-1,-2);
        TextView label=new TextView(this);
        label.setText(title);
        label.setTextSize(16);
        label.setTextColor(ink);
        label.setTypeface(SEMIBOLD);
        row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        TextView value=new TextView(this);
        value.setTextColor(primary);
        value.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(value);
        String unit=key.equals("count")?"":" dp";
        SeekBar bar=new SeekBar(this); bar.setContentDescription(title); bar.setMin(min); bar.setMax(max);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b,int v,boolean user) {
                value.setText(v+unit);
                b.setStateDescription(v+unit);
                if (user) { p.edit().putInt(key,v).apply(); update(); }
            }
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
        bar.setProgress(p.getInt(key,def));
        value.setText(bar.getProgress()+unit);
        bar.setStateDescription(value.getText());
        body.addView(bar,-1,dp(48));
    }
    void update() { if (Strip.active!=null) Strip.active.schedule(); }
    void chooseSource() {
        RadioGroup group=new RadioGroup(this);
        String[] keys={"logs","shizuku","poll"};
        String[] names={"Device logs · READ_LOGS","Shizuku · SystemUI events","Polling · DUMP"};
        for (int i=0;i<keys.length;i++) {
            RadioButton radio=new RadioButton(this);
            radio.setText(names[i]); radio.setTextColor(ink); radio.setMinHeight(dp(48)); radio.setTextSize(15);
            radio.setId(View.generateViewId());
            radio.setTag(keys[i]);
            group.addView(radio,-1,-2);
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
        intervalLabel=text("",15,primary);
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
        body.addView(intervalBar,-1,dp(48));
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
        summary.setText(Strip.shown+" shown");
        stats.setText(Strip.stats);
        boolean connected=LockOverlay.connected!=null;
        lockButton.setText(connected ? "Disable lock screen overlay" : "Open accessibility settings");
        lockInfo.setText(connected ? (LockVisibility.read(this).enabled ?
            "Connected · Only eligible icons appear while locked." : "Connected · Lock screen notifications are disabled.") :
            "Off · Enable MonoStrip lock screen in Accessibility. The service draws icons only and cannot read the screen or control gestures.");
        autoSwitch.setChecked(p.getBoolean("auto",true));
        Strip s=Strip.active;
        boolean useOffset=p.getBoolean("autoOffset",true);
        boolean granted=AutoOffset.granted(this);
        offsetInfo.setText(!useOffset ? "Using the manual left offsets." :
            !granted ? "Using manual offsets. Grant DUMP and PACKAGE_USAGE_STATS via ADB for automatic placement." :
            s==null ? "Waiting for notification access" : s.offsets.status);
        remeasure.setVisibility(useOffset && granted && s!=null ? View.VISIBLE : View.GONE);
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
        primary=getColor(R.color.primary);
        onPrimary=getColor(R.color.on_primary);
        muted=getColor(R.color.on_surface_variant);
        ink=getColor(R.color.on_surface);
        surface=getColor(R.color.surface);
        ScrollView scroll=new ScrollView(this);
        scroll.setId(R.id.settings_scroll);
        scroll.setBackgroundColor(surface);
        page=column();
        page.setPadding(dp(18),dp(8),dp(18),dp(28));
        scroll.addView(page);
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(surface);
        root.addView(scroll);
        View backdrop=new View(this);
        root.addView(backdrop,-1,0);
        root.setOnApplyWindowInsetsListener((v,in)->{
            Insets i=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            scroll.setPadding(i.left,i.top,i.right,i.bottom);
            backdrop.getLayoutParams().height=i.top;
            backdrop.requestLayout();
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        body=page;
        TextView heading=text("MonoStrip",28,ink);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setLetterSpacing(-0.028f);
        heading.setAccessibilityHeading(true);
        heading.setPadding(0,dp(8),0,dp(14));
        overview();
        group("STATUS BAR");
        toggle("enabled","Show strip",true);
        toggle("originals","Recovered icons only",false);
        readerStatus=text("",14,muted);
        quickAction=button("",this::controlReader);
        listener=button("Allow notification access",()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        overlay=button("Allow display over other apps",()->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
        group("LOCK SCREEN");
        lockInfo=text("",14,muted);
        slider("lockX","Lock screen · manual left",0,320,LockPlacement.DEFAULT_X_DP);
        lockButton=button("",()->{
            LockOverlay service=LockOverlay.connected;
            if (service!=null) service.disableSelf();
            else startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        });
        group("PLACEMENT");
        button("Below status bar",()->preset(14,44,true));
        button("Inside status bar",()->preset(101,13,false));
        text("To hide native icons, choose Do not show in the phone’s Status bar settings.",14,muted);
        toggle("autoOffset","Automatic left offset",true);
        offsetInfo=text("",14,muted);
        remeasure=button("Measure again",()->{
            if (Strip.active!=null) Strip.active.offsets.invalidate(false);
        });
        slider("offsetGap","Extra gap",0,24,0);
        slider("x","Unlocked · manual left",0,320,14);
        slider("y","From top",0,180,44);
        slider("size","Icon size",10,28,16);
        slider("count","Maximum icons",1,8,4);
        toggle("pill","Dark background",true);
        group("ICON COLOR");
        toggle("auto","Automatic icon color",true);
        chooseSource();
        tintLabel=text("",14,primary);
        toggle("dark","Black icons in manual mode",false);
        int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
        boolean normalLight=!getResources().getConfiguration().isNightModeActive();
        button("Test light / dark status bar",()->{
            WindowInsetsController c=getWindow().getInsetsController();
            boolean light=(c.getSystemBarsAppearance() & mask)==0;
            c.setSystemBarsAppearance(light?mask:0,mask);
            backdrop.setBackgroundColor(light==normalLight ? surface : light ? Color.WHITE : Color.BLACK);
        }).setId(R.id.test_status_bar);
        body=page;
        text("Portrait only. Lock screen icons follow notification privacy settings. No network access or notification history.",14,muted);
    }
}
