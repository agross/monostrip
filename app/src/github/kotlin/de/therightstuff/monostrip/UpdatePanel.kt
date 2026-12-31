package de.therightstuff.monostrip

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import java.io.File
import java.text.DateFormat
import java.util.Date

internal fun Main.addUpdates(): UpdateControls {
    group("APP UPDATES")
    return UpdatePanel(this, text("", 14, ink), ::button)
}

private class UpdatePanel(
    private val activity: Activity,
    private val status: TextView,
    button: (String, () -> Unit) -> Button,
) : UpdateControls {
    private val prefs = Updates.store(activity)
    private val directory = File(activity.cacheDir, "updates")
    private var offer: Offer? = null
    private var transfer: UpdateTransfer? = null
    private var checking = false
    private var message = ""
    private var current = false
    private val check = button("Check for updates") { checkNow() }
    private val download = button("Download and install") { begin() }
    private val access = button("Open installation settings") {
        launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}")), 71)
    }
    private val direct = button("Direct APK link") {
        offer?.let { launch(Intent(Intent.ACTION_VIEW, Uri.parse(it.url)), 73) }
    }
    private val cancel = button("Cancel download") {
        close()
        show("Download cancelled.")
    }

    init {
        UpdateNotice.prepare(activity)
        UpdateJob.schedule(activity)
        // Also remove abandoned transfers after process death or a successful upgrade.
        directory.listFiles()?.forEach { it.delete() }
    }

    private fun show(text: String) {
        message = text
        render(Updates.cached(activity))
    }

    override fun open(intent: Intent) {
        if (intent.action != UpdateNotice.OPEN) return
        val scroll = activity.requireViewById<android.widget.ScrollView>(R.id.settings_scroll)
        val panel = status.parent as View
        scroll.post { scroll.scrollTo(0, panel.top) }
    }

    override fun refresh() {
        val state = Updates.cached(activity)
        // The scheduled check can finish while Android is asking for permission.
        if (state.offer != null && !state.failed) UpdateNotice.publish(activity, state)
        render(state)
    }

    private fun render(state: CheckState) {
        val retry = state.retryAt > System.currentTimeMillis()
        if (transfer == null) offer = state.offer
        val selected = offer
        val blocked = selected != null && prefs.getString("blocked", null) == selected.version
        val idle = !checking && transfer == null
        check.isEnabled = idle
        fun Button.visible(visible: Boolean) { visibility = if (visible) View.VISIBLE else View.GONE }
        download.visible(idle && selected != null && (!blocked || current))
        direct.visible(idle && selected != null && !blocked)
        access.visible(download.visibility == View.VISIBLE && !activity.packageManager.canRequestPackageInstalls())
        cancel.visible(transfer != null)
        status.text = buildString {
            if (selected != null) {
                appendLine((if (current && !state.failed) "Available" else "Last known") + ": ${selected.version}")
                if (selected.notes.isNotBlank()) appendLine(selected.notes)
            }
            if (blocked) appendLine(if (current) "Check complete. Retry the verified download."
                else "Cannot verify this update. Check for updates again.")
            if (access.visibility == View.VISIBLE) appendLine("Allow MonoStrip to install apps to use the Android installer.")
            if (retry) appendLine("GitHub limit. Try again after ${DateFormat.getDateTimeInstance().format(Date(state.retryAt))}.")
            append(message)
        }.trim()
        status.visibility = if (status.text.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun checkNow() {
        checking = true
        show("Checking…")
        Updates.check(activity) { state ->
            if (activity.isDestroyed) return@check
            checking = false
            current = !state.failed
            show(when {
                state.failed -> "Check failed. Try Check for updates again when online."
                state.offer == null -> "MonoStrip is up to date."
                else -> ""
            })
        }
    }

    private fun begin() {
        val selected = offer ?: return
        if (!activity.packageManager.canRequestPackageInstalls()) {
            access.performClick()
            return
        }
        val task = UpdateTransfer()
        transfer = task
        show("Downloading…")
        val file = File(directory, "${java.util.UUID.randomUUID()}.apk")
        Thread {
            var last = -1L
            val error = runCatching {
                task.download(activity.applicationContext, selected, file) { bytes ->
                    if (bytes / 131072 != last) {
                        last = bytes / 131072
                        activity.runOnUiThread { if (transfer === task) show("Downloaded ${bytes / 1024} KiB…") }
                    }
                }
            }.exceptionOrNull()
            activity.runOnUiThread {
                if (transfer !== task || error != null) file.delete()
                if (transfer !== task) return@runOnUiThread
                transfer = null
                when {
                    error is VerificationFailure -> {
                        current = false
                        prefs.edit().putString("blocked", selected.version).apply()
                        show("")
                    }
                    error != null -> show("Download failed. Check connectivity and free space, then try again.")
                    !activity.hasWindowFocus() -> {
                        file.delete()
                        show("Download interrupted. Try again.")
                    }
                    else -> install(file)
                }
            }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun install(file: File) {
        message = ""
        val uri = Uri.parse("content://${activity.packageName}.updates/${file.name}")
        launch(Intent(Intent.ACTION_INSTALL_PACKAGE, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .putExtra(Intent.EXTRA_RETURN_RESULT, true), 72)
    }

    private fun launch(intent: Intent, code: Int) {
        try {
            activity.startActivityForResult(intent, code)
        } catch (_: RuntimeException) {
            if (code == 72) directory.deleteRecursively()
            show("Android could not open this action. Check available apps and permissions, then try again.")
        }
    }

    override fun result(request: Int, result: Int) {
        when (request) {
            71 -> show(if (activity.packageManager.canRequestPackageInstalls())
                "Access granted. Choose Download and install to continue." else "Installation access denied. Try again when ready.")
            72 -> {
                directory.deleteRecursively()
                show(when (result) {
                    Activity.RESULT_OK -> "Update installed."
                    Activity.RESULT_CANCELED -> "Installation cancelled."
                    else -> "Installation failed. Check storage and permissions, then try again."
                })
            }
        }
    }

    override fun close() {
        transfer?.cancel()
        transfer = null
    }
}
