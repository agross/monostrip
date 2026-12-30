package de.therightstuff.monostrip

import android.app.*
import android.content.*
import android.graphics.*
import android.os.*
import android.view.*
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

    override fun onStart() {
        try {
            prefs.edit().putBoolean("autoOffset", false).putBoolean("auto", false)
                .putBoolean("pill", false).putInt("x", 36).putInt("y", 120).apply()
            shell("wm dismiss-keyguard")
            shell("cmd notification allow_listener $base.overlay/$base.Strip")
            await { Strip.active != null && !targetContext.getSystemService(KeyguardManager::class.java)!!.isKeyguardLocked }
            test("publisher delivery") {
                publish("post")
                await { Strip.active?.activeNotifications?.any { it.packageName == "$base.publisher" } == true }
            }
            check(passed > 0)
            finish(Activity.RESULT_OK, Bundle().apply { putString("overlay", "passed") })
        } catch (failure: Throwable) {
            report("FAIL $scenario (${failure.javaClass.simpleName})")
            finish(Activity.RESULT_CANCELED, Bundle())
        }
    }
}
