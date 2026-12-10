package lk.sihela.keyboard.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

/** Receives the package installer's progress for an update started by [Updater]. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android shows its own "Update this app?" screen.
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirm) }
                        .onFailure { Updater.onInstallResult(false, "Android didn't show the install screen. Open the app and tap Install again.") }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Updater.onInstallResult(true, null)
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.onInstallCancelled()
            else -> {
                val reason = when (status) {
                    PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                        "This update isn't signed by the developer of සිhela, so Android refused it. Please don't uninstall " +
                            "the app to get around this."
                    PackageInstaller.STATUS_FAILURE_STORAGE -> "There isn't enough free space for the update."
                    else -> intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)?.let { "The update wasn't installed: $it" }
                }
                Updater.onInstallResult(false, reason)
            }
        }
    }
}
