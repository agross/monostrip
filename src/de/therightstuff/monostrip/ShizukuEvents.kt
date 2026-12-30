package de.therightstuff.monostrip

import android.content.*
import android.content.pm.PackageManager
import android.os.*
import rikka.shizuku.Shizuku

class ShizukuEvents(private val context: Context, private val tint: java.util.function.Consumer<Boolean>) : ServiceConnection {
    companion object {
        @JvmField var status = "Waiting for Shizuku"
    }

    private val main = Handler(Looper.getMainLooper())
    private val args = Shizuku.UserServiceArgs(ComponentName(context, TintService::class.java))
        .daemon(false).processNameSuffix("tint").version(9)
    private var bound = false
    private var closed = false
    private var enabled = false
    fun started() = bound

    private val ready = Shizuku.OnBinderReceivedListener { connect() }
    private val dead = Shizuku.OnBinderDeadListener {
        bound = false
        state("Start Shizuku to resume updates")
    }
    private val permission = Shizuku.OnRequestPermissionResultListener { _, _ -> connect() }
    private val callback = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code !in TintService.BLACK..TintService.READY) return false
            main.post { event(code) }
            return true
        }
    }

    init {
        Shizuku.addBinderDeadListener(dead, main)
        Shizuku.addRequestPermissionResultListener(permission, main)
        Shizuku.addBinderReceivedListenerSticky(ready, main)
    }

    private fun state(value: String) {
        status = value
        Strip.changed?.run()
    }

    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        if (value) connect() else {
            unbind()
            state("Listener paused")
        }
    }

    fun connect() {
        if (closed || bound || !enabled) return
        try {
            if (!Shizuku.pingBinder()) return state("Start Shizuku to resume updates")
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED)
                return state("Authorize MonoStrip in Shizuku")
            state("Connecting to Shizuku")
            bound = true
            Shizuku.bindUserService(args, this)
        } catch (_: RuntimeException) {
            bound = false
            state("Shizuku unavailable")
        }
    }

    fun authorize() {
        if (!Shizuku.pingBinder()) return state("Start Shizuku to resume updates")
        if (Shizuku.checkSelfPermission() != 0) Shizuku.requestPermission(7) else connect()
    }

    private fun event(code: Int) {
        if (!bound || closed) return
        if (code == TintService.FAILED) {
            unbind()
            return state("Listener stopped · reconnect")
        }
        if (code == TintService.READY) return state("Waiting · Shizuku connected")
        if (status != "Active · Shizuku") state("Active · Shizuku")
        if (code == TintService.BLACK || code == TintService.WHITE) tint.accept(code == TintService.BLACK)
    }

    override fun onServiceConnected(name: ComponentName, binder: IBinder) {
        if (closed || !bound) return
        val p = Parcel.obtain()
        try {
            p.writeStrongBinder(callback)
            p.writeInt(context.packageManager.getApplicationInfo("com.android.systemui", 0).uid)
            binder.transact(TintService.WATCH, p, null, IBinder.FLAG_ONEWAY)
        } catch (_: Exception) {
            unbind()
            state("Could not start listener")
        } finally {
            p.recycle()
        }
    }

    override fun onServiceDisconnected(name: ComponentName) {
        if (!bound) return
        bound = false
        state("Listener disconnected")
    }

    private fun unbind() {
        if (!bound) return
        bound = false
        try { Shizuku.unbindUserService(args, this, true) } catch (_: RuntimeException) {}
    }

    fun close() {
        closed = true
        Shizuku.removeBinderReceivedListener(ready)
        Shizuku.removeBinderDeadListener(dead)
        Shizuku.removeRequestPermissionResultListener(permission)
        unbind()
    }
}
