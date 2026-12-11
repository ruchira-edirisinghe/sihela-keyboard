package lk.sihela.keyboard.otp

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import lk.sihela.keyboard.Prefs

/**
 * Reads codes from notifications of any app: SMS apps, WhatsApp, Gmail, Outlook, banks.
 *
 * On Android 15+ the system may replace OTP notifications with "Sensitive notification
 * content hidden" for apps it does not trust. That shows up in the settings screen's OTP log;
 * the fix is the one-time ADB grant described there (or linking a companion device).
 */
class OtpNotificationListener : NotificationListenerService() {

    companion object {
        @Volatile private var instance: OtpNotificationListener? = null

        val isConnected: Boolean get() = instance != null

        /**
         * Runs the listener only while "codes from notifications" is on. Switched off, the
         * system stops waking the app for every notification on the phone.
         */
        fun sync(context: Context) {
            if (Prefs(context).otpFromNotifications) {
                runCatching { requestRebind(ComponentName(context, OtpNotificationListener::class.java)) }
            } else {
                runCatching { instance?.requestUnbind() }
            }
        }

        /** Dismisses the notification a used code came from ("clean up after use"). */
        fun dismiss(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }

        private val ignoredPackages = setOf("android", "com.android.systemui")
    }

    override fun onListenerConnected() {
        // Turned off in the settings: let go, so notifications don't keep waking the app.
        if (!Prefs(this).otpFromNotifications) {
            runCatching { requestUnbind() }
            return
        }
        instance = this
        // Pick up a code that arrived just before the listener (re)connected.
        val now = System.currentTimeMillis()
        runCatching { activeNotifications }.getOrNull()
            ?.filter { now - it.postTime < OtpStore.VALID_MS }
            ?.sortedBy { it.postTime }
            ?.forEach { handle(it) }
    }

    override fun onListenerDisconnected() {
        instance = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn)

    private fun handle(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName || sbn.packageName in ignoredPackages) return
        if (!Prefs(this).otpFromNotifications) return
        val n = sbn.notification
        if ((n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE)) != 0) return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return // the child notifications carry the text
        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val (text, time) = newestText(extras, sbn.postTime)
        if (text.isBlank()) return
        OtpIntake.process(
            this,
            text,
            AppNames.label(this, sbn.packageName),
            title,
            sbn.key,
            time,
        )
    }

    /**
     * Only the newest message. A chat notification keeps older messages too; reading those with
     * the notification's new time would offer an hours-old code as fresh.
     */
    private fun newestText(extras: Bundle, postTime: Long): Pair<String, Long> {
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        @Suppress("DEPRECATION")
        val last = extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.lastOrNull() as? Bundle
        if (last != null) {
            val text = last.getCharSequence("text")?.toString().orEmpty()
            val time = last.getLong("time", postTime).takeIf { it > 0 } ?: postTime
            return listOfNotNull(title, text).joinToString("\n") to time
        }
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
        if (!lines.isNullOrEmpty()) return listOfNotNull(title, lines.last().toString()).joinToString("\n") to postTime
        val parts = LinkedHashSet<String>()
        title?.let { parts += it }
        extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.let { parts += it.toString() }
        extras.getCharSequence(Notification.EXTRA_TEXT)?.let { parts += it.toString() }
        return parts.joinToString("\n") to postTime
    }
}
