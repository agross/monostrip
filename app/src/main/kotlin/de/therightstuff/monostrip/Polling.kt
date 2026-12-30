package de.therightstuff.monostrip

import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.*
import java.io.*
import java.util.concurrent.*
import java.util.function.Consumer
import java.util.regex.*

class Polling(private val context: Context, private val tint: Consumer<Boolean?>) {
    companion object {
        const val MIN_MS = 200
        const val MAX_MS = 5000
        const val STEP_MS = 100
        const val DEFAULT_MS = 800
        const val ID = 800
        const val CHANNEL = "polling"
        var status = "Polling paused"
        private val REGION = Pattern.compile(
            "AppearanceRegion\\{(.*?)bounds=\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]")

        fun interval(prefs: SharedPreferences) = prefs.getInt("pollMs", DEFAULT_MS).coerceIn(MIN_MS, MAX_MS)

        fun allowed(c: Context): Boolean {
            val nm = c.getSystemService(NotificationManager::class.java) ?: return false
            val channel = nm.getNotificationChannel(CHANNEL)
            return nm.areNotificationsEnabled() && channel?.importance != NotificationManager.IMPORTANCE_NONE
        }

        fun parse(input: BufferedReader, x: Int): Boolean? {
            var regions = false
            while (true) {
                val line = input.readLine() ?: break
                if ("mLastStatusBarAppearanceRegions=" in line) {
                    regions = true
                    continue
                }
                if (!regions) continue
                val m = REGION.matcher(line)
                if (!m.find()) break
                if (m.group(2)!!.toInt() <= x && x < m.group(4)!!.toInt() &&
                    m.group(3)!!.toInt() <= 0 && m.group(5)!!.toInt() > 0)
                    return "LIGHT_STATUS_BARS" in m.group(1)!!
            }
            return null
        }
    }

    private val worker = Executors.newSingleThreadScheduledExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
    private var window: IBinder? = null
    private var job: ScheduledFuture<*>? = null
    private var intervalMs = 0

    class Samples {
        var generation = 0
            private set
        var center = 0
            private set

        fun move(x: Int) {
            if (center != x) invalidate()
            center = x
        }

        fun invalidate() { generation++ }
    }

    private val samples = Samples()

    init {
        val channel = NotificationChannel(CHANNEL, "Status bar polling", NotificationManager.IMPORTANCE_LOW)
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
        manager.cancel(ID)
    }

    fun running() = job?.isDone == false

    private fun showNotice(ms: Int) {
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(context, 0, Intent(context, Main::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), flags)
        val stop = PendingIntent.getBroadcast(context, 0, Intent(context, StopPolling::class.java), flags)
        manager.notify(ID, Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle("MonoStrip is polling the status bar")
            .setContentText("Checking icon color every $ms ms")
            .setContentIntent(open).setDeleteIntent(stop)
            .addAction(Notification.Action.Builder(null, "Stop polling", stop).build())
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).build())
    }

    private fun pause(reason: String) {
        stop()
        status = reason
    }

    fun start(x: Int, ms: Int) {
        if (context.checkSelfPermission("android.permission.DUMP") != PackageManager.PERMISSION_GRANTED) return pause("Grant DUMP via ADB to poll")
        if (!allowed(context)) return pause("Allow notifications to start polling")
        if (running() && ms == intervalMs && samples.center == x) return
        try {
            showNotice(ms)
        } catch (_: SecurityException) {
            return pause("Notification unavailable · polling paused")
        }
        job?.let {
            it.cancel(false)
            if (intervalMs != ms) samples.invalidate()
        }
        intervalMs = ms
        samples.move(x)
        val id = samples.generation
        status = "Active · Polling every $ms ms"
        job = worker.scheduleWithFixedDelay({
            val dark = read(x)
            main.post {
                if (id != samples.generation) return@post
                if (!allowed(context)) {
                    pause("Notifications disabled · polling paused")
                    tint.accept(null)
                } else tint.accept(dark)
            }
        }, 0, ms.toLong(), TimeUnit.MILLISECONDS)
    }

    fun stop() {
        val current = job ?: return
        samples.invalidate()
        current.cancel(false)
        job = null
        manager.cancel(ID)
        status = "Polling paused"
    }

    fun close() {
        stop()
        worker.shutdownNow()
    }

    private fun read(x: Int): Boolean? {
        try {
            if (window?.isBinderAlive != true)
                window = Class.forName("android.os.ServiceManager").getMethod("getService", String::class.java)
                    .invoke(null, "window") as? IBinder
            val service = window ?: return null
            val pipe = ParcelFileDescriptor.createPipe()
            ParcelFileDescriptor.AutoCloseInputStream(pipe[0]).bufferedReader().use { input ->
                pipe[1].use { service.dumpAsync(it.fileDescriptor, arrayOf("displays")) }
                val result = parse(input, x)
                while (input.skip(8192) > 0) { /* drain pipe */ }
                return result
            }
        } catch (_: ReflectiveOperationException) {
        } catch (_: IOException) {
        } catch (_: RemoteException) {
        } catch (_: RuntimeException) {
        }
        return null
    }
}