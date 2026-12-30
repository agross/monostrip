package de.therightstuff.monostrip

import android.os.*
import java.io.*

// Non-daemon Shizuku user service. Only the icon color crosses into the app.
class TintService : Binder() {
    companion object {
        const val WATCH = IBinder.FIRST_CALL_TRANSACTION
        const val BLACK = WATCH + 1
        const val WHITE = WATCH + 2
        const val FAILED = WATCH + 3
        const val READY = WATCH + 4
    }

    @Volatile private var reader: java.lang.Process? = null

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code == rikka.shizuku.ShizukuApiConstants.USER_SERVICE_TRANSACTION_destroy) shutdown()
        if (code != WATCH) return super.onTransact(code, data, reply, flags)
        val callback = data.readStrongBinder() ?: return false
        val uid = data.readInt()
        if (uid < 0 || reader != null) return false
        callback.linkToDeath({ shutdown() }, 0)
        Thread({ watch(callback, uid) }, "StatusBarEvents").start()
        return true
    }

    private fun shutdown(): Nothing {
        reader?.destroy()
        kotlin.system.exitProcess(0)
    }

    private fun signal(callback: IBinder, code: Int) {
        val p = Parcel.obtain()
        try {
            callback.transact(code, p, null, IBinder.FLAG_ONEWAY)
        } finally {
            p.recycle()
        }
    }

    private fun watch(callback: IBinder, uid: Int) {
        try {
            val process = ProcessBuilder("/system/bin/logcat", "-b", "main", "-T", "10000", "--uid=$uid",
                "-v", "raw", "-e", "^" + BarTint.PREFIX, "-s", "CommandQueueLogger:D").start()
            reader = process
            process.inputStream.bufferedReader().use { lines ->
                // Replay recent filtered events for startup, then block waiting for changes.
                signal(callback, READY)
                var sent: Boolean? = null
                while (true) {
                    val dark = BarTint.parse(lines.readLine() ?: break) ?: continue
                    if (dark != sent) {
                        signal(callback, if (dark) BLACK else WHITE)
                        sent = dark
                    }
                }
            }
        } catch (_: IOException) {
        } catch (_: RemoteException) {
        } finally {
            reader?.destroy()
            reader = null
            try { signal(callback, FAILED) } catch (_: RemoteException) {}
        }
    }
}
