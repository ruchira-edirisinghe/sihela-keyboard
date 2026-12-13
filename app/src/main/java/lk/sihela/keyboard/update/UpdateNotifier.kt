package lk.sihela.keyboard.update

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.R
import lk.sihela.keyboard.settings.MainActivity
import lk.sihela.keyboard.settings.Screens

/**
 * Tells the user when a new version is out: about twice a day, when the phone has internet,
 * Android runs [UpdateCheckJob], which asks GitHub for the latest version (the same request as
 * the check in the app) and posts one notification per new version. Off when either update
 * setting is off. Nothing else is sent.
 */
object UpdateNotifier {
    private const val JOB_ID = 0x5148 // "SH"
    private const val CHANNEL = "updates"
    private const val NOTIFICATION_ID = 7
    private const val INTERVAL_MS = 12 * 60 * 60 * 1000L

    fun enabled(prefs: Prefs) = prefs.autoUpdateCheck && prefs.updateNotifications

    /** Starts (or stops) the regular check to match the settings. Cheap to call often. */
    fun schedule(ctx: Context) {
        val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        if (!enabled(Prefs(ctx))) { js.cancel(JOB_ID); return }
        if (js.getPendingJob(JOB_ID) != null) return
        val job = JobInfo.Builder(JOB_ID, ComponentName(ctx, UpdateCheckJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(INTERVAL_MS)
            .build()
        runCatching { js.schedule(job) }
    }

    /** True when Android lets the app post notifications (Android 13+ asks the user). */
    fun allowed(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return ctx.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() == true
    }

    /** Checks GitHub now (on the calling thread) and notifies about a version not notified before. */
    internal fun checkNow(ctx: Context) {
        val prefs = Prefs(ctx)
        if (!enabled(prefs)) return
        val release = Updater.fetchLatest()
        prefs.lastUpdateCheck = System.currentTimeMillis()
        if (!Updater.isNewer(release.version, Updater.currentVersion(ctx))) return
        if (prefs.notifiedVersion == release.version) return
        if (!allowed(ctx)) return
        notify(ctx, release.version, prefs.userName)
        prefs.notifiedVersion = release.version
    }

    private fun notify(ctx: Context, version: String, name: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "New versions", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "When a new version of සිhela is out"
            }
        )
        val open = Intent(ctx, MainActivity::class.java)
            .putExtra("screen", Screens.UPDATES)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_update)
            .setContentTitle("සිhela $version is out")
            .setContentText((if (name.isNotEmpty()) "$name, tap" else "Tap") + " to see what's new and update.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIFICATION_ID, n) }
    }
}

/** The regular background check; see [UpdateNotifier]. */
class UpdateCheckJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Thread {
            val ok = runCatching { UpdateNotifier.checkNow(applicationContext) }.isSuccess
            // A failed check (no internet after all, GitHub busy) is tried again later.
            jobFinished(params, !ok)
        }.apply { name = "update-check"; isDaemon = true }.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true
}
