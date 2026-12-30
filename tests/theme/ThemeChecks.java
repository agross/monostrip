package de.therightstuff.monostrip;

import android.app.*;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.view.*;
import android.widget.*;

public final class ThemeChecks extends Instrumentation {
    @Override public void onCreate(Bundle args) { start(); }

    static void require(boolean valid,String message) {
        if (!valid) throw new AssertionError(message);
    }

    static void readable(int text,int background) {
        float a=Color.luminance(text)+0.05f, b=Color.luminance(background)+0.05f;
        require(Math.max(a,b)/Math.min(a,b)>=4.5f,"Insufficient contrast "+Integer.toHexString(text)+" on "+Integer.toHexString(background));
    }

    static void checkLayout(View view) {
        if (view.getVisibility()!=View.VISIBLE) return;
        if (view instanceof TextView text && text.length()>0) {
            require(text.getLayout()!=null && text.getLayout().getHeight()<=text.getHeight(),
                "Clipped text in "+text.getText());
        }
        if (view instanceof ViewGroup group)
            for (int i=0;i<group.getChildCount();i++) checkLayout(group.getChildAt(i));
    }

    static void checkIcon(ThemeActivity a) {
        AdaptiveIconDrawable icon=(AdaptiveIconDrawable)a.getDrawable(R.drawable.mark);
        require(icon.getMonochrome()!=null,"Missing themed launcher icon");
        // Draw both 108 dp layers at 3x and check the circular 66 dp safe zone.
        Bitmap image=Bitmap.createBitmap(324,324,Bitmap.Config.ARGB_8888);
        for (Drawable layer : new Drawable[]{icon.getForeground(),icon.getMonochrome()}) {
            image.eraseColor(Color.TRANSPARENT);
            layer.setBounds(0,0,324,324);
            layer.draw(new Canvas(image));
            require(Color.alpha(image.getPixel(212,114))>240,"Notification dot missing");
            require(Color.alpha(image.getPixel(118,193))>240,"M missing");
            for (int y=0;y<324;y++) for (int x=0;x<324;x++) {
                if (Color.alpha(image.getPixel(x,y))>0)
                    require(Math.hypot(x-161.5,y-161.5)<99,"Icon outside safe zone");
            }
        }
    }

    static void verify(ThemeActivity a,boolean dark) {
        checkIcon(a);
        require((Color.luminance(a.surface)<0.5)==dark,"Surface mode");
        if (Build.VERSION.SDK_INT>=34) {
            require(a.primary==a.getColor(dark ? android.R.color.system_primary_dark :
                android.R.color.system_primary_light),"System accent");
        }
        int group=a.getColor(R.color.surface_container);
        readable(a.ink,a.surface);
        readable(a.muted,a.surface);
        readable(a.ink,group);
        readable(a.muted,group);
        readable(a.primary,group);
        readable(a.onPrimary,a.primary);
        readable(a.stats.getCurrentTextColor(),a.getColor(R.color.primary_container));
        int flags=a.getWindow().getInsetsController().getSystemBarsAppearance();
        int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS |
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        require((flags & mask)==(dark ? 0 : mask),"Bar appearance "+flags);
        View test=a.findViewById(R.id.test_status_bar);
        test.performClick();
        int flipped=a.getWindow().getInsetsController().getSystemBarsAppearance();
        require(((flipped ^ flags) & mask)==WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
            "Test must flip only the status bar");
        test.performClick();
        require((a.getWindow().getInsetsController().getSystemBarsAppearance() & mask)==(flags & mask),
            "Second tap must restore both bars");
        require(a.autoSwitch.isChecked() && a.p.getAll().isEmpty(),"Theme wrote overlay preferences");
        checkLayout(a.page);
    }

    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
            for (boolean dark : new boolean[]{false,true}) {
                ThemeActivity.night=dark ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
                ThemeActivity a=(ThemeActivity)startActivitySync(new Intent(getTargetContext(),ThemeActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                waitForIdleSync();
                runOnMainSync(()->{
                    try { verify(a,dark); }
                    catch (Throwable t) { result.putString("failure", "dark="+dark+" "+t); }
                    finally { a.finish(); }
                });
                waitForIdleSync();
                if (result.containsKey("failure")) break;
            }
            if (!result.containsKey("failure")) result.putString("theme","passed");
        } catch (Throwable t) { result.putString("failure",t.toString()); }
        finish(result.containsKey("failure") ? Activity.RESULT_CANCELED : Activity.RESULT_OK,result);
    }
}
