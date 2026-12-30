package de.therightstuff.monostrip

import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import java.io.*
import java.util.function.Consumer

class TintEvents(private val context: Context, private val tint: Consumer<Boolean>) {
    companion object {
        @JvmField var status = "Start log access to follow SystemUI"
    }

    private val main = Handler(Looper.getMainLooper())
    private var enabled = false
    @Volatile private var generation = 0
    @Volatile private var reader: Process? = null
    private var started = false
    fun started() = started

    private fun state(value: String) {
        status = value
        Strip.changed?.run()
    }

    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        if (!enabled) close() else state("Stopped · Device logs")
    }

    // Android permits a new log session only while the app is in the foreground.
    fun start() {
        if (!enabled) return state("Enable automatic color and turn off the dark background")
        if (started) return
        if (context.checkSelfPermission("android.permission.READ_LOGS") != PackageManager.PERMISSION_GRANTED)
            return state("Grant READ_LOGS via ADB first")
        val uid = try {
            context.packageManager.getApplicationInfo("com.android.systemui", 0).uid
        } catch (_: PackageManager.NameNotFoundException) {
            return state("SystemUI unavailable")
        }
        val id = ++generation
        started = true
        state("Waiting · Log access unconfirmed")
        Thread({ watch(id, uid) }, "StatusBarEvents").start()
    }

    private fun watch(id: Int, uid: Int) {
        var process: Process? = null
        try {
            process = ProcessBuilder("/system/bin/logcat", "-b", "main", "-T", "10000", "--uid=$uid",
                "-v", "raw", "-e", "^" + BarTint.PREFIX, "-s", "CommandQueueLogger:D").start()
            synchronized(this) {
                if (id != generation) return
                reader = process
            }
            process.inputStream.bufferedReader().use { lines ->
                var last: Boolean? = null
                while (id == generation) {
                    val dark = BarTint.parse(lines.readLine() ?: break) ?: continue
                    if (dark == last) continue
                    last = dark
                    main.post {
                        if (id != generation) return@post
                        state("Active · Device logs")
                        tint.accept(dark)
                    }
                }
            }
        } catch (_: IOException) {
        } catch (_: SecurityException) {
            // Do not store system logs or automatically repeat consent prompts.
        } finally {
            process?.destroy()
            main.post {
                if (generation != id) return@post
                reader = null
                started = false
                state("Log access stopped · tap Start log access")
            }
        }
    }

    @Synchronized fun close() {
        generation++
        reader?.destroy()
        reader = null
        started = false
        state("Stopped · Device logs")
    }
}
