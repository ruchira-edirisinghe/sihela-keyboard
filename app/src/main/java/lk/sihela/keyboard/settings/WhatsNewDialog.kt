package lk.sihela.keyboard.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.SihelaDialog
import lk.sihela.keyboard.update.WhatsNew

/** What's new in this version, shown once after an update. */
@Composable
fun WhatsNewDialog(notes: WhatsNew.Notes, name: String, onDismiss: () -> Unit) {
    SihelaDialog(
        (if (name.isNotEmpty()) "$name, here's" else "Here's") + " what's new in ${notes.version}",
        onDismiss, icon = Icon.SPARKLE, confirm = "Got it", dismiss = null,
    ) {
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            WhatsNewList(notes)
        }
    }
}

@Composable
fun WhatsNewList(notes: WhatsNew.Notes) {
    val c = LocalSihela.current
    notes.items.forEach { item ->
        Row(Modifier.padding(vertical = 4.dp)) {
            Text("•", color = c.cta, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Text(item, color = c.text, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}
