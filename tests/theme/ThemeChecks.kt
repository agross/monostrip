package de.therightstuff.monostrip

import android.app.*
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.*
import android.view.*
import android.widget.*

class ThemeChecks : Instrumentation() {
    override fun onCreate(args: Bundle?) = start()

    private fun readable(text: Int, background: Int) {
        val a = Color.luminance(text) + 0.05f
        val b = Color.luminance(background) + 0.05f
        check(maxOf(a, b) / minOf(a, b) >= 4.5f) {
            "Insufficient contrast ${Integer.toHexString(text)} on ${Integer.toHexString(background)}"
        }
    }

    private fun checkLayout(view: View) {
        if (view.visibility != View.VISIBLE) return
        if (view is TextView && view.length() > 0) {
            check(view.layout != null && view.layout.height <= view.height) {
                "Clipped text in ${view.text}"
            }
        }
        if (view is ViewGroup) for (i in 0 until view.childCount) checkLayout(view.getChildAt(i))
    }

    private fun checkIcon(a: ThemeActivity) {
        val icon = a.getDrawable(R.drawable.mark) as AdaptiveIconDrawable
        val mono = checkNotNull(icon.monochrome) { "Missing themed launcher icon" }
        // Draw both 108 dp layers at 3x and check the circular 66 dp safe zone.
        val image = Bitmap.createBitmap(324, 324, Bitmap.Config.ARGB_8888)
        for (layer in listOf(icon.foreground, mono)) {
            image.eraseColor(Color.TRANSPARENT)
            layer.setBounds(0, 0, 324, 324)
            layer.draw(Canvas(image))
            check(Color.alpha(image.getPixel(212, 114)) > 240) { "Notification dot missing" }
            check(Color.alpha(image.getPixel(118, 193)) > 240) { "M missing" }
            for (y in 0 until 324) for (x in 0 until 324) {
                if (Color.alpha(image.getPixel(x, y)) > 0)
                    check(Math.hypot(x - 161.5, y - 161.5) < 99) { "Icon outside safe zone" }
            }
        }
    }

    private fun verify(a: ThemeActivity, dark: Boolean) {
        checkIcon(a)
        check((Color.luminance(a.surface) < 0.5) == dark) { "Surface mode" }
        if (Build.VERSION.SDK_INT >= 34) {
            check(
                a.primary ==
                    a.getColor(
                        if (dark) android.R.color.system_primary_dark
                        else android.R.color.system_primary_light
                    )
            ) {
                "System accent"
            }
        }
        val group = a.getColor(R.color.surface_container)
        readable(a.ink, a.surface)
        readable(a.muted, a.surface)
        readable(a.ink, group)
        readable(a.muted, group)
        readable(a.primary, group)
        readable(a.onPrimary, a.primary)
        readable(a.stats.currentTextColor, a.getColor(R.color.primary_container))
        val controller = checkNotNull(a.window.insetsController)
        val flags = controller.systemBarsAppearance
        val mask =
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        check((flags and mask) == (if (dark) 0 else mask)) { "Bar appearance $flags" }
        val test = a.requireViewById<View>(R.id.test_status_bar)
        test.performClick()
        val flipped = controller.systemBarsAppearance
        check(
            ((flipped xor flags) and mask) == WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
        ) {
            "Test must flip only the status bar"
        }
        test.performClick()
        check((controller.systemBarsAppearance and mask) == (flags and mask)) {
            "Second tap must restore both bars"
        }
        check(a.autoSwitch.isChecked && a.p.all.isEmpty()) { "Theme wrote overlay preferences" }
        checkLayout(a.page)
    }

    override fun onStart() {
        val result = Bundle()
        try {
            for (dark in listOf(false, true)) {
                ThemeActivity.night =
                    if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
                val a =
                    startActivitySync(
                        Intent(targetContext, ThemeActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                        as ThemeActivity
                waitForIdleSync()
                runOnMainSync {
                    try {
                        verify(a, dark)
                    } catch (t: Throwable) {
                        result.putString("failure", "dark=$dark $t")
                    } finally {
                        a.finish()
                    }
                }
                waitForIdleSync()
                if (result.containsKey("failure")) break
            }
            if (!result.containsKey("failure")) result.putString("theme", "passed")
        } catch (t: Throwable) {
            result.putString("failure", t.toString())
        }
        finish(
            if (result.containsKey("failure")) Activity.RESULT_CANCELED else Activity.RESULT_OK,
            result,
        )
    }
}
