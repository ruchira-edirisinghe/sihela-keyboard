package lk.singlish.keyboard

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** All user settings, shared by the keyboard service and the settings app. */
class Prefs(context: Context) {
    val sp: SharedPreferences = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    // Typing
    var sinhalaByDefault: Boolean
        get() = sp.getBoolean("sinhala_default", true)
        set(v) = sp.edit { putBoolean("sinhala_default", v) }
    var perAppLanguage: Boolean
        get() = sp.getBoolean("per_app_lang", true)
        set(v) = sp.edit { putBoolean("per_app_lang", v) }
    var showHints: Boolean
        get() = sp.getBoolean("hints", true)
        set(v) = sp.edit { putBoolean("hints", v) }
    var numberRow: Boolean
        get() = sp.getBoolean("number_row", false)
        set(v) = sp.edit { putBoolean("number_row", v) }
    var suggestions: Boolean
        get() = sp.getBoolean("suggestions", true)
        set(v) = sp.edit { putBoolean("suggestions", v) }
    var learnWords: Boolean
        get() = sp.getBoolean("learn_words", true)
        set(v) = sp.edit { putBoolean("learn_words", v) }
    var autoCaps: Boolean
        get() = sp.getBoolean("auto_caps", true)
        set(v) = sp.edit { putBoolean("auto_caps", v) }
    var doubleSpacePeriod: Boolean
        get() = sp.getBoolean("double_space", true)
        set(v) = sp.edit { putBoolean("double_space", v) }

    // Feel
    var vibrate: Boolean
        get() = sp.getBoolean("vibrate", true)
        set(v) = sp.edit { putBoolean("vibrate", v) }
    var sound: Boolean
        get() = sp.getBoolean("sound", false)
        set(v) = sp.edit { putBoolean("sound", v) }
    var keyPreview: Boolean
        get() = sp.getBoolean("preview", true)
        set(v) = sp.edit { putBoolean("preview", v) }
    /** Keyboard height multiplier, 0.8 – 1.3. */
    var heightScale: Float
        get() = sp.getFloat("height", 1f)
        set(v) = sp.edit { putFloat("height", v) }
    /** "system", "light" or "dark". */
    var theme: String
        get() = sp.getString("theme", "system") ?: "system"
        set(v) = sp.edit { putString("theme", v) }

    // Clipboard
    var clipboardHistory: Boolean
        get() = sp.getBoolean("clip_history", true)
        set(v) = sp.edit { putBoolean("clip_history", v) }
    /** How long unpinned clips are kept, in hours. */
    var clipRetentionHours: Int
        get() = sp.getInt("clip_retention_h", 24)
        set(v) = sp.edit { putInt("clip_retention_h", v) }

    // OTP
    var otpFromSms: Boolean
        get() = sp.getBoolean("otp_sms", true)
        set(v) = sp.edit { putBoolean("otp_sms", v) }
    var otpFromNotifications: Boolean
        get() = sp.getBoolean("otp_notif", true)
        set(v) = sp.edit { putBoolean("otp_notif", v) }
    var otpFromClipboard: Boolean
        get() = sp.getBoolean("otp_clip", true)
        set(v) = sp.edit { putBoolean("otp_clip", v) }
    /** Dismiss the OTP notification after the code is inserted (like iOS "clean up after use"). */
    var otpCleanup: Boolean
        get() = sp.getBoolean("otp_cleanup", false)
        set(v) = sp.edit { putBoolean("otp_cleanup", v) }

    fun appLanguage(pkg: String): Boolean? =
        if (sp.contains("lang_$pkg")) sp.getBoolean("lang_$pkg", true) else null

    fun setAppLanguage(pkg: String, sinhala: Boolean) = sp.edit { putBoolean("lang_$pkg", sinhala) }

    fun recentEmoji(): List<String> =
        sp.getString("recent_emoji", "")!!.split('\u0001').filter { it.isNotEmpty() }

    fun addRecentEmoji(e: String) {
        val list = (listOf(e) + recentEmoji().filter { it != e }).take(32)
        sp.edit { putString("recent_emoji", list.joinToString("\u0001")) }
    }

    fun skinTone(base: String): String? = sp.getString("tone_$base", null)
    fun setSkinTone(base: String, variant: String) = sp.edit { putString("tone_$base", variant) }
}
