package lk.sihela.keyboard.settings

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.Shared
import lk.sihela.keyboard.dict.UserWords
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.settings.ui.ConfirmDialog
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.GlassField
import lk.sihela.keyboard.settings.ui.LineIcon
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.PillButton
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.Segmented
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.TextInputDialog

/**
 * The words the keyboard has saved from your typing (typed at least twice), Sinhala or English:
 * search, add, rename and delete them. Deleting also forgets the word pairs it was in.
 */
@Composable
fun MyWordsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var sinhala by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    // Bumped after every change so the list is read again.
    var version by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }

    val words: UserWords = if (sinhala) Shared.userSinhala(ctx) else Shared.userEnglish(ctx)
    val pairs: UserWords = if (sinhala) Shared.pairsSinhala(ctx) else Shared.pairsEnglish(ctx)
    fun save() { words.save(); pairs.save(); version++ }
    fun valid(w: String): String? = when {
        w.isBlank() -> ""
        w.trim().length < 2 -> "At least two letters"
        w.trim().any { it.isWhitespace() } -> "One word, no spaces"
        else -> null
    }
    fun key(w: String) = if (sinhala) w.trim() else w.trim().lowercase()

    val list = remember(sinhala, query, version) {
        val q = query.trim().lowercase()
        words.savedWords().entries
            .filter { q.isEmpty() || it.key.lowercase().contains(q) }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
    }

    editing?.let { old ->
        TextInputDialog(
            "Edit word", "Word", initial = old, icon = Icon.BOOK,
            check = { a, _ -> valid(a) },
            onConfirm = { a, _ ->
                val new = key(a)
                if (new != old && words.rename(old, new)) {
                    pairs.forgetMatching { it.endsWith(" $old") || it.startsWith("$old ") }
                    save()
                }
            },
            onDismiss = { editing = null },
        )
    }
    if (adding) {
        TextInputDialog(
            "Add a word", icon = Icon.BOOK, label = if (sinhala) "Word in Sinhala letters" else "Word",
            note = if (sinhala) "Type it in Sinhala (switch the keyboard to සිං). It is suggested from now on." else "It is suggested from now on and never autocorrected.",
            confirm = "Add",
            check = { a, _ ->
                valid(a) ?: if (sinhala && a.none { it in '඀'..'෿' }) "Use Sinhala letters, or add it under English" else null
            },
            onConfirm = { a, _ -> if (words.add(key(a))) save() },
            onDismiss = { adding = false },
        )
    }
    deleting?.let { w ->
        ConfirmDialog(
            "Delete “$w”?",
            "It won't be suggested any more, and the keyboard forgets the word pairs it was in.",
            "Delete",
            icon = Icon.TRASH,
            onConfirm = {
                words.forget(w)
                pairs.forgetMatching { it.endsWith(" $w") || it.startsWith("$w ") }
                save()
                Toast.makeText(ctx, "Deleted “$w”", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { deleting = null },
        )
    }

    ScreenFrame(
        "My ", "words",
        subtitle = "Words you have typed at least twice. A word typed once isn't saved, so a slip doesn't come back as a suggestion.",
        onBack = onBack,
    ) {
        Segmented(listOf(true to "සිංහල", false to "English"), sinhala) { sinhala = it; query = "" }
        GlassField(query, { query = it }, "Search")
        PillButton("Add a word", Modifier.fillMaxWidth()) { adding = true }
        Glass(Modifier.fillMaxWidth(), padding = 10.dp) {
            if (list.isEmpty()) {
                Soft(
                    if (query.isNotBlank()) "No saved word has “${query.trim()}” in it."
                    else "No saved words yet. Type a word twice and it shows here.",
                    Modifier.padding(10.dp),
                )
            }
            // Long lists: the first 300 most used, search finds the rest.
            list.take(300).forEach { (w, n) ->
                WordRow(w, n, onEdit = { editing = w }, onDelete = { deleting = w })
            }
            if (list.size > 300) Soft("…and ${list.size - 300} more. Search to find them.", Modifier.padding(10.dp), size = 13)
        }
    }
}

@Composable
private fun WordRow(word: String, count: Int, onEdit: () -> Unit, onDelete: () -> Unit) {
    val c = LocalSihela.current
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(word, color = c.text, fontSize = 18.sp)
            Soft(if (count >= 1000) "Typed often" else "Typed $count times", size = 12)
        }
        IconTap(Icon.TEXT, "Edit $word", onEdit)
        Spacer(Modifier.width(2.dp))
        IconTap(Icon.TRASH, "Delete $word", onDelete)
    }
}

@Composable
private fun IconTap(icon: Icon, description: String, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { LineIcon(icon, Modifier.size(20.dp), LocalSihela.current.textSoft) }
}
