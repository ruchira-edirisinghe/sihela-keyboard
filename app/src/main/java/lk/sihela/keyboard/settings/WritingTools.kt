package lk.sihela.keyboard.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.ai.AiAvailability
import lk.sihela.keyboard.ai.MlKitWritingEngine
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.Rule
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.Title
import lk.sihela.keyboard.settings.ui.ToggleRow

/**
 * The on-device AI writing tools: the switch, whether this phone can run them, and what they
 * share with Google. Availability is only checked while the switch is on, so ML Kit never starts
 * for someone who leaves the tools off.
 */
@Composable
fun WritingToolsScreen(prefs: Prefs, onBack: () -> Unit, preview: AiAvailability? = null) {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(prefs.aiTools) }
    var status by remember { mutableStateOf(preview ?: AiAvailability.CHECKING) }
    if (preview == null) {
        val engine = remember { lazy { MlKitWritingEngine(ctx) } }
        DisposableEffect(Unit) { onDispose { if (engine.isInitialized()) engine.value.close() } }
        LaunchedEffect(on) {
            if (on) {
                status = AiAvailability.CHECKING
                engine.value.availability { status = it }
            }
        }
    }
    ScreenFrame(
        "Writing ", "tools",
        subtitle = "Rewrite, proofread and summarise English text with the AI built into your phone.",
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
                StatusLine(status)
            }
        }

        SectionLabel("What they do")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            Item("Rewrite", "Rephrase, or make it friendly, professional, shorter, longer or add emoji.")
            Item("Proofread", "Fixes spelling and grammar.")
            Item("Summarise", "Turns a long text into its key points.")
            Rule()
            Soft(
                "They work on the text you selected, or on everything in the text box. " +
                    "Rewrite and Proofread take up to about 150 words; Summarise needs at least 400 characters (about five sentences). " +
                    "English only: the phone's AI doesn't support Sinhala or Singlish yet.",
                size = 13,
            )
        }

        SectionLabel("Privacy")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            Soft(
                "Your text is processed on this phone by Google's Gemini Nano, through Android's AICore. " +
                    "It isn't sent anywhere.",
                size = 13,
            )
            Spacer(Modifier.height(8.dp))
            Soft(
                "While the tools are on and you use them, Google's ML Kit sends Google basic diagnostics: " +
                    "phone model, app version, timings, text length and an install ID. Never the text itself. " +
                    "With the switch off, nothing is sent.",
                size = 13,
            )
            Spacer(Modifier.height(8.dp))
            Soft("They are never offered in password fields or on the lock screen.", size = 13)
        }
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
        AiAvailability.UNAVAILABLE -> c.warning to MlKitWritingEngine.UNAVAILABLE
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
