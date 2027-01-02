package de.therightstuff.monostrip

import android.app.*
import android.content.*
import android.graphics.*
import android.hardware.display.DisplayManager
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

    private fun publisher(action: String) =
        "result=-1" in shell("am broadcast --include-stopped-packages -n $base.publisher/$base.Publisher -a $action")

    private fun publish(mode: String) = check(publisher(mode))

    // Rotation can temporarily take focus away from the publisher. Only retry
    // window commands that the receiver declined before performing the action.
    private fun windowCommand(action: String) {
        val step = scenario
        scenario = "publisher accepts $action"
        awaitOnInstrumentationThread { publisher(action) }
        scenario = step
    }

    private fun await(condition: () -> Boolean) = awaitOnInstrumentationThread {
        var ready = false
        runOnMainSync { ready = condition() }
        ready
    }

    private fun awaitOnInstrumentationThread(condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 8000
        do {
            if (condition()) return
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
            !row.isShown || row.alpha != 1f || row.isLayoutRequested || row.childCount != 1) return false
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

    private fun hiddenByStatusBar(): Boolean {
        val row = rows().singleOrNull() ?: return false
        return row.rootWindowInsets?.isVisible(WindowInsets.Type.statusBars()) == false &&
            row.alpha == 0f && Strip.shown == 0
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
            // Focus changes during rotation or unlock must never repost the default icon.
            windowCommand("prepareTap")
            var tap = Point()
            await {
                if (!icon()) return@await false
                val row = rows().single()
                val position = IntArray(2)
                row.getLocationOnScreen(position)
                tap = Point(position[0] + row.width / 2, position[1] + row.height / 2)
                position.contentEquals(intArrayOf(dp(36), dp(120)))
            }
            scenario = "touch delivered to publisher"
            check(!publisher("tapped"))
            val down = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action,
                    tap.x.toFloat(), tap.y.toFloat(), 0)
                try {
                    event.source = InputDevice.SOURCE_TOUCHSCREEN
                    check(automation.injectInputEvent(event, true))
                } finally {
                    event.recycle()
                }
            }
            check(publisher("tapped"))
        }
        test("status bar hides and restores the strip without repost") {
            windowCommand("hideBar")
            await { hiddenByStatusBar() }
            windowCommand("showBar")
            await { icon() }
        }
        test("notification changes while the status bar is hidden") {
            scenario = "move icon inside status bar"
            configure { putInt("y", 13) }
            await { icon() && (rows().single().layoutParams as WindowManager.LayoutParams).y == dp(13) }
            scenario = "hide status bar with icon inside"
            windowCommand("hideBar")
            await { hiddenByStatusBar() }
            scenario = "remove hidden icon"
            clear()
            scenario = "post new icon while hidden"
            publish("update")
            await { fixtures().size == 1 && hiddenByStatusBar() }
            scenario = "rotate into landscape while the status bar is hidden"
            rotate(Surface.ROTATION_90)
            await { hiddenByStatusBar() }
            scenario = "restore the current icon in landscape"
            windowCommand("showBar")
            await { icon(vertical = true) }
            scenario = "restore portrait after hidden update"
            rotate(Surface.ROTATION_0)
            publish("post")
            await { icon() }
        }
        test("disable and restore without repost") {
            await { icon() }
            configure { putBoolean("enabled", false) }
            await { rows().isEmpty() }
            configure { putBoolean("enabled", true) }
            await { icon() }
            clear()
        }
    }

    private fun rotate(rotation: Int) {
        lateinit var previous: LinearLayout
        runOnMainSync { previous = rows().single() }
        check(automation.setRotation(rotation))
        await {
            val row = rows().singleOrNull() ?: return@await false
            row !== previous && row.display.rotation == rotation && !row.isLayoutRequested
        }
    }

    private fun rotations() {
        for ((x, y, pill) in listOf(Triple(101, 13, false), Triple(14, 44, true))) {
            test("rotate ${if (pill) "below" else "inside"} status bar without repost") {
                val landscapeY = if (pill) 52 else 9
                configure {
                    putInt("x", x).putInt("y", y).putBoolean("pill", pill)
                    if (pill) putInt("landscapeY", landscapeY) else remove("landscapeY")
                }
                publish("post")
                await { icon() }
                for (rotation in listOf(Surface.ROTATION_90, Surface.ROTATION_270, Surface.ROTATION_0)) {
                    rotate(rotation)
                    await {
                        if (!icon()) return@await false
                        val row = rows().single()
                        val position = IntArray(2)
                        row.getLocationOnScreen(position)
                        val nav = Strip.active!!.getSystemService(WindowManager::class.java)!!
                            .currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
                        val top = if (rotation == Surface.ROTATION_0) y else landscapeY
                        position.contentEquals(intArrayOf(maxOf(dp(x), nav.left), dp(top)))
                    }
                }
                check(prefs.getInt("landscapeY", -1) == if (pill) landscapeY else -1)
                check(prefs.getInt("x", -1) == x && prefs.getInt("y", -1) == y)
                clear()
            }
        }
        configure { putBoolean("pill", false).remove("landscapeY") }
    }

    private fun lockScreen() {
        val keyguard = targetContext.getSystemService(KeyguardManager::class.java)!!
        val power = targetContext.getSystemService(PowerManager::class.java)!!
        val displays = targetContext.getSystemService(DisplayManager::class.java)!!
        fun display() = displays.getDisplay(Display.DEFAULT_DISPLAY)
        test("screen off removes normal window") {
            shell("locksettings set-disabled false")
            shell("settings put secure lock_screen_lock_after_timeout 0")
            shell("settings put secure lock_screen_show_notifications 1")
            shell("settings put secure lock_screen_allow_private_notifications 0")
            shell("settings put secure enabled_accessibility_services $base.overlay/$base.LockOverlay")
            shell("settings put secure accessibility_enabled 1")
            await { LockOverlay.connected != null }
            publish("private")
            await { icon() }
            rotate(Surface.ROTATION_90)
            await { icon() }
            shell("input keyevent KEYCODE_SLEEP")
            // The power manager can become non-interactive before the display turns off.
            await { !power.isInteractive && display().state == Display.STATE_OFF && rows().isEmpty() }
        }
        test("lock shows only public replacement") {
            scenario = "keyguard locked before wake"
            await { keyguard.isKeyguardLocked }
            scenario = "wake display with keyguard locked"
            shell("input keyevent KEYCODE_WAKEUP")
            await { power.isInteractive && display().state == Display.STATE_ON && keyguard.isKeyguardLocked }
            await {
                val row = rows().singleOrNull()
                scenario = when {
                    !keyguard.isKeyguardLocked -> "keyguard stays locked"
                    LockOverlay.connected == null -> "lock overlay stays connected"
                    fixtures().singleOrNull()?.notification?.visibility != Notification.VISIBILITY_PRIVATE ->
                        "private fixture survives wake"
                    row == null -> "single lock window attaches"
                    row.childCount != 1 -> "single lock icon"
                    icon(vertical = true, locked = true) -> return@await true
                    else -> "lock shows only public replacement"
                }
                false
            }
        }
        test("no room at lock offset") {
            configure { putInt("lockX", 2000) }
            await { rows().isEmpty() && Strip.stats == "No room at this offset" }
        }
        test("refresh lock window before first frame") {
            var retained = false
            runOnMainSync {
                prefs.edit().remove("lockX").apply()
                val listener = Strip.active!!
                listener.refresh()
                listener.refresh()
                retained = Strip.shown == 1
            }
            check(retained)
            await { icon(vertical = true, locked = true) }
        }
        test("secret omitted while locked") {
            publish("secret")
            await { keyguard.isKeyguardLocked && fixtures().size == 1 && rows().isEmpty() }
        }
        test("lock overlay disconnect") {
            publish("private")
            await { icon(vertical = true, locked = true) }
            shell("settings delete secure enabled_accessibility_services")
            shell("settings put secure accessibility_enabled 0")
            await { keyguard.isKeyguardLocked && LockOverlay.connected == null && rows().isEmpty() }
        }
        test("unlock restores private original without repost") {
            // The keyguard can force portrait on wake. Set the desired unlocked
            // orientation again before dismissing, without touching the fixture.
            check(automation.setRotation(Surface.ROTATION_90))
            shell("wm dismiss-keyguard")
            await { !keyguard.isKeyguardLocked }
            scenario = "landscape restored after keyguard"
            await { display().rotation == Surface.ROTATION_90 }
            scenario = "private icon restored in landscape"
            await { icon() && rows().single().display.rotation == Surface.ROTATION_90 }
        }
        test("return to portrait after unlock") {
            rotate(Surface.ROTATION_0)
            clear()
        }
    }

    private fun tint() {
        test("manual tint") {
            publish("post")
            await { icon() }
            configure { putBoolean("dark", true) }
            await { icon(color = Color.BLACK) }
        }
        val manager = targetContext.getSystemService(NotificationManager::class.java)!!
        fun notice() = manager.activeNotifications.singleOrNull { it.id == Polling.ID }?.notification
        if (targetContext.checkSelfPermission("android.permission.DUMP") !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            report("SKIP polling lifetime (requires DUMP grant)")
        } else {
            test("polling notice follows row lifetime") {
                configure { putBoolean("auto", true).putString("source", "poll") }
                await { notice() != null }
                rotate(Surface.ROTATION_270)
                await { notice() != null && Strip.active!!.polling.running() }
                rotate(Surface.ROTATION_0)
                configure { putBoolean("enabled", false) }
                await { notice() == null && rows().isEmpty() }
                configure { putBoolean("enabled", true) }
                await { notice() != null && rows().size == 1 }
            }
            test("polling follows status bar visibility") {
                windowCommand("hideBar")
                await { Strip.shown == 0 && notice() == null && !Strip.active!!.polling.running() }
                windowCommand("showBar")
                await { Strip.shown == 1 && notice() != null && Strip.active!!.polling.running() }
            }
            test("stop polling from notification") {
                notice()!!.actions.single().actionIntent.send()
                await { notice() == null && !Strip.active!!.polling.running() && icon(color = Color.BLACK) }
            }
        }
        clear()
        report("SKIP vendor tint sources (requires OnePlus firmware or Shizuku)")
    }

    // Last suite on the disposable AVD. Remove the personal publisher to exercise work-only APK paths.
    private fun profiles() {
        configure { putBoolean("auto", false).putBoolean("dark", false) }
        scenario = "create managed profile"
        val user = shell("pm create-user --profileOf 0 --managed Work").trim().substringAfterLast(" ").toInt()
        scenario = "start managed profile"
        shell("am start-user -w $user")
        awaitOnInstrumentationThread { "RUNNING_UNLOCKED" in shell("am get-started-user-state $user") }
        scenario = "install profile owner"
        shell("pm install-existing --user $user $base.publisher")
        check("Success" in shell("dpm set-profile-owner --user $user $base.publisher/$base.ProfileAdmin"))
        shell("pm grant --user $user $base.publisher android.permission.POST_NOTIFICATIONS")
        fun command(action: String) = "result=-1" in shell(
            "am broadcast --user $user --include-stopped-packages -n $base.publisher/$base.Publisher -a $action")
        fun work(action: String) = check(command(action))
        test("personal and managed profile icons coexist") {
            work("post")
            await { fixtures().singleOrNull()?.userId == user && icon() }
            publish("post")
            await {
                fixtures().size == 2 && Strip.shown == 2 &&
                    "Other profiles: 1 posted · 1 active · 1 eligible · 0 recovered · 1 fallback" in Strip.stats
            }
            publish("clear")
            await { fixtures().size == 1 && icon() }
        }
        test("work-only bitmap and lock exclusion") {
            check("Success" in shell("pm uninstall --user 0 $base.publisher"))
            work("update")
            await { icon(vertical = true) }
            runOnMainSync {
                val item = fixtures().single()
                val rank = Ranking()
                check(Strip.active!!.currentRanking.getRanking(item.key, rank))
                check(LockVisibility(true, true, true).forItem(item, rank) == LockVisibility.Result.HIDE)
            }
        }
        test("work-only resource fallback") {
            work("post")
            await { icon() }
            work("resource")
            await { icon(vertical = true) }
            // AOSP can resolve this icon directly. Exercise the retry path independently.
            runOnMainSync {
                val item = fixtures().single()
                val strip = Strip.active!!
                val resource = item.notification.smallIcon
                check(strip.load(resource, item) { null } != null)
                check(strip.load(resource, item) { throw SecurityException() } != null)
            }
        }
        test("work original uses posting package for an unqualified resource") {
            work("post")
            await { icon() }
            work("unqualified")
            await { "1 recovered" in Strip.stats && icon(vertical = true) }
        }
        test("missing work resource respects recovered-only mode") {
            work("missing")
            await { "1 saved  ·  0 recovered" in Strip.stats && icon() }
            configure { putBoolean("originals", true) }
            await { "No matching icons" in Strip.stats && rows().isEmpty() }
            configure { putBoolean("originals", false) }
            await { icon() }
        }
        test("work-only recovered resource") {
            work("original")
            await { "1 recovered" in Strip.stats && icon(vertical = true) }
            work("clear")
            await { fixtures().isEmpty() && rows().isEmpty() }
        }
        test("profile owner blocks personal listener") {
            work("deny")
            work("post")
            awaitOnInstrumentationThread { command("posted") }
            // The work app confirms posting before the personal listener checks visibility.
            runOnMainSync { check(fixtures().isEmpty()) }
            work("allow")
            work("update")
            await { icon(vertical = true) }
        }
    }

    override fun onStart() {
        try {
            prefs.edit().putBoolean("autoOffset", false).putBoolean("auto", false)
                .putBoolean("pill", false).putInt("x", 36).putInt("y", 120).apply()
            shell("settings put system screen_off_timeout 600000")
            shell("settings put global window_animation_scale 0")
            shell("settings put global transition_animation_scale 0")
            shell("settings put global animator_duration_scale 0")
            shell("wm dismiss-keyguard")
            shell("cmd notification allow_listener $base.overlay/$base.Strip")
            await { Strip.active != null && !targetContext.getSystemService(KeyguardManager::class.java)!!.isKeyguardLocked }
            // System apps can post their first notification after setup, including on wake.
            val systemPackages = shell("pm list packages -s").lineSequence()
                .filter { it.startsWith("package:") }.map { it.removePrefix("package:") }.toList()
            check("android" in systemPackages)
            runOnMainSync {
                val listener = Strip.active!!
                listener.migrateNotificationFilter(
                    FLAG_FILTER_TYPE_ALERTING or FLAG_FILTER_TYPE_CONVERSATIONS or
                        FLAG_FILTER_TYPE_ONGOING or FLAG_FILTER_TYPE_SILENT,
                    systemPackages
                )
                listener.schedule()
            }
            notifications()
            placement()
            rotations()
            lockScreen()
            tint()
            profiles()
            check(passed > 0)
            finish(Activity.RESULT_OK, Bundle().apply { putString("overlay", "passed") })
        } catch (failure: Throwable) {
            report("FAIL $scenario (${failure.javaClass.simpleName})")
            finish(Activity.RESULT_CANCELED, Bundle())
        }
    }
}
