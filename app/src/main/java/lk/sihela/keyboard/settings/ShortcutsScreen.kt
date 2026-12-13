package lk.sihela.keyboard.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.dict.Shortcuts
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.settings.ui.ConfirmDialog
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.LineIcon
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.PillButton
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.TextInputDialog

/** Text shortcuts: type the trigger (@addr) and its text (the whole address) is offered as a suggestion. */
@Composable
fun ShortcutsScreen(prefs: Prefs, onBack: () -> Unit) {
    var list by remember { mutableStateOf(Shortcuts.parse(prefs.textShortcuts)) }
    var editing by remember { mutableStateOf<Shortcuts.Shortcut?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Shortcuts.Shortcut?>(null) }
    fun save(new: List<Shortcuts.Shortcut>) { list = new; prefs.textShortcuts = Shortcuts.toJson(new) }

    @Composable
    fun editor(old: Shortcuts.Shortcut?, onDone: () -> Unit) = TextInputDialog(
        if (old == null) "New shortcut" else "Edit shortcut", "Shortcut, e.g. @addr", icon = Icon.KEYBOARD,
        initial = old?.trigger.orEmpty(),
        label2 = "Text it types", initial2 = old?.text.orEmpty(),
        confirm = "Save",
        check = { t, x ->
            if (t.isBlank()) "" else Shortcuts.problem(t) ?: when {
                list.any { it !== old && it.trigger.equals(t.trim(), ignoreCase = true) } -> "You already have that shortcut"
                x.isBlank() -> ""
                x.length > Shortcuts.MAX_TEXT -> "The text is too long"
                else -> null
            }
        },
        onConfirm = { t, x ->
            val s = Shortcuts.Shortcut(t.trim(), x)
            save(if (old == null) list + s else list.map { if (it === old) s else it })
        },
        onDismiss = onDone,
    )

    editing?.let { old -> editor(old) { editing = null } }
    if (adding) editor(null) { adding = false }
    deleting?.let { s ->
        ConfirmDialog("Delete ${s.trigger}?", "The shortcut and its text are removed.", "Delete",
            onConfirm = { save(list.filter { it !== s }) }, onDismiss = { deleting = null }, icon = Icon.TRASH)
    }

    ScreenFrame(
        "Text ", "shortcuts",
        subtitle = "Type a shortcut and its text shows in the suggestions: tap it to type the whole text. " +
            "For an address, an account number or a message you send often. Stored on this phone only.",
        onBack = onBack,
    ) {
        PillButton("Add a shortcut", Modifier.fillMaxWidth(), enabled = list.size < Shortcuts.MAX) { adding = true }
        Glass(Modifier.fillMaxWidth(), padding = 10.dp) {
            if (list.isEmpty()) Soft("No shortcuts yet. Try @addr for your address.", Modifier.padding(10.dp))
            list.forEach { s -> ShortcutRow(s, onEdit = { editing = s }, onDelete = { deleting = s }) }
        }
        Soft("Not offered in password fields.", Modifier.padding(horizontal = 6.dp), size = 12)
    }
}

@Composable
private fun ShortcutRow(s: Shortcuts.Shortcut, onEdit: () -> Unit, onDelete: () -> Unit) {
    val c = LocalSihela.current
    Row(
        Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).clickable(onClick = onEdit)
            .padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(s.trigger, color = c.text, fontFamily = FontFamily.Monospace, fontSize = 16.sp)
            Text(s.text.replace('\n', ' '), color = c.textSoft, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onDelete)
                .semantics { contentDescription = "Delete ${s.trigger}" },
            contentAlignment = Alignment.Center,
        ) { LineIcon(Icon.TRASH, Modifier.size(20.dp), c.textSoft) }
    }
}
