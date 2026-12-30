package de.therightstuff.monostrip

import android.app.*
import android.content.*
import android.graphics.*
import android.os.*
import android.view.*
import android.service.notification.NotificationListenerService.*
import android.view.inspector.WindowInspector
import android.widget.*

class OverlayChecks : Instrumentation() {
    private val base = "de.therightstuff.monostrip"
    private val prefs by lazy { targetContext.getSharedPreferences("strip", 0) }
    private val automation by lazy { getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES) }
    private var scenario = "setup"
    private var passed = 0

    override fun onCreate(args: Bundle?) = start()

    private fun shell(command: String) =
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    private fun publish(mode: String) {
        check("result=-1" in shell("am broadcast --include-stopped-packages -n $base.publisher/$base.Publisher -a $mode"))
    }

    private fun await(condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 8000
        do {
            var ready = false
            runOnMainSync { ready = condition() }
            if (ready) return
            SystemClock.sleep(80)
        } while (SystemClock.elapsedRealtime() < deadline)
        error("Timeout")
    }

    private fun report(message: String) =
        sendStatus(0, Bundle().apply { putString("scenario", message) })

    private fun test(name: String, body: () -> Unit) {
        scenario = name
        body()
        report("PASS $name")
        passed++
    }

    private fun rows() = WindowInspector.getGlobalWindowViews().filterIsInstance<LinearLayout>()
        .filter { it.isAttachedToWindow && (it.layoutParams as? WindowManager.LayoutParams)?.title in
            listOf("MonoStrip", "MonoStripLock") }

    private fun icon(vertical: Boolean = false, color: Int = Color.WHITE, locked: Boolean = false): Boolean {
        val row = rows().singleOrNull() ?: return false
        val type = if (locked) WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            else WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        if ((row.layoutParams as WindowManager.LayoutParams).type != type ||
            !row.isShown || row.isLayoutRequested || row.childCount != 1) return false
        val view = row.getChildAt(0) as ImageView
        if (view.width == 0 || view.height == 0) return false
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val x = view.width / 2
        val y = view.height / 2
        val across = bitmap.getPixel(x + y / 2, y)
        val down = bitmap.getPixel(x, y + y / 2)
        return if (vertical) down == color && across == 0 else across == color && down == 0
    }

    private fun fixtures() = Strip.active!!.activeNotifications.filter { it.packageName == "$base.publisher" }

    private fun clear() {
        publish("clear")
        await { fixtures().isEmpty() && rows().isEmpty() }
    }

    private fun notifications() {
        test("post and update") {
            publish("post")
            await { fixtures().size == 1 }
            await { icon() }
            publish("update")
            await { icon(vertical = true) }
        }
        test("group summary and child share one icon") {
            publish("group")
            publish("child")
            await { fixtures().size == 2 && Strip.stats.startsWith("2 eligible") && icon() }
        }
        test("remove final icon") { clear() }
        test("ambient notification suppressed") {
            publish("post")
            await { icon() }
            publish("ambient")
            await { fixtures().size == 1 && Strip.stats.startsWith("0 eligible") && rows().isEmpty() }
            clear()
        }
        test("unloadable original falls back to small icon") {
            publish("fallback")
            await { "1 saved  ·  0 recovered" in Strip.stats && icon() }
            clear()
        }
    }

    private fun configure(change: SharedPreferences.Editor.() -> Unit) {
        runOnMainSync {
            prefs.edit().apply(change).apply()
            Strip.active!!.schedule()
        }
    }

    private fun dp(value: Int) = Math.round(value * targetContext.resources.displayMetrics.density)

    private fun placement() {
        test("manual position and touch through overlay") {
            shell("am start -W -n $base.publisher/$base.TouchActivity")
            publish("post")
            var tap = Point()
            await {
                if (!icon()) return@await false
                val row = rows().single()
                val position = IntArray(2)
                row.getLocationOnScreen(position)
                tap = Point(position[0] + row.width / 2, position[1] + row.height / 2)
                position.contentEquals(intArrayOf(dp(36), dp(120)))
            }
            shell("input tap ${tap.x} ${tap.y}")
            await { icon(vertical = true) }
        }
        test("disable and restore without repost") {
            configure { putBoolean("enabled", false) }
            await { rows().isEmpty() }
            configure { putBoolean("enabled", true) }
            await { icon(vertical = true) }
            clear()
        }
    }

    override fun onStart() {
        try {
            prefs.edit().putBoolean("autoOffset", false).putBoolean("auto", false)
                .putBoolean("pill", false).putInt("x", 36).putInt("y", 120).apply()
            shell("wm dismiss-keyguard")
            shell("cmd notification allow_listener $base.overlay/$base.Strip")
            await { Strip.active != null && !targetContext.getSystemService(KeyguardManager::class.java)!!.isKeyguardLocked }
            // Ignore emulator setup and persistent system icons in this fresh listener.
            runOnMainSync {
                val listener = Strip.active!!
                listener.migrateNotificationFilter(
                    FLAG_FILTER_TYPE_ALERTING or FLAG_FILTER_TYPE_CONVERSATIONS or
                        FLAG_FILTER_TYPE_ONGOING or FLAG_FILTER_TYPE_SILENT,
                    (listener.activeNotifications.map { it.packageName } + "android").distinct()
                )
                listener.schedule()
            }
            notifications()
            placement()
            check(passed > 0)
            finish(Activity.RESULT_OK, Bundle().apply { putString("overlay", "passed") })
        } catch (failure: Throwable) {
            report("FAIL $scenario (${failure.javaClass.simpleName})")
            finish(Activity.RESULT_CANCELED, Bundle())
        }
    }
}
