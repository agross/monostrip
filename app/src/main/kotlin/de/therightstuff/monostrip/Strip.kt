package de.therightstuff.monostrip

import android.app.*
import android.content.*
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.*
import android.hardware.display.DisplayManager
import android.os.*
import android.provider.Settings
import android.service.notification.*
import android.view.*
import android.widget.*
import java.util.*

import android.view.WindowManager.LayoutParams

class Strip : NotificationListenerService() {
    companion object {
        var active: Strip? = null
        var shown = 0
        var stats = "Waiting for notification access"
        var changed: Runnable? = null
        var tintState = ""
    }

    private lateinit var wm: WindowManager
    private var lockHost: LockOverlay? = null
    private var row: LinearLayout? = null
    private var statusBarVisible: Boolean? = null
    private val handler = Handler(Looper.getMainLooper())
    lateinit var events: TintEvents
    lateinit var shizuku: ShizukuEvents
    lateinit var polling: Polling
    lateinit var offsets: AutoOffset
    private lateinit var displays: DisplayManager
    private var rotation = -1
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) {}
        override fun onDisplayRemoved(id: Int) {}
        override fun onDisplayChanged(id: Int) {
            // Opposite landscape orientations can have identical configurations.
            if (id == Display.DEFAULT_DISPLAY && active === this@Strip && currentRotation() != rotation)
                geometryChanged()
        }
    }

    private fun currentRotation() = displays.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: -1

    private fun geometryChanged() {
        hide()
        offsets.invalidate(true)
        schedule()
    }

    private var lastLocked: Boolean? = null
    private var source = ""
    private var currentDark: Boolean? = null
    private var wakeStarted = 0L
    private lateinit var power: PowerManager
    private lateinit var keyguard: KeyguardManager
    private val unlockCheck = Runnable { checkUnlock() }
    private val render = Runnable { refresh() }

    fun overlayChanged() {
        if (lockHost != null && lockHost !== LockOverlay.connected) hide()
        schedule()
    }

    private fun onTint(dark: Boolean?) {
        val state = when (dark) {
            null -> "Auto unavailable · using manual color"
            true -> "Automatic · black"
            false -> "Automatic · white"
        }
        if (state == tintState) return
        tintState = state
        currentDark = dark
        val black = dark ?: getSharedPreferences("strip", 0).getBoolean("dark", false)
        row?.let {
            for (i in 0 until it.childCount)
                (it.getChildAt(i) as ImageView).setColorFilter(if (black) Color.BLACK else Color.WHITE, PorterDuff.Mode.SRC_IN)
        }
        changed?.run()
    }

    private val lockSettings = object : android.database.ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            if (active === this@Strip && keyguard.isKeyguardLocked) {
                handler.removeCallbacks(render)
                refresh()
            }
        }
    }

    private fun checkUnlock() {
        if (active !== this || !power.isInteractive) return
        if (keyguard.isKeyguardLocked) return waitForUnlock()
        handler.removeCallbacks(render)
        refresh()
    }

    private fun waitForUnlock() {
        if (!handler.hasCallbacks(unlockCheck)) {
            val elapsed = SystemClock.uptimeMillis() - wakeStarted
            handler.postDelayed(unlockCheck, WakeCheck.nextDelay(elapsed))
        }
    }

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (active !== this@Strip) return
            handler.removeCallbacks(unlockCheck)
            handler.removeCallbacks(render)
            if (i.action == Intent.ACTION_SCREEN_OFF && !power.isInteractive) {
                hide()
                offsets.setEnabled(false, resources.displayMetrics.widthPixels)
                return report("Strip paused")
            }
            wakeStarted = SystemClock.uptimeMillis()
            refresh()
        }
    }

    override fun onCreate() {
        super.onCreate()
        events = TintEvents(this, ::onTint)
        shizuku = ShizukuEvents(this, ::onTint)
        polling = Polling(this, ::onTint)
        offsets = AutoOffset(this, ::schedule)
        wm = requireNotNull(getSystemService(WindowManager::class.java))
        displays = requireNotNull(getSystemService(DisplayManager::class.java))
        displays.registerDisplayListener(displayListener, handler)
        power = requireNotNull(getSystemService(PowerManager::class.java))
        keyguard = requireNotNull(getSystemService(KeyguardManager::class.java))
        for (key in LockVisibility.KEYS)
            contentResolver.registerContentObserver(Settings.Secure.getUriFor(key), false, lockSettings)
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        filter.addAction(Intent.ACTION_SCREEN_ON)
        filter.addAction(Intent.ACTION_USER_PRESENT)
        registerReceiver(screen, filter, RECEIVER_NOT_EXPORTED)
    }

    private var diagnostics: ProfileCounts? = null

    override fun onListenerConnected() {
        if (BuildConfig.BUILD_TYPE == "diagnostic" || BuildConfig.BUILD_TYPE == "overlay") {
            diagnostics = ProfileCounts()
        }
        active = this
        schedule()
    }

    override fun onListenerDisconnected() = stop()

    override fun onDestroy() {
        contentResolver.unregisterContentObserver(lockSettings)
        displays.unregisterDisplayListener(displayListener)
        unregisterReceiver(screen)
        stop()
        events.close()
        shizuku.close()
        polling.close()
        offsets.close()
        super.onDestroy()
    }

    private fun stop() {
        diagnostics = null
        offsets.setEnabled(false, 0)
        handler.removeCallbacks(unlockCheck)
        handler.removeCallbacks(render)
        source = ""
        currentDark = null
        tintState = ""
        events.setEnabled(false)
        shizuku.setEnabled(false)
        hide()
        if (active === this) {
            active = null
            report("Listener disconnected")
        }
    }

    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        if (active === this) geometryChanged()
    }

    override fun onNotificationPosted(n: StatusBarNotification) {
        val counts = diagnostics
        if (counts != null && !isOwnNotification(n)) counts[n].posted++
        schedule()
    }
    override fun onNotificationRemoved(n: StatusBarNotification) = schedule()
    override fun onNotificationRankingUpdate(m: RankingMap) = schedule()
    override fun onSilentStatusBarIconsVisibilityChanged(hideSilent: Boolean) = schedule()

    fun schedule() {
        // Coalesce bursts without postponing the first pending frame.
        if (!handler.hasCallbacks(render)) handler.postDelayed(render, 80)
    }

    fun stopLogs() {
        events.close()
        currentDark = null
        tintState = ""
        schedule()
    }

    private fun report(s: String, count: Int = 0) {
        stats = s
        shown = count
        changed?.run()
    }

    private fun hide() {
        polling.stop()
        row?.let {
            try { wm.removeViewImmediate(it) }
            catch (_: IllegalArgumentException) { /* Service already unbound. */ }
            row = null
            statusBarVisible = null
        }
        lockHost = null
        wm = requireNotNull(getSystemService(WindowManager::class.java))
    }

    private fun followStatusBar(strip: View) {
        // Keep the window receiving insets even when the row is transparent.
        strip.alpha = 0f
        strip.setOnApplyWindowInsetsListener { view, insets ->
            val visible = insets.isVisible(WindowInsets.Type.statusBars())
            if (view === row && visible != statusBarVisible) {
                statusBarVisible = visible
                if (visible) {
                    // Recheck keyguard, eligibility and geometry before revealing any icons.
                    schedule()
                } else {
                    view.alpha = 0f
                    polling.stop()
                    report("Status bar hidden")
                }
            }
            insets
        }
    }

    private fun unavailable(reason: String) {
        hide()
        report(reason)
    }

    private fun dp(n: Int) = Math.round(n * resources.displayMetrics.density)

    internal inline fun load(
        icon: Icon?,
        item: StatusBarNotification,
        loadNormally: (Icon) -> Drawable? = { it.loadDrawable(this) }
    ): Drawable? {
        if (icon == null || icon.type == Icon.TYPE_URI || icon.type == Icon.TYPE_URI_ADAPTIVE_BITMAP) return null
        val workResource = icon.type == Icon.TYPE_RESOURCE && item.otherProfile()
        // An unqualified resource ID belongs to the posting APK. It may also exist in MonoStrip.
        if (workResource && icon.resPackage.isEmpty()) return profileResource(icon, item)
        val drawable = try { loadNormally(icon)?.mutate() } catch (_: RuntimeException) { null }
        return if (drawable == null && workResource) profileResource(icon, item) else drawable
    }

    // Some personal contexts cannot resolve an APK installed only for the posting user.
    private fun profileResource(icon: Icon, item: StatusBarNotification): Drawable? {
        return try {
            val pkg = icon.resPackage.ifEmpty { item.packageName }
            val apps = getSystemService(LauncherApps::class.java) ?: return null
            val info = apps.getApplicationInfo(pkg, 0, item.user)
            packageManager.getResourcesForApplication(info).getDrawable(icon.resId, null).mutate()
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (_: RuntimeException) {
            // Profile access can change between the snapshot and the resource lookup.
            null
        }
    }

    private fun glyph(icon: Drawable): Drawable {
        if (icon is Animatable) return icon
        val n = TileMask.SIZE
        val bounds = icon.copyBounds()
        return try {
            val sample = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            icon.setBounds(0, 0, n, n)
            icon.draw(Canvas(sample))
            val pixels = IntArray(n * n)
            sample.getPixels(pixels, 0, n, 0, 0, n, n)
            val crop = TileMask.extract(pixels) ?: return icon
            val mask = Bitmap.createBitmap(
                pixels, crop.y * n + crop.x, n, crop.size, crop.size, Bitmap.Config.ARGB_8888
            )
            BitmapDrawable(resources, mask)
        } catch (_: RuntimeException) {
            // Hardware bitmaps and some other drawables cannot draw on a software canvas.
            icon
        } finally {
            icon.bounds = bounds
        }
    }

    private fun isOwnNotification(item: StatusBarNotification): Boolean {
        if (packageName == item.packageName) return true
        // Android posts the overlay warning on behalf of this app.
        val alert = "com.android.server.wm.AlertWindowNotification - $packageName"
        return item.packageName == "android" && (alert == item.tag || alert == item.notification.channelId)
    }

    internal fun refresh() {
        if (active !== this) return
        val p = getSharedPreferences("strip", 0)
        val listen = p.getBoolean("enabled", true) && p.getBoolean("auto", true) &&
            !p.getBoolean("pill", true) && Settings.canDrawOverlays(this)
        val next = if (listen) p.getString("source", "logs") ?: "logs" else ""
        if (next != source) {
            polling.stop()
            events.setEnabled(false)
            shizuku.setEnabled(false)
            currentDark = null
            tintState = ""
            source = next
            events.setEnabled(source == "logs")
            shizuku.setEnabled(source == "shizuku")
        }
        if (!p.getBoolean("enabled", true) || !Settings.canDrawOverlays(this) || !power.isInteractive) {
            handler.removeCallbacks(unlockCheck)
            offsets.setEnabled(false, resources.displayMetrics.widthPixels)
            return unavailable("Strip paused")
        }
        val locked = keyguard.isKeyguardLocked
        val target = if (locked) LockOverlay.connected else null
        val newRotation = currentRotation()
        if (target !== lockHost || lastLocked != locked || rotation != newRotation) hide()
        rotation = newRotation
        val lock = if (locked) LockVisibility.read(this) else null
        if (lock != null) {
            waitForUnlock()
            if (target == null) return unavailable("Lock screen overlay off")
            if (!lock.enabled) return unavailable("Lock screen notifications disabled")
        } else handler.removeCallbacks(unlockCheck)
        val host = target ?: this
        wm = host.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = wm.currentWindowMetrics
        val width = metrics.bounds.width()
        val size = p.getInt("size", 16)
        val height = dp(size) + 2 * dp(3)
        val nav = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
        val bottom = metrics.bounds.height() - nav.bottom - height
        if (bottom < 0) return unavailable("No room at this offset")
        val landscape = width > metrics.bounds.height()
        val y = dp(VerticalOffsets.read(p, landscape)).coerceIn(0, bottom)
        val inside = y < metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
        val automatic = p.getBoolean("autoOffset", true) && inside && AutoOffset.granted(this)
        offsets.setEnabled(automatic, width, rotation)
        if (lastLocked != null && lastLocked != locked) offsets.invalidate(false)
        lastLocked = locked
        val edge = offsets.edge(locked)
        val manual = if (locked) dp(p.getInt("lockX", LockPlacement.DEFAULT_X_DP)) else dp(p.getInt("x", 14))
        val pill = p.getBoolean("pill", true)
        val geometry = LockPlacement.Row.create(edge != null, pill, dp(5), dp(size), dp(size + 4))
        val camera = metrics.windowInsets.displayCutout
        val cutouts = camera?.boundingRects.orEmpty().map {
            LockPlacement.Cutout(it.left, it.top, it.right, it.bottom, it == camera?.boundingRectLeft)
        }
        val position = geometry.place(p.getInt("count", 4), manual, edge, dp(p.getInt("offsetGap", 0)),
            width, nav.left, nav.right, y, height, cutouts, dp(4))
        offsets.status = when {
            !inside -> "Below the status bar · manual offsets"
            edge == null -> "Using manual offsets until bounds are available"
            else -> (if (locked) "Lock screen" else "Status bar") +
                " · ${Math.round(position.x / resources.displayMetrics.density)} dp from left"
        }
        if (position.count == 0) return unavailable("No room at this offset")
        val all = try { activeNotifications } catch (_: RuntimeException) { null }
            ?: return unavailable("Waiting for notifications")
        val icons = ArrayList<Drawable>()
        val seen = HashSet<String>()
        val rankings = currentRanking
        val rank = Ranking()
        val hideSilent = requireNotNull(getSystemService(NotificationManager::class.java)).shouldHideSilentStatusBarIcons()
        var saved = 0
        var loaded = 0
        var eligible = 0
        val profiles = if (locked) null else diagnostics
        profiles?.resetSnapshot()
        for (item in all) {
            if (isOwnNotification(item)) continue
            val counts = profiles?.get(item)
            if (counts != null) counts.active++
            val ranked = rankings?.getRanking(item.key, rank) == true
            if (ranked) {
                if (rank.isSuspended || rank.isAmbient) continue
                if (rank.suppressedVisualEffects and NotificationManager.Policy.SUPPRESSED_EFFECT_STATUS_BAR != 0) continue
                if (hideSilent && rank.importance < NotificationManager.IMPORTANCE_DEFAULT) continue
            }
            val decision = lock?.forItem(item, if (ranked) rank else null) ?: LockVisibility.Result.SHOW
            if (decision == LockVisibility.Result.HIDE) continue
            eligible++
            if (counts != null) counts.eligible++
            val n = item.notification
            val key = "${item.userId}/${item.packageName}"
            if (decision == LockVisibility.Result.REDACT) {
                // Dynamic icons can reveal private information. Never load the private original.
                val safe = load(n.publicVersion?.smallIcon, item) ?: getDrawable(android.R.drawable.ic_lock_lock)
                if (safe != null && seen.add(key)) icons.add(safe.mutate())
                continue
            }
            var d: Drawable? = null
            try {
                val original = n.extras.getParcelable("oplus_small_icon", Icon::class.java)
                if (original != null) {
                    saved++
                    d = load(original, item)
                    if (d != null) {
                        loaded++
                        if (counts != null) counts.recovered++
                    } else if (counts != null) counts.failed++
                }
                if (d == null && !p.getBoolean("originals", false)) {
                    d = load(n.smallIcon, item)
                    if (counts != null) {
                        if (d != null) counts.fallback++ else counts.failed++
                    }
                }
            } catch (_: RuntimeException) {
                if (counts != null) counts.failed++
                continue
            }
            if (d != null && seen.add(key)) icons.add(d)
        }
        val count = minOf(icons.size, position.count)
        val status = "$eligible eligible  ·  $saved saved  ·  $loaded recovered" + (profiles?.toString() ?: "")
        if (count == 0) return unavailable("$status\nNo matching icons")
        if (locked != keyguard.isKeyguardLocked || !power.isInteractive || rotation != currentRotation()) {
            hide()
            return schedule()
        }
        val existing = row
        val strip = existing ?: run {
            lockHost = target
            LinearLayout(host).also {
                row = it
                // Keyguard owns its own status area independently of the foreground app.
                if (!locked) followStatusBar(it)
                it.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            }
        }
        strip.removeAllViews()
        val auto = p.getBoolean("auto", true)
        val follow = auto && !pill
        if (!follow) {
            currentDark = null
            tintState = if (!auto) "Manual" else "Automatic · white on dark background"
        }
        if (follow && currentDark == null) tintState = "Using manual color until an update arrives"
        val black = if (auto && pill) false else currentDark ?: p.getBoolean("dark", false)
        strip.background = GradientDrawable().apply {
            setColor(if (pill) 0xEB121918.toInt() else Color.TRANSPARENT)
            cornerRadius = dp(24).toFloat()
        }
        strip.setPadding(geometry.padding, dp(3), geometry.padding, dp(3))
        for (i in 0 until count) {
            val v = ImageView(this)
            v.setImageDrawable(glyph(icons[i]))
            v.setColorFilter(if (black) Color.BLACK else Color.WHITE, PorterDuff.Mode.SRC_IN)
            v.scaleType = ImageView.ScaleType.FIT_CENTER
            val cell = LinearLayout.LayoutParams(geometry.cell, dp(size))
            if (i > 0) cell.marginStart = geometry.spacing
            strip.addView(v, cell)
        }
        val flags = LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE or
            LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS
        val type = if (locked) LayoutParams.TYPE_ACCESSIBILITY_OVERLAY else LayoutParams.TYPE_APPLICATION_OVERLAY
        val lp = LayoutParams(-2, -2, type, flags, PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.LEFT
        lp.setFitInsetsTypes(0)
        lp.layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        lp.x = position.x
        lp.y = y
        lp.alpha = minOf(0.8f, requireNotNull(getSystemService(android.hardware.input.InputManager::class.java))
            .maximumObscuringOpacityForTouch)
        lp.title = if (locked) "MonoStripLock" else "MonoStrip"
        try {
            // WindowManager owns the row before the first frame attaches it.
            if (existing == null) wm.addView(strip, lp) else wm.updateViewLayout(strip, lp)
            if (!locked && statusBarVisible != true) return
            strip.alpha = 1f
            if (locked) polling.stop()
            else if (source == "poll") polling.start(lp.x + geometry.width(count) / 2, Polling.interval(p))
            report(status, count)
        } catch (e: RuntimeException) {
            unavailable("Overlay unavailable · ${e.javaClass.simpleName}")
        }
    }
}