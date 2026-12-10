package lk.sihela.keyboard.settings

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.Shared
import lk.sihela.keyboard.dict.UserWords
import lk.sihela.keyboard.settings.ui.ConfirmDialog
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.PillButton
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.Title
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
    /** Not carried over: they belong to this phone (the photo itself isn't in the file). */
    private val SKIP = setOf("last_update_check", "photo_bg")

    class Counts(val settings: Int, val words: Int, val pairs: Int)

    fun fileName(): String = "sihela-backup-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".json"

    private fun stores(ctx: Context): Map<String, UserWords> = mapOf(
        "words_si" to Shared.userSinhala(ctx), "words_en" to Shared.userEnglish(ctx),
        "pairs_si" to Shared.pairsSinhala(ctx), "pairs_en" to Shared.pairsEnglish(ctx),
    )

    fun write(ctx: Context, uri: Uri): Counts {
        val root = JSONObject()
        root.put("app", APP)
        root.put("version", 1)
        root.put("created", System.currentTimeMillis())
        val settings = JSONObject()
        var n = 0
        for ((k, v) in Prefs(ctx).sp.all) {
            if (k in SKIP || v == null) continue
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
        val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("Couldn't open the file")
        out.use { it.write(root.toString().toByteArray(Charsets.UTF_8)) }
        return Counts(n, words, pairs)
    }

    /** Reads a backup; throws with a message for the user if it isn't one. */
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
            if (k in SKIP) continue
            val e = settings.optJSONObject(k) ?: continue
            when {
                e.has("b") -> editor.putBoolean(k, e.getBoolean("b"))
                e.has("i") -> editor.putInt(k, e.getInt("i"))
                e.has("l") -> editor.putLong(k, e.getLong("l"))
                e.has("f") -> editor.putFloat(k, e.getDouble("f").toFloat())
                e.has("s") -> editor.putString(k, e.getString("s"))
                e.has("ss") -> {
                    val a = e.getJSONArray("ss")
                    editor.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet())
                }
                else -> continue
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
                if (c > 0 && w.length <= 80) map[w] = c
            }
            store.mergeFrom(map)
            store.save()
            if (name.startsWith("words")) words += map.size else pairs += map.size
        }
        return Counts(n, words, pairs)
    }
}

@Composable
fun BackupScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<JSONObject?>(null) }
    var last by remember { mutableStateOf<String?>(null) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching { Backup.write(ctx, uri) }
            .onSuccess { c -> last = "Saved ${c.settings} settings and ${c.words} learned words."; Toast.makeText(ctx, "Backup saved", Toast.LENGTH_SHORT).show() }
            .onFailure { Toast.makeText(ctx, it.message ?: "Couldn't save the backup", Toast.LENGTH_LONG).show() }
    }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching { Backup.read(ctx, uri) }
            .onSuccess { pending = it }
            .onFailure { Toast.makeText(ctx, it.message ?: "Couldn't read that file", Toast.LENGTH_LONG).show() }
    }
    pending?.let { root ->
        ConfirmDialog(
            "Restore this backup?",
            "Your settings are replaced by the ones in the file. Its learned words are added to the ones on this phone.",
            "Restore",
            onConfirm = {
                runCatching { Backup.restore(ctx, root) }
                    .onSuccess { c -> last = "Restored ${c.settings} settings and ${c.words} learned words."; Toast.makeText(ctx, "Backup restored", Toast.LENGTH_SHORT).show() }
                    .onFailure { Toast.makeText(ctx, it.message ?: "Couldn't restore", Toast.LENGTH_LONG).show() }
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
            Soft("Choose where to save it: Downloads, Google Drive or anywhere else. The file holds your settings, learned words and word pairs. It doesn't hold your clipboard, codes or keyboard photo.", size = 13)
            Spacer(Modifier.height(12.dp))
            PillButton("Save backup file", Modifier.fillMaxWidth()) { saver.launch(Backup.fileName()) }
        }
        Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
            Title("Restore", size = 16)
            Soft("Pick a backup file saved from this app. Settings are replaced; learned words are added to the ones already here.", size = 13)
            Spacer(Modifier.height(12.dp))
            PillButton("Restore from file", Modifier.fillMaxWidth()) { opener.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) }
        }
        last?.let { SectionLabel("Done"); Soft(it, size = 13) }
    }
}
