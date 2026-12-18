package lk.sihela.keyboard.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.ai.AiAvailability
import lk.sihela.keyboard.ai.AiProblem
import lk.sihela.keyboard.ai.Gemini
import lk.sihela.keyboard.ai.GeminiKey
import lk.sihela.keyboard.ai.MlKitWritingEngine
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.settings.ui.FoldCard
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.LineIcon
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.NavRow
import lk.sihela.keyboard.settings.ui.Rule
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.Segmented
import lk.sihela.keyboard.settings.ui.SmallPill
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.TextInputDialog
import lk.sihela.keyboard.settings.ui.TextLink
import lk.sihela.keyboard.settings.ui.Title
import lk.sihela.keyboard.settings.ui.ToggleRow

/**
 * The writing tools: the switch, where the AI runs (on this phone, or online on Gemini with the
 * user's own key), whether it can run, and what is shared with Google. The on-device check only
 * runs while the switch is on, so ML Kit never starts for someone who leaves the tools off.
 */
@Composable
fun WritingToolsScreen(prefs: Prefs, onBack: () -> Unit, preview: AiAvailability? = null) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(prefs.aiTools) }
    // Online only counts with a key saved here (the keyboard ignores the setting without one).
    var online by remember { mutableStateOf(prefs.aiOnline && (preview != null || GeminiKey.has(ctx))) }
    var status by remember { mutableStateOf(preview ?: AiAvailability.CHECKING) }
    var keyHint by remember { mutableStateOf(if (preview == null) GeminiKey.hint(ctx) else null) }
    var models by remember { mutableStateOf(prefs.geminiModels) }
    var model by remember { mutableStateOf(prefs.geminiModel) }
    var editingKey by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    /** The last key check, as (worked, message). */
    var check by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    if (preview == null) {
        val engine = remember { lazy { MlKitWritingEngine(ctx) } }
        DisposableEffect(Unit) { onDispose { if (engine.isInitialized()) engine.value.close() } }
        LaunchedEffect(on, online) {
            if (on && !online) {
                status = AiAvailability.CHECKING
                engine.value.availability { status = it }
            }
        }
    }

    fun openUrl(url: String) = runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Checks [key] with Google, saves it if it works (or can't be checked offline), then [after]. */
    fun saveKey(key: String, after: () -> Unit = {}) {
        checking = true
        check = null
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { Gemini.listModels(key) } }
            checking = false
            r.fold(
                onSuccess = { list ->
                    GeminiKey.set(ctx, key)
                    prefs.geminiModels = list
                    if (model.isNotEmpty() && model !in list) { model = ""; prefs.geminiModel = "" }
                    models = list
                    keyHint = GeminiKey.hint(ctx)
                    check = true to "The key works. ${list.size} Gemini text models can be used with it."
                    after()
                },
                onFailure = { e ->
                    if (e.message == Gemini.OFFLINE) {
                        GeminiKey.set(ctx, key)
                        keyHint = GeminiKey.hint(ctx)
                        check = true to "Saved. It couldn't be checked without the internet; it's checked when you use a tool."
                        after()
                    } else {
                        check = false to when (e.message) {
                            // The keyboard's wording sends people here; on this screen, say what to do.
                            Gemini.KEY_INVALID -> "Google says this key isn't valid. Copy it again from Google AI Studio (Get a free key) and paste it here."
                            else -> (e as? AiProblem)?.message ?: "The key couldn't be checked. Try again."
                        }
                    }
                },
            )
        }
    }

    if (editingKey) {
        TextInputDialog(
            "Gemini API key", "API key", confirm = "Check and save", icon = Icon.KEY, password = true,
            note = "Paste your key from Google AI Studio, as it is. It's stored encrypted on this phone, " +
                "never in backups, and only sent to Google.",
            check = { a, _ -> if (GeminiKey.looksValid(a)) null else "" },
            onConfirm = { a, _ -> saveKey(a) { if (on) { online = true; prefs.aiOnline = true } } },
            onDismiss = { editingKey = false },
        )
    }

    ScreenFrame(
        "Writing ", "tools",
        subtitle = "Rewrite, proofread and summarise with AI: on this phone, or online with Google's Gemini.",
        onBack = onBack,
    ) {
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            ToggleRow(
                "Writing tools",
                "Adds a ✨ button above the keys. Tap it for Rewrite, Proofread and Summarise.",
                on,
            ) { on = it; prefs.aiTools = it }
            if (on) {
                Rule()
                Title("Where the AI runs", size = 15)
                Spacer(Modifier.height(8.dp))
                Segmented(listOf(false to "On this phone", true to "Online (Gemini)"), online) { want ->
                    if (want && keyHint == null) {
                        editingKey = true
                    } else {
                        online = want
                        prefs.aiOnline = want
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (online) {
                    Dot(true, "Online with your Gemini key (ends in ${keyHint ?: "…"}). English, Sinhala and Singlish.")
                } else {
                    StatusLine(status)
                }
            }
        }

        SectionLabel("Online mode (optional)")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            Soft(
                "Uses Google's Gemini with your own free API key, so it works on any phone, understands Sinhala and " +
                    "Singlish, and takes longer texts. The free key has a limit per minute and per day; Rewrite uses " +
                    "one request for all six tones.",
                size = 13,
            )
            Spacer(Modifier.height(6.dp))
            NavRow(
                Icon.KEY, "Gemini API key",
                if (keyHint != null) "Saved · ends in $keyHint" else "Not set · tap to add",
            ) { editingKey = true }
            if (checking) {
                Soft("Checking the key with Google…", size = 13)
            }
            check?.let { (ok, msg) ->
                Text(msg, color = if (ok) LocalSihela.current.success else LocalSihela.current.warning, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(6.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (keyHint != null) {
                    SmallPill("Check key") { GeminiKey.get(ctx)?.let { saveKey(it) } ?: run { editingKey = true } }
                    SmallPill("Remove key") {
                        GeminiKey.clear(ctx)
                        keyHint = null
                        online = false
                        prefs.aiOnline = false
                        prefs.geminiModels = emptyList()
                        models = emptyList()
                        check = true to "Key removed. The writing tools use the on-device AI."
                    }
                }
                // Always there: a rejected key is fixed by copying it again from AI Studio.
                TextLink("Get a free key") { openUrl(Gemini.KEY_PAGE) }
            }
            if (keyHint != null && models.isNotEmpty()) {
                Rule()
                Title("Model", size = 15)
                Spacer(Modifier.height(4.dp))
                ModelRow("Automatic (recommended)", "Uses the fastest model your key has, and another if one runs out of free requests", model.isEmpty()) {
                    model = ""; prefs.geminiModel = ""
                }
                models.take(6).forEach { id ->
                    ModelRow(id, if ("lite" in id) "Fast, more free requests a day" else "Fuller writing, can take a minute", model == id) {
                        model = id; prefs.geminiModel = id
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Soft(
                "How to get a key: open aistudio.google.com/apikey, sign in with a Google account, tap Create API key, " +
                    "and copy it here. It costs nothing on the free tier.",
                size = 12,
            )
        }

        FoldCard("What they do", "Rewrite, Proofread and Summarise, and how much text each takes") {
            Item("Rewrite", "Every tone at once: rephrased, friendly, professional, shorter, longer and with emoji. Pick the one you want.")
            Item("Proofread", "Fixes spelling and grammar.")
            Item("Summarise", "Turns a long text into its key points.")
            Rule()
            Soft(
                "They work on the text you selected, or on everything in the text box. On this phone: English only, " +
                    "Rewrite and Proofread take up to about 150 words, and Summarise needs at least 400 characters. " +
                    "Online: English, Sinhala and Singlish, up to ${Gemini.MAX_CHARS} characters.",
                size = 13,
            )
        }

        FoldCard("Privacy", "What stays on this phone, and what goes to Google online") {
            Soft(
                "On this phone: your text is processed by Google's Gemini Nano through Android's AICore and isn't sent " +
                    "anywhere. While the tools are on, Google's ML Kit sends basic diagnostics (phone model, app version, " +
                    "timings, text length, an install ID), never the text.",
                size = 13,
            )
            Spacer(Modifier.height(8.dp))
            Soft(
                "Online: the text you run a tool on is sent to Google's Gemini API with your key, and nothing else. " +
                    "On the free tier Google may use what you send to improve its products, and people may review it, " +
                    "so don't use online mode for private messages. Nothing is sent until you tap a tool.",
                size = 13,
            )
            Spacer(Modifier.height(8.dp))
            Soft(
                "The tools are never offered in password fields or on the lock screen, and private (incognito) fields " +
                    "always use the on-device AI.",
                size = 13,
            )
        }
    }
}

@Composable
private fun ModelRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalSihela.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(if (selected) c.cta else c.glassStrong),
            contentAlignment = Alignment.Center,
        ) { if (selected) LineIcon(Icon.CHECK, Modifier.size(14.dp), c.onCta) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 15.sp)
            Soft(subtitle, size = 12)
        }
    }
}

@Composable
private fun Dot(ok: Boolean, text: String) {
    val c = LocalSihela.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(if (ok) c.success else c.warning))
        Spacer(Modifier.width(10.dp))
        Text(text, color = if (ok) c.text else c.warning, fontSize = 14.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun StatusLine(status: AiAvailability) {
    val c = LocalSihela.current
    val (dot, text) = when (status) {
        AiAvailability.CHECKING -> c.textSoft to "Checking this phone…"
        AiAvailability.READY -> c.success to "Ready on this phone."
        AiAvailability.NEEDS_DOWNLOAD -> c.success to "Supported. The AI model downloads the first time you use a tool; Wi-Fi is best."
        AiAvailability.DOWNLOADING -> c.success to "Supported. The AI model is downloading."
        AiAvailability.UNAVAILABLE -> c.warning to MlKitWritingEngine.UNAVAILABLE + " Online mode below works on any phone."
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(10.dp))
        Text(text, color = if (status == AiAvailability.UNAVAILABLE) c.warning else c.text, fontSize = 14.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun Item(title: String, text: String) {
    Title(title, size = 15)
    Soft(text, size = 13)
    Spacer(Modifier.height(8.dp))
}
