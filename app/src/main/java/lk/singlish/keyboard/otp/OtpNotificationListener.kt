package lk.singlish.keyboard.otp

import android.app.Notification
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import lk.singlish.keyboard.Prefs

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

        /** Dismisses the notification a used code came from ("clean up after use"). */
        fun dismiss(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }

        private val ignoredPackages = setOf("android", "com.android.systemui")
    }

    override fun onListenerConnected() {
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
        val text = collectText(extras)
        if (text.isBlank()) return
        OtpIntake.process(
            this,
            text,
            AppNames.label(this, sbn.packageName),
            title,
            sbn.key,
            sbn.postTime,
        )
    }

    private fun collectText(extras: Bundle): String {
        val parts = LinkedHashSet<String>()
        extras.getCharSequence(Notification.EXTRA_TITLE)?.let { parts += it.toString() }
        extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.let { parts += it.toString() }
        extras.getCharSequence(Notification.EXTRA_TEXT)?.let { parts += it.toString() }
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.takeLast(3)?.forEach { parts += it.toString() }
        @Suppress("DEPRECATION")
        extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.takeLast(3)?.forEach { m ->
            (m as? Bundle)?.getCharSequence("text")?.let { parts += it.toString() }
        }
        return parts.joinToString("\n")
    }
}
