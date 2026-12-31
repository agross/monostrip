package de.therightstuff.monostrip

import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*

internal interface UpdateControls {
    fun result(request: Int, result: Int)
    fun close()
    fun refresh()
    fun open(intent: Intent)
}

open class Main : Activity() {
    lateinit var p: SharedPreferences
    lateinit var page: LinearLayout
    lateinit var body: LinearLayout
    lateinit var summary: TextView
    lateinit var stats: TextView
    lateinit var tintLabel: TextView
    lateinit var listener: Button
    lateinit var overlay: Button
    lateinit var sourceAction: Button
    lateinit var lockButton: Button
    lateinit var lockInfo: TextView
    lateinit var offsetInfo: TextView
    lateinit var remeasure: Button
    lateinit var autoSwitch: Switch
    lateinit var sourceHelp: TextView
    lateinit var readerStatus: TextView
    lateinit var intervalLabel: TextView
    lateinit var quickAction: Button
    lateinit var intervalBar: SeekBar
    var primary = 0
    var onPrimary = 0
    var muted = 0
    var ink = 0
    var surface = 0
    private val SEMIBOLD = Typeface.create(Typeface.DEFAULT, 600, false)

    private fun dp(n: Int): Int {
        return Math.round(n * resources.displayMetrics.density)
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        val shape = GradientDrawable()
        shape.setColor(color)
        shape.setCornerRadius(dp(radius).toFloat())
        return shape
    }

    private fun column(): LinearLayout {
        val layout = LinearLayout(this)
        layout.setOrientation(LinearLayout.VERTICAL)
        return layout
    }

    internal fun group(title: String) {
        body = page
        val caption = text(title, 12, muted)
        caption.setAccessibilityHeading(true)
        caption.setTypeface(Typeface.DEFAULT_BOLD)
        caption.setLetterSpacing(0.08f)
        caption.setPadding(dp(2), dp(18), 0, dp(6))
        body = column()
        body.setPadding(dp(14), dp(6), dp(14), dp(6))
        body.setBackground(rounded(getColor(R.color.surface_container), 20))
        page.addView(body, -1, -2)
    }

    private fun overview() {
        val foreground = getColor(R.color.on_primary_container)
        val panel = LinearLayout(this)
        panel.setGravity(Gravity.CENTER_VERTICAL)
        panel.setBackground(rounded(getColor(R.color.primary_container), 24))
        panel.setPadding(dp(20), dp(16), dp(20), dp(16))
        page.addView(panel, -1, -2)
        body = column()
        panel.addView(body, LinearLayout.LayoutParams(0, -2, 1f))
        val tag = text("NOTIFICATION ICONS", 11, foreground)
        tag.setLetterSpacing(0.09f)
        tag.setTypeface(Typeface.DEFAULT_BOLD)
        summary = text("", 23, foreground)
        summary.setTypeface(Typeface.DEFAULT_BOLD)
        stats = text("", 14, foreground)
        stats.setPadding(0, 0, dp(8), dp(4))
        val badge = ImageView(this)
        badge.setBackgroundResource(R.drawable.strip_badge)
        badge.setImageResource(R.drawable.mono_m)
        badge.setImageTintList(ColorStateList.valueOf(onPrimary))
        panel.addView(badge, dp(64), dp(64))
    }

    internal fun text(s: String, size: Int, color: Int): TextView {
        val t = TextView(this)
        t.setText(s)
        t.setTextSize(size.toFloat())
        t.setTextColor(color)
        t.setPadding(0, dp(6), 0, dp(6))
        body.addView(t)
        return t
    }

    internal fun button(s: String, action: () -> Unit): Button {
        val b = Button(this)
        b.setText(s)
        b.setAllCaps(false)
        b.setTextColor(onPrimary)
        b.setBackgroundTintList(null)
        b.setBackground(
            RippleDrawable(
                ColorStateList.valueOf((onPrimary and 0x00ffffff) or 0x33000000),
                rounded(primary, 100),
                null,
            )
        )
        b.setMinHeight(dp(50))
        b.setPadding(dp(16), dp(10), dp(16), dp(10))
        b.setStateListAnimator(null)
        val params = LinearLayout.LayoutParams(-1, -2)
        params.setMargins(0, dp(5), 0, dp(5))
        b.setOnClickListener { action() }
        body.addView(b, params)
        return b
    }

    private fun toggle(key: String, label: String, def: Boolean) {
        val s = Switch(this)
        s.setText(label)
        s.setTextSize(16f)
        s.setTextColor(ink)
        s.setTypeface(SEMIBOLD)
        s.setSwitchPadding(dp(10))
        s.setMinHeight(dp(60))
        if (key == "auto") autoSwitch = s
        s.setChecked(p.getBoolean(key, def))
        s.setOnCheckedChangeListener { _, on ->
            p.edit().putBoolean(key, on).apply()
            update()
        }
        body.addView(s, -1, -2)
    }

    private fun slider(key: String, title: String, min: Int, max: Int, def: Int) {
        val row = LinearLayout(this)
        row.setGravity(Gravity.CENTER_VERTICAL)
        body.addView(row, -1, -2)
        val label = TextView(this)
        label.setText(title)
        label.setTextSize(16f)
        label.setTextColor(ink)
        label.setTypeface(SEMIBOLD)
        row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
        val value = TextView(this)
        value.setTextColor(primary)
        value.setTypeface(Typeface.DEFAULT_BOLD)
        row.addView(value)
        val unit = if (key == "count") "" else " dp"
        val bar = SeekBar(this)
        bar.setContentDescription(title)
        bar.setMin(min)
        bar.setMax(max)
        bar.onProgress { v, user ->
            value.text = "$v$unit"
            bar.stateDescription = value.text
            if (user) {
                val edit = p.edit()
                // Preserve the previous shared offset on the first portrait edit after upgrade.
                if (key == "y" && !p.contains("landscapeY")) {
                    edit.putInt("landscapeY", VerticalOffsets.read(p, landscape = true))
                }
                edit.putInt(key, v).apply()
                update()
            }
        }
        bar.progress = p.getInt(key, def)
        value.text = "${bar.progress}$unit"
        bar.stateDescription = value.text
        body.addView(bar, -1, dp(48))
    }

    private fun SeekBar.onProgress(change: (Int, Boolean) -> Unit) {
        setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, v: Int, user: Boolean) =
                    change(v, user)

                override fun onStartTrackingTouch(bar: SeekBar) {}

                override fun onStopTrackingTouch(bar: SeekBar) {}
            }
        )
    }

    private fun update() {
        Strip.active?.schedule()
    }

    private fun chooseSource() {
        val group = RadioGroup(this)
        val sources =
            listOf(
                "logs" to "Device logs · READ_LOGS",
                "shizuku" to "Shizuku · SystemUI events",
                "poll" to "Polling · DUMP",
            )
        for ((key, name) in sources) {
            val radio = RadioButton(this)
            radio.text = name
            radio.setTextColor(ink)
            radio.minHeight = dp(48)
            radio.textSize = 15f
            radio.id = View.generateViewId()
            radio.tag = key
            group.addView(radio, -1, -2)
            if (key == p.getString("source", "logs")) group.check(radio.id)
        }
        group.setOnCheckedChangeListener { g, id ->
            val key = g.findViewById<View>(id)?.tag as? String ?: return@setOnCheckedChangeListener
            p.edit().putString("source", key).apply()
            permissions()
            update()
            if (key == "poll" && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
                requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 8)
        }
        body.addView(group)
        intervalLabel = text("", 15, primary)
        intervalBar = SeekBar(this)
        intervalBar.max = (Polling.MAX_MS - Polling.MIN_MS) / Polling.STEP_MS
        intervalBar.contentDescription = "Polling interval in milliseconds"
        intervalBar.onProgress { v, user ->
            val ms = Polling.MIN_MS + v * Polling.STEP_MS
            showInterval(ms)
            if (user) {
                p.edit().putInt("pollMs", ms).apply()
                update()
            }
        }
        val ms = Polling.interval(p)
        intervalBar.progress = (ms - Polling.MIN_MS) / Polling.STEP_MS
        showInterval(ms)
        body.addView(intervalBar, -1, dp(48))
        sourceHelp = text("", 14, muted)
        sourceAction = button("", ::controlReader)
    }

    private fun showInterval(ms: Int) {
        intervalLabel.text = "Polling interval    $ms ms"
        intervalBar.stateDescription = "$ms milliseconds"
    }

    private fun controlReader() {
        val s = Strip.active ?: return
        val key = p.getString("source", "logs")
        if (!p.getBoolean("auto", true)) {
            autoSwitch.isChecked = true
            return
        }
        when (key) {
            "logs" -> if (s.events.started()) s.stopLogs() else s.events.start()
            "shizuku" ->
                if (s.shizuku.started()) autoSwitch.isChecked = false else s.shizuku.authorize()
            "poll" ->
                if (!Polling.allowed(this))
                    startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                    )
                else autoSwitch.isChecked = false
        }
    }

    private fun permissions() {
        val grantedListener =
            getSystemService(NotificationManager::class.java)
                ?.isNotificationListenerAccessGranted(ComponentName(this, Strip::class.java)) ==
                true
        listener.visibility = if (grantedListener) View.GONE else View.VISIBLE
        overlay.visibility = if (Settings.canDrawOverlays(this)) View.GONE else View.VISIBLE
        summary.text = "${Strip.shown} shown"
        stats.text = Strip.stats
        val connected = LockOverlay.connected != null
        lockButton.text =
            if (connected) "Disable lock screen overlay" else "Open accessibility settings"
        lockInfo.text =
            when {
                !connected ->
                    "Off · Enable MonoStrip lock screen in Accessibility. The service draws icons only and cannot read the screen or control gestures."
                LockVisibility.read(this).enabled ->
                    "Connected · Only eligible icons appear while locked."
                else -> "Connected · Lock screen notifications are disabled."
            }
        autoSwitch.isChecked = p.getBoolean("auto", true)
        val s = Strip.active
        val useOffset = p.getBoolean("autoOffset", true)
        val granted = AutoOffset.granted(this)
        offsetInfo.text =
            when {
                !useOffset -> "Using the manual left offsets."
                !granted ->
                    "Using manual offsets. Grant DUMP and PACKAGE_USAGE_STATS via ADB for automatic placement."
                s == null -> "Waiting for notification access"
                else -> s.offsets.status
            }
        remeasure.visibility = if (useOffset && granted && s != null) View.VISIBLE else View.GONE
        val source = p.getString("source", "logs")
        intervalLabel.visibility = if (source == "poll") View.VISIBLE else View.GONE
        intervalBar.visibility = intervalLabel.visibility
        var status: String
        var action: String
        when (source) {
            "shizuku" -> {
                status = ShizukuEvents.status
                sourceHelp.text =
                    "Start Shizuku after reboot. Stop disconnects MonoStrip and switches to manual color."
                action =
                    if (s?.shizuku?.started() == true) "Stop Shizuku listener"
                    else "Connect Shizuku"
            }
            "poll" -> {
                status = Polling.status
                sourceHelp.text =
                    "Shorter intervals use more power. Requires DUMP and an ongoing notification. Stop switches to manual color."
                action =
                    when {
                        !Polling.allowed(this) -> "Notification settings"
                        s?.polling?.running() == true -> "Stop polling"
                        else -> "Disable polling"
                    }
            }
            else -> {
                status = TintEvents.status
                sourceHelp.text =
                    "Requires READ_LOGS via ADB. Stopping closes the current session. Android may ask again when you restart."
                action = if (s?.events?.started() == true) "Stop log access" else "Start log access"
            }
        }
        val available =
            s != null &&
                p.getBoolean("enabled", true) &&
                !p.getBoolean("pill", true) &&
                Settings.canDrawOverlays(this)
        if (!available)
            status =
                when {
                    s == null -> "Inactive · Notification listener unavailable"
                    !p.getBoolean("enabled", true) -> "Inactive · Strip hidden"
                    p.getBoolean("pill", true) -> "Inactive · Dark background"
                    else -> "Inactive · Allow overlays"
                }
        else if (!autoSwitch.isChecked) {
            status = "Stopped · Manual color"
            action = "Enable automatic color"
        }
        readerStatus.text = status
        for (b in listOf(quickAction, sourceAction)) {
            b.visibility = if (available) View.VISIBLE else View.GONE
            b.text = action
        }
        tintLabel.text = "$status\n${Strip.tintState}"
    }

    private var updates: UpdateControls? = null

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        updates?.result(requestCode, resultCode)
    }

    override fun onDestroy() {
        updates?.close()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        updates?.refresh()
        updates?.open(intent)
    }

    override fun onResume() {
        super.onResume()
        updates?.refresh()
        Strip.changed = Runnable { permissions() }
        permissions()
        update()
    }

    override fun onPause() {
        Strip.changed = null
        super.onPause()
    }

    private fun preset(x: Int, y: Int, pill: Boolean) {
        p.edit()
            .putInt("x", x)
            .putInt("y", y)
            .putInt("landscapeY", VerticalOffsets.initialLandscape(y))
            .putInt("size", if (pill) 16 else 14)
            .putInt("count", if (pill) 4 else 3)
            .putBoolean("dark", false)
            .putBoolean("pill", pill)
            .apply()
        update()
        recreate()
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        p = getSharedPreferences("strip", 0)
        primary = getColor(R.color.primary)
        onPrimary = getColor(R.color.on_primary)
        muted = getColor(R.color.on_surface_variant)
        ink = getColor(R.color.on_surface)
        surface = getColor(R.color.surface)
        val scroll = ScrollView(this)
        scroll.setId(R.id.settings_scroll)
        scroll.setBackgroundColor(surface)
        page = column()
        page.setPadding(dp(18), dp(8), dp(18), dp(28))
        scroll.addView(page)
        val root = FrameLayout(this)
        root.setBackgroundColor(surface)
        root.addView(scroll)
        val backdrop = View(this)
        root.addView(backdrop, -1, 0)
        root.setOnApplyWindowInsetsListener { _, insets ->
            val i =
                insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
            scroll.setPadding(i.left, i.top, i.right, i.bottom)
            backdrop.getLayoutParams().height = i.top
            backdrop.requestLayout()
            WindowInsets.CONSUMED
        }
        setContentView(root)
        body = page
        val heading = text("MonoStrip", 28, ink)
        heading.setTypeface(Typeface.DEFAULT_BOLD)
        heading.setLetterSpacing(-0.028f)
        heading.setAccessibilityHeading(true)
        heading.setPadding(0, dp(8), 0, dp(14))
        overview()
        group("STATUS BAR")
        toggle("enabled", "Show strip", true)
        toggle("originals", "Recovered icons only", false)
        readerStatus = text("", 14, muted)
        quickAction = button("", ::controlReader)
        listener =
            button("Allow notification access") {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        overlay =
            button("Allow display over other apps") {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + packageName),
                    )
                )
            }
        group("LOCK SCREEN")
        lockInfo = text("", 14, muted)
        slider("lockX", "Lock screen · manual left", 0, 320, LockPlacement.DEFAULT_X_DP)
        lockButton =
            button(
                "",
                {
                    val service = LockOverlay.connected
                    if (service != null) service.disableSelf()
                    else startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
            )
        group("PLACEMENT")
        button("Below status bar") { preset(14, VerticalOffsets.BELOW, true) }
        button("Inside status bar") { preset(101, VerticalOffsets.INSIDE, false) }
        text(
            "To hide native icons, choose Do not show in the phone’s Status bar settings.",
            14,
            muted,
        )
        toggle("autoOffset", "Automatic left offset", true)
        offsetInfo = text("", 14, muted)
        remeasure = button("Measure again", { Strip.active?.offsets?.invalidate(false) })

        slider("offsetGap", "Extra gap", 0, 24, 0)
        slider("x", "Unlocked · manual left", 0, 320, 14)
        slider("y", "Portrait · from top", 0, 180, VerticalOffsets.BELOW)
        slider("landscapeY", "Landscape · from top", 0, 180, VerticalOffsets.read(p, landscape = true))
        slider("size", "Icon size", 10, 28, 16)
        slider("count", "Maximum icons", 1, 8, 4)
        toggle("pill", "Dark background", true)
        group("ICON COLOR")
        toggle("auto", "Automatic icon color", true)
        chooseSource()
        tintLabel = text("", 14, primary)
        toggle("dark", "Black icons in manual mode", false)
        val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
        val normalLight = !resources.configuration.isNightModeActive
        button(
                "Test light / dark status bar",
                {
                    val c = requireNotNull(window.insetsController)
                    val light = (c.getSystemBarsAppearance() and mask) == 0
                    c.setSystemBarsAppearance(if (light) mask else 0, mask)
                    backdrop.setBackgroundColor(
                        if (light == normalLight) surface
                        else if (light) Color.WHITE else Color.BLACK
                    )
                },
            )
            .setId(R.id.test_status_bar)
        if (javaClass == Main::class.java) {
            updates = addUpdates()
            if (b == null) updates?.open(intent)
        }
        body = page
        text(
            "Supports portrait and both landscape directions. Lock screen icons follow notification privacy settings. No notification history." +
                if (updates != null) " Only the updater contacts GitHub." else " No internet access.",
            14,
            muted,
        )
    }
}