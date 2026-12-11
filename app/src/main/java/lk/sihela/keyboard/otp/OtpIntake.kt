package lk.sihela.keyboard.otp

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** Shared entry point for every OTP source, plus a small diagnostics log for the settings screen. */
object OtpIntake {

    enum class Result { CODE, HIDDEN_BY_ANDROID, NO_CODE }

    /**
     * Looks for a code in [text] and offers it to [OtpStore].
     * [source] is a short app name ("SMS", "WhatsApp"); [detail] the sender or title.
     */
    fun process(
        context: Context,
        text: String,
        source: String,
        detail: String?,
        notificationKey: String?,
        time: Long = System.currentTimeMillis(),
    ): Result {
        if (OtpExtractor.isRedacted(text)) {
            OtpLog.add(context, source, "Hidden by Android (needs the one-time ADB grant)")
            return Result.HIDDEN_BY_ANDROID
        }
        val code = OtpExtractor.extract(text)
        if (code == null) {
            if (OtpExtractor.hasKeyword(text)) OtpLog.add(context, source, "Mentions a code, but none found")
            return Result.NO_CODE
        }
        if (System.currentTimeMillis() - time > OtpStore.VALID_MS) return Result.NO_CODE
        // The store tells the keyboard at once; the log is written in the background.
        OtpStore.offer(OtpStore.Otp(code, source, detail, time, notificationKey))
        OtpLog.add(context, source, "Code ${OtpLog.mask(code)}")
        return Result.CODE
    }

    /** Copied text: a bare code ("482913") or a whole copied message. */
    fun processClipboard(context: Context, text: String) {
        // A copied 4-digit year ("2024") is far more likely than a code: leave it to the paste chip.
        val bare = OtpExtractor.bareCode(text)?.takeUnless { it.length == 4 && it.toInt() in 1900..2099 }
        if (bare != null) {
            OtpStore.offer(OtpStore.Otp(bare, "Copied", null, System.currentTimeMillis(), null))
            OtpLog.add(context, "Clipboard", "Code ${OtpLog.mask(bare)}")
        } else if (text.length <= 600) {
            process(context, text, "Copied", null, null)
        }
    }
}

/** Friendly names for apps that commonly send codes. */
object AppNames {
    private val known = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp Business",
        "com.google.android.gm" to "Gmail",
        "com.google.android.apps.messaging" to "Messages",
        "com.samsung.android.messaging" to "Messages",
        "com.microsoft.office.outlook" to "Outlook",
        "com.samsung.android.email.provider" to "Email",
        "org.telegram.messenger" to "Telegram",
        "com.viber.voip" to "Viber",
        "com.facebook.orca" to "Messenger",
        "com.google.android.apps.authenticator2" to "Authenticator",
    )

    /** Labels already looked up, so a code from a bank app isn't held up asking the system again. */
    private val cache = ConcurrentHashMap<String, String>()

    fun label(context: Context, pkg: String): String {
        known[pkg]?.let { return it }
        cache[pkg]?.let { return it }
        return try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().also { cache[pkg] = it }
        } catch (_: PackageManager.NameNotFoundException) {
            pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }
}

/**
 * Recent OTP events for the settings screen, so you can see what each source delivers on
 * this phone (codes are masked). Stored in app-private preferences, last 30 entries.
 */
object OtpLog {
    class Entry(val time: Long, val source: String, val message: String)

    private const val KEY = "events"

    /**
     * Writes happen one at a time on their own thread: reading and rewriting the JSON is slow
     * next to showing a code, and the SMS and notification callbacks run on the main thread.
     */
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "otp-log").apply { isDaemon = true } }

    /** The log only says a code arrived and how long it was, never any of its digits. */
    fun mask(code: String): String = "•".repeat(code.length)

    fun add(context: Context, source: String, message: String) {
        val app = context.applicationContext
        val time = System.currentTimeMillis()
        writer.execute {
            val sp = app.getSharedPreferences("otp_log", Context.MODE_PRIVATE)
            val arr = runCatching { JSONArray(sp.getString(KEY, "[]")) }.getOrDefault(JSONArray())
            val out = JSONArray()
            out.put(JSONObject().put("t", time).put("s", source).put("m", message))
            for (i in 0 until minOf(arr.length(), 29)) out.put(arr.get(i))
            sp.edit { putString(KEY, out.toString()) }
        }
    }

    fun entries(context: Context): List<Entry> {
        val sp = context.getSharedPreferences("otp_log", Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(sp.getString(KEY, "[]")) }.getOrDefault(JSONArray())
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Entry(o.getLong("t"), o.getString("s"), o.getString("m"))
        }
    }

    fun clear(context: Context) {
        val app = context.applicationContext
        // After any write still waiting, so a cleared log stays empty.
        writer.execute { app.getSharedPreferences("otp_log", Context.MODE_PRIVATE).edit { remove(KEY) } }
    }
}
