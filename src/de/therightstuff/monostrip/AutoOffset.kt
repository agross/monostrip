package de.therightstuff.monostrip

import android.content.*
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.*
import android.provider.Settings
import android.telephony.CarrierConfigManager
import java.io.*
import java.util.concurrent.*

// Main-thread state. Only the bounded, targeted SystemUI read runs on the worker.
class AutoOffset(private val context: Context, private val redraw: Runnable) {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val measure = Runnable { measure() }
    private var enabled = false
    private var fullRead = false
    private var busy = false
    private var width = 0
    private var generation = 0
    private var layout: BarBounds.Layout? = null
    @JvmField var status = "Waiting for status bar"

    private val settings = object : ContentObserver(main) {
        override fun onChange(selfChange: Boolean) = invalidate(false)
    }
    private val changes = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            if (!enabled) return
            if (intent.action == Intent.ACTION_TIME_TICK) {
                // SystemUI updates its clock on the same broadcast. Let it lay out first.
                if (context.getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked == true) return
                if (!busy && !main.hasCallbacks(measure)) request()
                return
            }
            invalidate(false)
        }
    }

    init {
        val resolver = context.contentResolver
        resolver.registerContentObserver(Settings.System.getUriFor(Settings.System.TIME_12_24), false, settings)
        for (key in listOf("clock_seconds", "icon_blacklist", "carrier_info_settings_show"))
            resolver.registerContentObserver(Settings.Secure.getUriFor(key), false, settings)
        val filter = IntentFilter(Intent.ACTION_TIME_TICK)
        filter.addAction(Intent.ACTION_TIME_CHANGED)
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED)
        filter.addAction(CarrierConfigManager.ACTION_CARRIER_CONFIG_CHANGED)
        context.registerReceiver(changes, filter, Context.RECEIVER_NOT_EXPORTED)
    }

    companion object {
        @JvmStatic fun granted(c: Context) =
            c.checkSelfPermission("android.permission.DUMP") == PackageManager.PERMISSION_GRANTED &&
            c.checkSelfPermission("android.permission.PACKAGE_USAGE_STATS") == PackageManager.PERMISSION_GRANTED
    }

    fun invalidate(clear: Boolean) {
        generation++
        fullRead = true
        if (clear) layout = null
        if (enabled) request()
    }

    fun setEnabled(use: Boolean, displayWidth: Int) {
        if (enabled == use && width == displayWidth) return
        enabled = use
        main.removeCallbacks(measure)
        invalidate(width != displayWidth)
        width = displayWidth
    }

    private fun request() {
        if (busy) return
        main.removeCallbacks(measure)
        main.postDelayed(measure, 300) // Coalesce events and let SystemUI finish layout.
    }

    fun edge(locked: Boolean): BarBounds.Edge? {
        if (!enabled) return null
        return if (locked) layout?.locked else layout?.unlocked
    }

    private fun measure() {
        if (!enabled || busy) return
        val token = generation
        val pixels = width
        busy = true
        val includeLock = fullRead
        fullRead = false
        worker.execute {
            val result = read(pixels, includeLock)
            main.post {
                busy = false
                if (!enabled) return@post
                if (token != generation) {
                    request()
                    return@post
                }
                layout = if (includeLock || layout == null) result else layout?.copy(unlocked = result?.unlocked)
                redraw.run()
            }
        }
    }

    private fun read(width: Int, includeLock: Boolean): BarBounds.Layout? {
        try {
            val activity = Class.forName("android.os.ServiceManager")
                .getMethod("getService", String::class.java).invoke(null, "activity") as? IBinder ?: return null
            val pipe = ParcelFileDescriptor.createPipe()
            ParcelFileDescriptor.AutoCloseInputStream(pipe[0]).bufferedReader().use { input ->
                pipe[1].use { writer ->
                    val args = arrayOf("service", "com.android.systemui/.SystemUIService",
                        "StatusBarWindowController-0", "NotificationShadeWindowControllerImpl")
                    activity.dumpAsync(writer.fileDescriptor, if (includeLock) args else args.copyOfRange(0, 3))
                }
                return BarBounds.read(input, width)
            }
        } catch (_: ReflectiveOperationException) {
        } catch (_: IOException) {
        } catch (_: RemoteException) {
        } catch (_: RuntimeException) {
        }
        return null
    }

    fun close() {
        setEnabled(false, 0)
        context.contentResolver.unregisterContentObserver(settings)
        context.unregisterReceiver(changes)
        worker.shutdownNow()
    }
}
