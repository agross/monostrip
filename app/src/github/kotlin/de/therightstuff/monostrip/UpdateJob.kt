package de.therightstuff.monostrip

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.util.concurrent.TimeUnit

class UpdateJob : JobService() {
    companion object {
        private const val ID = 7

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            if (scheduler.getPendingJob(ID) == null) {
                scheduler.schedule(JobInfo.Builder(ID, ComponentName(context, UpdateJob::class.java))
                    .setPeriodic(TimeUnit.DAYS.toMillis(1))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true).build())
            }
        }
    }

    private var running: JobParameters? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running = params
        Updates.check(applicationContext) {
            if (running === params) {
                running = null
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running = null
        return false
    }
}

object Updates {
    // Only the main thread registers callers and publishes results.
    private val callbacks = mutableListOf<(CheckState) -> Unit>()

    fun store(context: Context) = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    fun cached(context: Context): CheckState {
        val prefs = store(context)
        val version = prefs.getString("version", null)
        val installed = installedPackage(context).versionName!!
        val offer = version?.takeIf { newer(it, installed) }?.let {
            Offer(it, prefs.getString("notes", null).orEmpty())
        }
        if (version != null && offer == null) {
            UpdateNotice.clear(context)
            prefs.edit().remove("version").remove("notes").apply()
        }
        return CheckState(offer, prefs.getLong("retry", 0), prefs.getBoolean("failed", false))
    }

    fun check(context: Context, done: (CheckState) -> Unit) {
        callbacks.add(done)
        if (callbacks.size > 1) return
        val app = context.applicationContext
        val previous = cached(app)
        Thread {
            val state = previous.check(installedPackage(app).versionName!!, System.currentTimeMillis()) {
                UpdateTransfer().latest()
            }
            store(app).edit().putString("version", state.offer?.version)
                .putString("notes", state.offer?.notes).putLong("retry", state.retryAt)
                .putBoolean("failed", state.failed).commit()
            Handler(Looper.getMainLooper()).post {
                UpdateNotice.publish(app, state)
                val waiting = callbacks.toList()
                callbacks.clear()
                waiting.forEach { it(state) }
            }
        }.start()
    }
}
