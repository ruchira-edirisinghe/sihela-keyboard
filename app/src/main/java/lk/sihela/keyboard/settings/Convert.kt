package lk.sihela.keyboard.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lk.sihela.keyboard.dict.Bundled
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.GlassField
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.PillButton
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.Segmented
import lk.sihela.keyboard.settings.ui.SmallPill
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.translit.Converter

/**
 * Converts pasted or shared text between Singlish and Sinhala. [onReplace] is set when another
 * app's selection can be replaced with the result (the "Convert" item in its text menu).
 */
@Composable
fun ConvertScreen(initial: String = "", onBack: () -> Unit, onReplace: ((String) -> Unit)? = null) {
    val ctx = LocalContext.current
    val c = LocalSihela.current
    var text by remember { mutableStateOf(initial) }
    // Text with Sinhala letters in it is most likely to go the other way.
    var toSinhala by remember { mutableStateOf(initial.none { it in '඀'..'෿' }) }
    var converter by remember { mutableStateOf<Converter?>(null) }
    LaunchedEffect(Unit) {
        converter = withContext(Dispatchers.Default) { Converter(Bundled.sinhala(ctx), Bundled.english(ctx)) }
    }
    val result = when {
        text.isBlank() -> ""
        toSinhala -> converter?.toSinhala(text) ?: "Loading the dictionary…"
        else -> Converter.toSinglish(text)
    }

    ScreenFrame(
        "Singlish ⇄ ", "සිංහල",
        subtitle = "Paste a message, or share text to සිhela from any app. You can also select text anywhere and pick Convert in the menu.",
        onBack = onBack,
    ) {
        Segmented(listOf(true to "To සිංහල", false to "To Singlish"), toSinhala) { toSinhala = it }
        GlassField(text, { text = it }, if (toSinhala) "Singlish, e.g. mn dn ennam" else "සිංහල", singleLine = false, minLines = 3)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallPill("Paste") {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()?.let { text = it }
            }
            if (text.isNotEmpty()) SmallPill("Clear") { text = "" }
        }
        if (result.isNotEmpty()) {
            SectionLabel("Result")
            Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
                SelectionContainer { Text(result, color = c.text, fontSize = 18.sp, lineHeight = 26.sp) }
            }
            val ready = converter != null || !toSinhala
            if (onReplace != null) PillButton("Replace the selected text", Modifier.fillMaxWidth(), enabled = ready) { onReplace(result) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SmallPill("Copy", filled = onReplace == null) {
                    if (!ready) return@SmallPill
                    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("Converted", result))
                    if (Build.VERSION.SDK_INT < 33) Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
                }
                SmallPill("Share") {
                    if (!ready) return@SmallPill
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, result)
                    ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
        Soft(
            "To Sinhala uses the keyboard's dictionary and chat shorthand: mn → මං, kohomada → කොහොමද. Common English words stay in English.",
            Modifier.padding(horizontal = 6.dp), size = 12,
        )
    }
}
