package lk.singlish.keyboard.otp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import lk.singlish.keyboard.Prefs

/**
 * Reads incoming SMS for codes (needs the SMS permission). Works without notification
 * access, and is not affected by Android hiding OTP notifications.
 *
 * Note: Android 17 holds plain OTP SMS back for 3 hours from apps that target API 37+.
 * This app targets 36 so the broadcast still arrives immediately.
 */
class SmsOtpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!Prefs(context).otpFromSms) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        messages.groupBy { it.originatingAddress ?: "" }.forEach { (sender, parts) ->
            val body = parts.joinToString("") { it.messageBody.orEmpty() }
            val time = parts.maxOfOrNull { it.timestampMillis }?.takeIf { it > 0 } ?: System.currentTimeMillis()
            OtpIntake.process(context, body, "SMS", sender.ifEmpty { null }, null, minOf(time, System.currentTimeMillis()))
        }
    }
}
