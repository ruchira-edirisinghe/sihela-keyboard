package lk.sihela.keyboard.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import lk.sihela.keyboard.BAR_TOOLS
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.ime.KeyboardStyle
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.KeyboardPreview
import lk.sihela.keyboard.settings.ui.Rule
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.Segmented
import lk.sihela.keyboard.settings.ui.shrunk
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.ToggleRow

private class BarTool(val id: String, val icon: Icon, val title: String, val subtitle: String)

/** What each top bar button is; the order is the order on the bar. */
private val TOOLS = listOf(
    BarTool("emoji", Icon.EMOJI, "Emoji", "The emoji panel. Also on a long press of the comma key"),
    BarTool("ai", Icon.SPARKLE, "Writing tools", "Rewrite, proofread and summarise"),
    BarTool("voice", Icon.MIC, "Voice typing", "Speak Sinhala or English"),
    BarTool("convert", Icon.GLOBE, "Singlish ⇄ සිංහල converter", "Turn a whole message into Sinhala or back"),
    BarTool("edit", Icon.EDIT, "Text editing", "Arrows, select, select all, copy, cut, paste and undo"),
    BarTool("clipboard", Icon.CLIPBOARD, "Clipboard", "Copied text history and pins"),
    BarTool("settings", Icon.SETTINGS, "Settings", "Opens this app"),
).also { list -> check(list.map { it.id } == BAR_TOOLS) }

/** Choose what the keyboard's top bar shows: its buttons, chips and where the language switch sits. */
@Composable
fun TopBarScreen(prefs: Prefs, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val shown = remember { mutableStateMapOf<String, Boolean>().apply { BAR_TOOLS.forEach { put(it, prefs.barTool(it)) } } }
    var switchRight by remember { mutableStateOf(prefs.switchRight) }
    // load() reads the saved switch side, so reload when it changes.
    val style = remember(switchRight) { KeyboardStyle.load(ctx, prefs) }
    // As the keyboard would show them (writing tools and voice also need their feature on).
    val previewTools = TOOLS.filter { t ->
        shown[t.id] == true && when (t.id) {
            "ai" -> prefs.aiTools
            "voice" -> prefs.voiceTyping
            else -> true
        }
    }.map { it.icon }

    ScreenFrame(
        "Your ", "top bar",
        subtitle = "Choose the buttons above the keys. Fewer buttons leave more room for suggestions.",
        onBack = onBack,
        sticky = {
            KeyboardPreview(style, prefs.heightScale, Modifier.shrunk(0.78f), showOtp = false, showHints = prefs.showHints, tools = previewTools)
        },
    ) {
        SectionLabel("Buttons")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            TOOLS.forEachIndexed { i, t ->
                if (i > 0) Rule()
                val needs = when (t.id) {
                    "ai" -> if (prefs.aiTools) null else "Turn on Writing tools first"
                    "voice" -> if (prefs.voiceTyping) null else "Turn on Voice typing under Typing first"
                    else -> null
                }
                ToggleRow(t.title, needs?.let { "${t.subtitle}. $it" } ?: t.subtitle, initial = shown[t.id] == true) {
                    shown[t.id] = it
                    prefs.setBarTool(t.id, it)
                }
            }
        }

        SectionLabel("Chips and suggestions")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            ToggleRow("Paste chip", "Something you just copied, ready to paste with one tap", initial = prefs.pasteChip) { prefs.pasteChip = it }
            Rule()
            ToggleRow("Emoji suggestions", "An emoji for the word you're typing (love → ❤️)", initial = prefs.emojiSuggestions) { prefs.emojiSuggestions = it }
            Rule()
            ToggleRow(
                "Password manager suggestions",
                "Your password manager's logins (e.g. Proton Pass), on Android 11 and newer",
                initial = prefs.passwordSuggestions,
            ) { prefs.passwordSuggestions = it }
            Spacer(Modifier.height(4.dp))
            Soft("OTP code chips are set under OTP codes; word suggestions under Typing.", size = 12)
        }

        SectionLabel("Language switch")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            Soft("Where the EN | සිං switch sits. On the right it is next to the hide arrow, and emoji moves to the left.", size = 13)
            Spacer(Modifier.height(10.dp))
            Segmented(listOf(false to "Left", true to "Right"), switchRight) { switchRight = it; prefs.switchRight = it }
        }
    }
}
