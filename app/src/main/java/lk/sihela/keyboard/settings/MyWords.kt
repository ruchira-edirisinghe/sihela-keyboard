package lk.sihela.keyboard.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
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
import lk.sihela.keyboard.settings.ui.Rule
import lk.sihela.keyboard.settings.ui.ScreenBar
import lk.sihela.keyboard.settings.ui.SmallPill
import lk.sihela.keyboard.settings.ui.fadingEdges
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
    var byCount by remember { mutableStateOf(true) }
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

    val all = remember(sinhala, version) { words.savedWords() }
    val list = remember(all, query, byCount) {
        val q = query.trim().lowercase()
        // Sinhala words can be searched in Singlish too: kohoma finds කොහොමද.
        val qSinhala = if (sinhala && q.isNotEmpty() && q.all { it.code < 128 }) lk.sihela.keyboard.translit.Singlish.toSinhala(q) else null
        all.entries
            .filter { e -> q.isEmpty() || e.key.lowercase().contains(q) || (qSinhala != null && e.key.contains(qSinhala)) }
            .sortedWith(
                if (byCount) compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }
                else compareBy { it.key.lowercase() }
            )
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

    val c = LocalSihela.current
    val listState = rememberLazyListState()
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        ScreenBar("My ", "words", onBack = onBack)
        // Language, search and sorting stay put; only the words scroll.
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Segmented(listOf(true to "සිංහල", false to "English"), sinhala) { sinhala = it; query = "" }
            GlassField(query, { query = it }, if (sinhala) "Search, in Sinhala or Singlish" else "Search")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallPill("Most used", filled = byCount) { byCount = true }
                SmallPill("A–Z", filled = !byCount) { byCount = false }
                Spacer(Modifier.weight(1f))
                SmallPill("+ Add", filled = true) { adding = true }
            }
        }
        LazyColumn(
            Modifier.fillMaxSize().fadingEdges(listState),
            state = listState,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        ) {
            item {
                Soft(
                    (if (query.isBlank()) "${all.size} saved " + (if (all.size == 1) "word" else "words")
                    else "${list.size} of ${all.size}") +
                        ". A word is saved once you have typed it twice, so a slip doesn't come back as a suggestion.",
                    Modifier.padding(start = 4.dp, bottom = 10.dp), size = 13,
                )
            }
            if (list.isEmpty()) {
                item {
                    Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
                        Soft(
                            if (query.isNotBlank()) "No saved word has “${query.trim()}” in it."
                            else "No saved words yet. Type a word twice and it shows here.",
                        )
                    }
                }
            }
            itemsIndexed(list, key = { _, e -> e.key }) { i, (w, n) ->
                val r = 22.dp
                val shape = when {
                    list.size == 1 -> RoundedCornerShape(r)
                    i == 0 -> RoundedCornerShape(topStart = r, topEnd = r)
                    i == list.lastIndex -> RoundedCornerShape(bottomStart = r, bottomEnd = r)
                    else -> RectangleShape
                }
                Column(Modifier.fillMaxWidth().clip(shape).background(c.glass).padding(horizontal = 10.dp)) {
                    if (i > 0) Rule()
                    WordRow(w, n, onEdit = { editing = w }, onDelete = { deleting = w })
                }
            }
        }
    }
}

@Composable
private fun WordRow(word: String, count: Int, onEdit: () -> Unit, onDelete: () -> Unit) {
    val c = LocalSihela.current
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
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
