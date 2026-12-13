package lk.sihela.keyboard

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import lk.sihela.keyboard.ime.KeyboardStyle
import lk.sihela.keyboard.ime.KeyboardView

/** All user settings, shared by the keyboard service and the settings app. */
/** Top bar buttons a user can show or hide, by id. */
val BAR_TOOLS = listOf("emoji", "ai", "voice", "convert", "edit", "clipboard", "settings")
private val BAR_HIDDEN_BY_DEFAULT = setOf("convert", "edit")

class Prefs(context: Context) {
    val sp: SharedPreferences = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** A stored number kept to the range its slider allows (a bad backup can't break the layout). */
    private fun float(key: String, default: Float, min: Float, max: Float): Float {
        val v = sp.getFloat(key, default)
        return if (v.isNaN()) default else v.coerceIn(min, max)
    }

    /** The intro pages were seen (or skipped). */
    var onboardingDone: Boolean
        get() = sp.getBoolean("onboarding_done", false)
        set(v) = sp.edit { putBoolean("onboarding_done", v) }

    /** The user skipped the two OTP setup steps (they are optional). */
    var otpSetupSkipped: Boolean
        get() = sp.getBoolean("otp_setup_skipped", false)
        set(v) = sp.edit { putBoolean("otp_setup_skipped", v) }

    // Updates
    /** Look for a new version on GitHub whenever the app is opened. */
    var autoUpdateCheck: Boolean
        get() = sp.getBoolean("auto_update_check", true)
        set(v) = sp.edit { putBoolean("auto_update_check", v) }
    /** The version whose What's new was last shown ("" before 1.6.0 or on a fresh install). */
    var whatsNewSeen: String
        get() = sp.getString("whats_new_seen", "") ?: ""
        set(v) = sp.edit { putString("whats_new_seen", v) }
    /** A notification when a new version is out (also needs [autoUpdateCheck]). */
    var updateNotifications: Boolean
        get() = sp.getBoolean("update_notifications", true)
        set(v) = sp.edit { putBoolean("update_notifications", v) }
    /** The last version a notification was posted for, so each version is announced once. */
    var notifiedVersion: String
        get() = sp.getString("notified_version", "") ?: ""
        set(v) = sp.edit { putString("notified_version", v) }
    /** Android 13+: the notification permission was asked for once already. */
    var notificationsAsked: Boolean
        get() = sp.getBoolean("notifications_asked", false)
        set(v) = sp.edit { putBoolean("notifications_asked", v) }
    var lastUpdateCheck: Long
        get() = sp.getLong("last_update_check", 0L)
        set(v) = sp.edit { putLong("last_update_check", v) }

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
    /** What the app calls the user ("" = not given). Only shown in the app, never sent anywhere. */
    var userName: String
        get() = (sp.getString("user_name", "") ?: "").trim().take(40)
        set(v) = sp.edit { putString("user_name", v.trim().take(40)) }
    /** Set once the user has been asked their name (in onboarding, or once on Home for older installs). */
    var nameAsked: Boolean
        get() = sp.getBoolean("name_asked", false)
        set(v) = sp.edit { putBoolean("name_asked", v) }
    var numberRow: Boolean
        get() = sp.getBoolean("number_row", false)
        set(v) = sp.edit { putBoolean("number_row", v) }
    /** A smaller keyboard that floats over the app and can be dragged anywhere. */
    var floatingKeyboard: Boolean
        get() = sp.getBoolean("floating_keyboard", false)
        set(v) = sp.edit { putBoolean("floating_keyboard", v) }
    /** Where the floating keyboard sits, as a share (0–1) of the free space across and down. */
    var floatX: Float
        get() = float("float_x", 0.5f, 0f, 1f)
        set(v) = sp.edit { putFloat("float_x", v) }
    var floatY: Float
        get() = float("float_y", 1f, 0f, 1f)
        set(v) = sp.edit { putFloat("float_y", v) }
    /** On tablets and unfolded foldables, the letters split in two halves for typing with both thumbs. */
    var splitLayout: Boolean
        get() = sp.getBoolean("split_layout", true)
        set(v) = sp.edit { putBoolean("split_layout", v) }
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
    /** Suggest the next word after a space. */
    var prediction: Boolean
        get() = sp.getBoolean("prediction", true)
        set(v) = sp.edit { putBoolean("prediction", v) }
    /** Fix misspelled words on space; backspace right after undoes it. */
    var autocorrect: Boolean
        get() = sp.getBoolean("autocorrect", true)
        set(v) = sp.edit { putBoolean("autocorrect", v) }
    /**
     * Sinhala: when the Singlish spelling isn't a word but a common word sounds the same, space
     * types the word (kohomada → කොහොමද, not කොහොමඩ). Separate from English autocorrect, which
     * many people turn off.
     */
    var sinhalaSpelling: Boolean
        get() = sp.getBoolean("sinhala_spelling", true)
        set(v) = sp.edit { putBoolean("sinhala_spelling", v) }
    /** An emoji for the word being typed in the suggestions (love → ❤️, hinawa → 😂). */
    var emojiSuggestions: Boolean
        get() = sp.getBoolean("emoji_suggestions", true)
        set(v) = sp.edit { putBoolean("emoji_suggestions", v) }
    /** Slide left from the delete key to delete whole words. */
    var deleteSwipe: Boolean
        get() = sp.getBoolean("delete_swipe", true)
        set(v) = sp.edit { putBoolean("delete_swipe", v) }
    /** Sinhala keys: "singlish" (phonetic, on the English letters) or "wijesekara" (typewriter). */
    var sinhalaLayout: String
        get() = sp.getString("sinhala_layout", "singlish") ?: "singlish"
        set(v) = sp.edit { putString("sinhala_layout", v) }
    /** A mic button in the toolbar for speaking instead of typing. Off until turned on. */
    var voiceTyping: Boolean
        get() = sp.getBoolean("voice_typing", false)
        set(v) = sp.edit { putBoolean("voice_typing", v) }
    /** Slide across the letters to type a word. */
    var swipeTyping: Boolean
        get() = sp.getBoolean("swipe_typing", true)
        set(v) = sp.edit { putBoolean("swipe_typing", v) }
    var smartPunctuation: Boolean
        get() = sp.getBoolean("smart_punctuation", true)
        set(v) = sp.edit { putBoolean("smart_punctuation", v) }

    // Feel
    var vibrate: Boolean
        get() = sp.getBoolean("vibrate", true)
        set(v) = sp.edit { putBoolean("vibrate", v) }
    /** Key vibration strength: 0 light, 1 medium, 2 strong. */
    var vibrationStrength: Int
        get() = sp.getInt("vibration_strength", 1).coerceIn(0, 2)
        set(v) = sp.edit { putInt("vibration_strength", v) }
    var sound: Boolean
        get() = sp.getBoolean("sound", false)
        set(v) = sp.edit { putBoolean("sound", v) }
    /** Key sound pack (see KeySounds.PACKS). */
    var soundPack: String
        get() = sp.getString("sound_pack", "system") ?: "system"
        set(v) = sp.edit { putString("sound_pack", v) }
    var soundVolume: Float
        get() = float("sound_volume", 0.6f, 0.05f, 1f)
        set(v) = sp.edit { putFloat("sound_volume", v.coerceIn(0.05f, 1f)) }
    /** How long a key is held before its long-press options open, in ms. */
    var longPressMs: Int
        get() = sp.getInt("long_press_ms", 420).coerceIn(200, 800)
        set(v) = sp.edit { putInt("long_press_ms", v.coerceIn(200, 800)) }
    /** How far a finger slides before it counts as a swipe: 1 is normal, higher reacts sooner. */
    var swipeSensitivity: Float
        get() = float("swipe_sensitivity", 1f, 0.5f, 1.5f)
        set(v) = sp.edit { putFloat("swipe_sensitivity", v.coerceIn(0.5f, 1.5f)) }
    var keyPreview: Boolean
        get() = sp.getBoolean("preview", true)
        set(v) = sp.edit { putBoolean("preview", v) }
    /** Keyboard height multiplier, 0.8 – 1.3. */
    var heightScale: Float
        get() = float("height", 1f, 0.8f, 1.3f)
        set(v) = sp.edit { putFloat("height", v) }
    /** "system", "light" or "dark". */
    var theme: String
        get() = sp.getString("theme", "system") ?: "system"
        set(v) = sp.edit { putString("theme", v) }

    // Customisation
    var lightThemeId: String
        get() = sp.getString("theme_light", "frost") ?: "frost"
        set(v) = sp.edit { putString("theme_light", v) }
    var darkThemeId: String
        get() = sp.getString("theme_dark", "midnight") ?: "midnight"
        set(v) = sp.edit { putString("theme_dark", v) }
    /** 0 = the theme's own accent. */
    var accentColor: Int
        get() = sp.getInt("accent", 0)
        set(v) = sp.edit { putInt("accent", v) }
    /** Space between keys, 0.4 – 1.8 × the default. */
    var keyGap: Float
        get() = float("key_gap", 1f, 0.4f, 1.8f)
        set(v) = sp.edit { putFloat("key_gap", v) }
    /** Key label size, 0.8 – 1.3 × the default. */
    var labelScale: Float
        get() = float("label_scale", 1f, 0.8f, 1.3f)
        set(v) = sp.edit { putFloat("label_scale", v) }
    var keyShadows: Boolean
        get() = sp.getBoolean("key_shadows", true)
        set(v) = sp.edit { putBoolean("key_shadows", v) }
    var boldLabels: Boolean
        get() = sp.getBoolean("bold_labels", false)
        set(v) = sp.edit { putBoolean("bold_labels", v) }
    var photoBackground: Boolean
        get() = sp.getBoolean("photo_bg", false)
        set(v) = sp.edit { putBoolean("photo_bg", v) }
    /** Dim layer over the photo, 0 – 0.8. */
    var photoDim: Float
        get() = float("photo_dim", 0.35f, 0f, 0.8f)
        set(v) = sp.edit { putFloat("photo_dim", v) }
    /** Key opacity, 0.2 – 1. Unless the user set it, keys over a photo let some of it through. */
    var keyOpacity: Float
        get() = float("key_opacity", if (photoBackground) 0.7f else 1f, 0.2f, 1f)
        set(v) = sp.edit { putFloat("key_opacity", v) }
    /** How emoji look in the emoji panel: "system", "twemoji", "noto" or "custom" (see EmojiStyle). */
    var emojiStyle: String
        get() = sp.getString("emoji_style", "system") ?: "system"
        set(v) = sp.edit { putString("emoji_style", v) }
    /** The font for Sinhala letters on the keys: "system", "noto", "abhaya" or "custom" (see SinhalaFont). */
    var sinhalaFont: String
        get() = sp.getString("sinhala_font", "system") ?: "system"
        set(v) = sp.edit { putString("sinhala_font", v) }
    /** 0 = off, 1 = left, 2 = right. */
    var oneHanded: Int
        get() = sp.getInt("one_handed", 0).coerceIn(0, 2)
        set(v) = sp.edit { putInt("one_handed", v) }
    /** Extra space under the keys in dp, 0 – 40. */
    var bottomPadding: Float
        get() = float("bottom_padding", 0f, 0f, 40f)
        set(v) = sp.edit { putFloat("bottom_padding", v) }

    /** Key colour, 0 = the theme's own. */
    var keyColor: Int
        get() = sp.getInt("key_color", 0)
        set(v) = sp.edit { putInt("key_color", v) }
    /** Key width inside its slot, 0.8 – 1.1. */
    var keyWidth: Float
        get() = float("key_width", 1f, 0.8f, 1.1f)
        set(v) = sp.edit { putFloat("key_width", v) }
    /** Space between the top bar and the first row of keys in dp, 0 – 30. */
    var topGap: Float
        get() = float("top_gap", KeyboardView.PAD_TOP_DP, 0f, 30f)
        set(v) = sp.edit { putFloat("top_gap", v) }
    /** Key corner radius in dp, 2 – 14. */
    var keyRadius: Float
        get() = float("key_corner", KeyboardStyle.KEY_RADIUS_DP, KeyboardStyle.KEY_RADIUS_MIN_DP, KeyboardStyle.KEY_RADIUS_MAX_DP)
        set(v) = sp.edit { putFloat("key_corner", v) }
    /** Frosted glass keys, 0 (off) – 1. */
    var keyGlass: Float
        get() = float("key_glass", 0f, 0f, 1f)
        set(v) = sp.edit { putFloat("key_glass", v) }
    /** A thin edge around each key. */
    var keyOutline: Boolean
        get() = sp.getBoolean("key_outline", false)
        set(v) = sp.edit { putBoolean("key_outline", v) }
    /** The EN | සිං switch at the right of the top bar, next to the hide arrow. */
    var switchRight: Boolean
        get() = sp.getBoolean("switch_right", false)
        set(v) = sp.edit { putBoolean("switch_right", v) }

    fun resetLook() = sp.edit {
        listOf(
            "theme_light", "theme_dark", "accent", "key_radius", "key_gap", "label_scale", "key_borders",
            "key_shadows", "bold_labels", "photo_bg", "photo_dim", "key_opacity", "one_handed", "bottom_padding", "height",
            "key_color", "key_width", "top_gap", "key_corner", "key_outline", "key_glass", "switch_right", "sinhala_font",
        ).forEach { remove(it) }
    }

    // Writing tools
    /** The on-device AI writing tools (off until the user turns them on). */
    var aiTools: Boolean
        get() = sp.getBoolean("ai_tools", false)
        set(v) = sp.edit { putBoolean("ai_tools", v) }
    /** Writing tools run online on Google's Gemini API with the user's own key (saved in [lk.sihela.keyboard.ai.GeminiKey]). */
    var aiOnline: Boolean
        get() = sp.getBoolean("ai_online", false)
        set(v) = sp.edit { putBoolean("ai_online", v) }
    /** The Gemini model the user picked, or "" to choose automatically. */
    var geminiModel: String
        get() = sp.getString("gemini_model", "") ?: ""
        set(v) = sp.edit { putString("gemini_model", v) }
    /** The models the saved key can use, best first (from the last key check). */
    var geminiModels: List<String>
        get() = (sp.getString("gemini_models", "") ?: "").split(',').filter { it.isNotBlank() }
        set(v) = sp.edit { putString("gemini_models", v.joinToString(",")) }
    /** The model that last answered, tried first next time. */
    var geminiLastModel: String
        get() = sp.getString("gemini_last_model", "") ?: ""
        set(v) = sp.edit { putString("gemini_last_model", v) }

    /** Text shortcuts (@addr → the whole address), as JSON (see [lk.sihela.keyboard.dict.Shortcuts]). */
    var textShortcuts: String
        get() = sp.getString("text_shortcuts", "[]") ?: "[]"
        set(v) = sp.edit { putString("text_shortcuts", v) }

    // Passwords
    /**
     * The password manager's logins (Proton Pass, Bitwarden ...) as chips in the top bar, through
     * Android's inline autofill (11+). The keyboard only places the chips; it never sees the logins.
     */
    var passwordSuggestions: Boolean
        get() = sp.getBoolean("password_suggestions", true)
        set(v) = sp.edit { putBoolean("password_suggestions", v) }

    // Clipboard
    var clipboardHistory: Boolean
        get() = sp.getBoolean("clip_history", true)
        set(v) = sp.edit { putBoolean("clip_history", v) }
    /** How long unpinned clips are kept, in hours. */
    var clipRetentionHours: Int
        get() = sp.getInt("clip_retention_h", 24).coerceIn(1, 168)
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

    /**
     * Top bar buttons: whether button [id] (see [BAR_TOOLS]) shows. The converter and the
     * editing panel are hidden until the user turns them on.
     */
    fun barTool(id: String): Boolean = sp.getBoolean("bar_$id", id !in BAR_HIDDEN_BY_DEFAULT)
    fun setBarTool(id: String, on: Boolean) = sp.edit { putBoolean("bar_$id", on) }
    /** A just-copied text offered as a one-tap paste chip in the top bar. */
    var pasteChip: Boolean
        get() = sp.getBoolean("paste_chip", true)
        set(v) = sp.edit { putBoolean("paste_chip", v) }

    fun clearRecentEmoji() = sp.edit { remove("recent_emoji") }

    fun skinTone(base: String): String? = sp.getString("tone_$base", null)
    fun setSkinTone(base: String, variant: String) = sp.edit { putString("tone_$base", variant) }
}
