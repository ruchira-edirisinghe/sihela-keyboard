package lk.sihela.keyboard.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.ime.EmojiStyle
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.SmallPill
import lk.sihela.keyboard.settings.ui.Soft

private val SAMPLE = listOf("😀", "😍", "🥳", "👍", "🔥")

/** Choose how emoji look in the emoji panel. */
@Composable
fun EmojiStyleSection(prefs: Prefs) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(prefs.emojiStyle) }
    var customRev by remember { mutableIntStateOf(0) }
    val hasCustom = remember(customRev) { EmojiStyle.hasCustom(ctx) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)?.let { EmojiStyle.saveCustom(ctx, it) } ?: "Couldn't read that file." }
                    .getOrDefault("Couldn't read that file.")
            }
            customRev++
            if (error == null) {
                selected = EmojiStyle.CUSTOM
                prefs.emojiStyle = EmojiStyle.CUSTOM
                Toast.makeText(ctx, "Emoji font added", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(ctx, error, Toast.LENGTH_LONG).show()
            }
        }
    }
    val pickFont = { picker.launch(arrayOf("*/*")) }

    Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
        Soft(
            "Changes how emoji look in the keyboard's emoji panel. The people you message still see their own phone's emoji.",
            size = 13,
        )
        Spacer(Modifier.height(12.dp))
        EmojiStyle.OPTIONS.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { option ->
                    val id = option.id
                    val isCustom = id == EmojiStyle.CUSTOM
                    val available = !isCustom || hasCustom
                    val works = remember(id, customRev) { !available || EmojiStyle.works(ctx, id) }
                    val tf = remember(id, customRev) { if (available && works) EmojiStyle.typeface(ctx, id) else null }
                    EmojiTile(
                        name = option.name,
                        note = when {
                            !works -> "Can't be shown on this phone"
                            isCustom && !hasCustom -> "Choose a font file"
                            else -> option.description
                        },
                        sample = if (isCustom && !hasCustom) listOf("＋") else SAMPLE,
                        family = tf?.let { FontFamily(androidx.compose.ui.text.font.Typeface(it)) },
                        selected = selected == id && works && available,
                        enabled = works,
                        modifier = Modifier.weight(1f),
                    ) {
                        when {
                            isCustom && !hasCustom -> pickFont()
                            works -> { selected = id; prefs.emojiStyle = id }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        if (hasCustom) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallPill("Change font file") { pickFont() }
                SmallPill("Remove font") {
                    EmojiStyle.removeCustom(ctx)
                    if (selected == EmojiStyle.CUSTOM) { selected = EmojiStyle.SYSTEM; prefs.emojiStyle = EmojiStyle.SYSTEM }
                    customRev++
                }
            }
        }
    }
}

@Composable
private fun EmojiTile(
    name: String,
    note: String,
    sample: List<String>,
    family: FontFamily?,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val c = LocalSihela.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(shape)
            .background(if (selected) c.glassStrong else c.glass)
            .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) c.cta else c.rim), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (sample.size > 1) Arrangement.SpaceBetween else Arrangement.Start) {
            sample.forEach { Text(it, fontSize = 20.sp, fontFamily = family, maxLines = 1, color = c.text) }
        }
        Spacer(Modifier.height(8.dp))
        Text(name, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(note, color = c.textSoft, fontSize = 12.sp, lineHeight = 16.sp, minLines = 3, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}
