package lk.sihela.keyboard.settings

import lk.sihela.keyboard.ime.Icon
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.Shared
import lk.sihela.keyboard.dict.UserWords
import lk.sihela.keyboard.otp.OtpNotificationListener
import lk.sihela.keyboard.settings.ui.ConfirmDialog
import lk.sihela.keyboard.settings.ui.TextInputDialog
import lk.sihela.keyboard.settings.ui.ToggleRow
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.PillButton
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.Title
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Settings and learned words in one JSON file, for moving to a new phone. Nothing is sent
 * anywhere: the file goes where the user saves it.
 */
object Backup {
    private const val APP = "sihela-keyboard"
    private const val MAX_BYTES = 5 * 1024 * 1024
    /**
     * Not carried over: they belong to this phone (the photo itself isn't in the file, and the
     * online writing tools need the Gemini key, which never leaves this phone).
     */
    private val SKIP = setOf("last_update_check", "photo_bg", "ai_online", "gemini_model", "gemini_models", "gemini_last_model")

    /**
     * The settings a backup may set, with their type: b(oolean), i(nt), f(loat) or s(tring).
     * Anything else in a file (unknown keys, wrong types) is skipped, so a damaged or crafted
     * backup can't plant values the keyboard would crash on.
     */
    private val KINDS: Map<String, String> = buildMap {
        listOf(
            "onboarding_done", "otp_setup_skipped", "auto_update_check", "update_notifications", "sinhala_default", "per_app_lang", "hints",
            "number_row", "split_layout", "suggestions", "learn_words", "auto_caps", "double_space", "prediction", "autocorrect", "sinhala_spelling", "emoji_suggestions", "password_suggestions",
            "paste_chip", "delete_swipe", "voice_typing", "swipe_typing", "smart_punctuation", "vibrate", "sound", "preview",
            "key_shadows", "key_outline", "switch_right", "bold_labels", "ai_tools", "clip_history", "otp_sms", "otp_notif", "otp_clip", "otp_cleanup",
        ).forEach { put(it, "b") }
        listOf("vibration_strength", "long_press_ms", "accent", "one_handed", "key_color", "clip_retention_h").forEach { put(it, "i") }
        listOf(
            "sound_volume", "swipe_sensitivity", "height", "key_gap", "label_scale", "photo_dim", "key_opacity",
            "bottom_padding", "key_width", "top_gap", "key_corner", "key_glass",
        ).forEach { put(it, "f") }
        listOf("sinhala_layout", "sound_pack", "theme", "theme_light", "theme_dark", "emoji_style", "sinhala_font", "user_name", "recent_emoji", "text_shortcuts").forEach { put(it, "s") }
    }

    /** The type a backup may give [key], or null if it isn't one to restore. */
    internal fun kindOf(key: String): String? = when {
        key in SKIP -> null
        key.startsWith("lang_") && key.length in 6..160 -> "b"
        key.startsWith("tone_") && key.length in 6..40 -> "s"
        key.startsWith("bar_") && key.removePrefix("bar_") in lk.sihela.keyboard.BAR_TOOLS -> "b"
        else -> KINDS[key]
    }

    class Counts(val settings: Int, val words: Int, val pairs: Int)

    fun fileName(): String = "sihela-backup-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".json"

    private fun stores(ctx: Context): Map<String, UserWords> = mapOf(
        "words_si" to Shared.userSinhala(ctx), "words_en" to Shared.userEnglish(ctx),
        "pairs_si" to Shared.pairsSinhala(ctx), "pairs_en" to Shared.pairsEnglish(ctx),
    )

    /** Saves the backup to [uri], locked with [passphrase] if there is one. */
    fun write(ctx: Context, uri: Uri, passphrase: String? = null): Counts {
        val (root, counts) = toJson(ctx)
        val file = if (passphrase.isNullOrEmpty()) root else BackupCrypto.lock(APP, root, passphrase)
        val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("Couldn't open the file")
        out.use { it.write(file.toString().toByteArray(Charsets.UTF_8)) }
        return counts
    }

    /** The backup: settings a backup may carry, and the learned words. */
    internal fun toJson(ctx: Context): Pair<JSONObject, Counts> {
        val root = JSONObject()
        root.put("app", APP)
        root.put("version", 1)
        root.put("created", System.currentTimeMillis())
        val settings = JSONObject()
        var n = 0
        for ((k, v) in Prefs(ctx).sp.all) {
            if (v == null || kindOf(k) == null) continue
            val entry = JSONObject()
            when (v) {
                is Boolean -> entry.put("b", v)
                is Int -> entry.put("i", v)
                is Long -> entry.put("l", v)
                is Float -> entry.put("f", v.toDouble())
                is String -> entry.put("s", v)
                is Set<*> -> entry.put("ss", org.json.JSONArray(v.filterIsInstance<String>()))
                else -> continue
            }
            settings.put(k, entry)
            n++
        }
        root.put("settings", settings)
        var words = 0
        var pairs = 0
        for ((name, store) in stores(ctx)) {
            val o = JSONObject()
            store.snapshot().forEach { (w, c) -> o.put(w, c) }
            root.put(name, o)
            if (name.startsWith("words")) words += o.length() else pairs += o.length()
        }
        return root to Counts(n, words, pairs)
    }

    /**
     * Reads a backup; throws with a message for the user if it isn't one. A locked backup comes
     * back still locked ([BackupCrypto.isLocked]): open it with [BackupCrypto.unlock].
     */
    fun read(ctx: Context, uri: Uri): JSONObject {
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { input ->
            val buf = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            while (true) {
                val r = input.read(chunk)
                if (r < 0) break
                buf.write(chunk, 0, r)
                if (buf.size() > MAX_BYTES) error("That file is too big to be a keyboard backup.")
            }
            buf.toByteArray()
        } ?: error("Couldn't open the file.")
        val root = runCatching { JSONObject(String(bytes, Charsets.UTF_8)) }.getOrElse { error("That isn't a සිhela backup file.") }
        if (root.optString("app") != APP) error("That isn't a සිhela backup file.")
        return root
    }

    /** Puts a backup's settings in place and adds its learned words to the ones on this phone. */
    fun restore(ctx: Context, root: JSONObject): Counts {
        val settings = root.optJSONObject("settings") ?: JSONObject()
        val editor = Prefs(ctx).sp.edit()
        var n = 0
        for (k in settings.keys()) {
            val kind = kindOf(k) ?: continue
            val e = settings.optJSONObject(k) ?: continue
            if (!e.has(kind)) continue
            val v = e.get(kind)
            when (kind) {
                "b" -> editor.putBoolean(k, v as? Boolean ?: continue)
                "i" -> editor.putInt(k, (v as? Int) ?: continue)
                "f" -> {
                    val f = (v as? Number)?.toFloat() ?: continue
                    if (f.isNaN() || f.isInfinite()) continue
                    editor.putFloat(k, f)
                }
                "s" -> editor.putString(k, (v as? String)?.takeIf { it.length <= (if (k == "text_shortcuts") 250_000 else 4000) } ?: continue)
            }
            n++
        }
        editor.apply()
        var words = 0
        var pairs = 0
        for ((name, store) in stores(ctx)) {
            val o = root.optJSONObject(name) ?: continue
            val map = HashMap<String, Int>()
            for (w in o.keys()) {
                val c = o.optInt(w, 0)
                if (c > 0 && w.length <= 80 && UserWords.storable(w)) map[w] = c
            }
            store.mergeFrom(map)
            store.save()
            if (name.startsWith("words")) words += map.size else pairs += map.size
        }
        // The restored file may have turned codes from notifications on or off.
        OtpNotificationListener.sync(ctx)
        return Counts(n, words, pairs)
    }
}

@Composable
fun BackupScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<JSONObject?>(null) }
    var last by remember { mutableStateOf<String?>(null) }
    var lock by remember { mutableStateOf(true) }
    var askNew by remember { mutableStateOf(false) }
    // The passphrase for the file being saved, held only until the file picker returns.
    var newPass by remember { mutableStateOf<String?>(null) }
    var locked by remember { mutableStateOf<JSONObject?>(null) }
    var working by remember { mutableStateOf(false) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val pass = newPass
        newPass = null
        if (uri == null) return@rememberLauncherForActivityResult
        working = true
        scope.launch {
            // Making the key from the passphrase takes a moment on purpose: off the main thread.
            val r = withContext(Dispatchers.Default) { runCatching { Backup.write(ctx, uri, pass) } }
            working = false
            r.onSuccess { c ->
                last = "Saved ${c.settings} settings and ${c.words} learned words" + if (pass != null) ", locked with your passphrase." else "."
                Toast.makeText(ctx, "Backup saved", Toast.LENGTH_SHORT).show()
            }.onFailure { Toast.makeText(ctx, it.message ?: "Couldn't save the backup", Toast.LENGTH_LONG).show() }
        }
    }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        working = true
        scope.launch {
            // A file on Google Drive or another cloud may have to be downloaded: never on the main thread.
            val r = withContext(Dispatchers.IO) { runCatching { Backup.read(ctx, uri) } }
            working = false
            r.onSuccess { if (BackupCrypto.isLocked(it)) locked = it else pending = it }
                .onFailure { Toast.makeText(ctx, it.message ?: "Couldn't read that file", Toast.LENGTH_LONG).show() }
        }
    }
    if (askNew) {
        TextInputDialog(
            "Lock the backup", "Passphrase", confirm = "Continue", icon = Icon.KEY,
            note = "You'll need this passphrase to restore the backup. It can't be recovered if you forget it.",
            label2 = "Type it again", password = true,
            check = { a, b ->
                when {
                    a.isEmpty() -> ""
                    a.length < 6 -> "At least 6 characters"
                    b.isEmpty() -> ""
                    a != b -> "The two don't match"
                    else -> null
                }
            },
            onConfirm = { a, _ -> newPass = a; saver.launch(Backup.fileName()) },
            onDismiss = { askNew = false },
        )
    }
    locked?.let { file ->
        TextInputDialog(
            "Locked backup", "Passphrase", confirm = "Open", icon = Icon.KEY,
            note = "This backup is locked. Type the passphrase it was saved with.",
            password = true,
            onConfirm = { a, _ ->
                working = true
                scope.launch {
                    val r = withContext(Dispatchers.Default) { runCatching { BackupCrypto.unlock(file, a) } }
                    working = false
                    r.onSuccess { pending = it }.onFailure {
                        Toast.makeText(ctx, it.message ?: "Couldn't open the backup", Toast.LENGTH_LONG).show()
                        // A mistyped passphrase: ask again rather than making them pick the file again.
                        if (it is BackupCrypto.WrongPassphrase) locked = file
                    }
                }
            },
            onDismiss = { locked = null },
        )
    }
    pending?.let { root ->
        ConfirmDialog(
            "Restore this backup?",
            "Your settings are replaced by the ones in the file. Its learned words are added to the ones on this phone.",
            "Restore",
            icon = Icon.SAVE,
            onConfirm = {
                working = true
                scope.launch {
                    // Writes the word files: off the main thread.
                    val r = withContext(Dispatchers.IO) { runCatching { Backup.restore(ctx, root) } }
                    working = false
                    r.onSuccess { c -> last = "Restored ${c.settings} settings and ${c.words} learned words."; Toast.makeText(ctx, "Backup restored", Toast.LENGTH_SHORT).show() }
                        .onFailure { Toast.makeText(ctx, it.message ?: "Couldn't restore", Toast.LENGTH_LONG).show() }
                }
            },
            onDismiss = { pending = null },
        )
    }
    ScreenFrame(
        "Backup and ", "restore",
        subtitle = "Move your settings and the words the keyboard learned to a new phone, in one file.",
        onBack = onBack,
    ) {
        Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
            Title("Save a backup", size = 16)
            Soft("Choose where to save it: Downloads, Google Drive or anywhere else. The file holds your settings, learned words, word pairs and text shortcuts. It doesn't hold your clipboard, codes or keyboard photo.", size = 13)
            Spacer(Modifier.height(4.dp))
            ToggleRow(
                "Lock with a passphrase",
                "Without it, anyone with the file can read the words you've typed",
                initial = lock,
            ) { lock = it }
            Spacer(Modifier.height(8.dp))
            PillButton(if (working) "Working…" else "Save backup file", Modifier.fillMaxWidth(), enabled = !working) {
                if (lock) askNew = true else saver.launch(Backup.fileName())
            }
        }
        Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
            Title("Restore", size = 16)
            Soft("Pick a backup file saved from this app. Settings are replaced; learned words are added to the ones already here.", size = 13)
            Spacer(Modifier.height(12.dp))
            PillButton(if (working) "Working…" else "Restore from file", Modifier.fillMaxWidth(), enabled = !working) { opener.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) }
        }
        last?.let { SectionLabel("Done"); Soft(it, size = 13) }
    }
}
