package lk.sihela.keyboard.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.update.WhatsNew

/** What's new in this version, shown once after an update. */
@Composable
fun WhatsNewDialog(notes: WhatsNew.Notes, name: String, onDismiss: () -> Unit) {
    val c = LocalSihela.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                (if (name.isNotEmpty()) "$name, here's" else "Here's") + " what's new in ${notes.version}",
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                WhatsNewList(notes)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Got it", color = c.cta, fontWeight = FontWeight.SemiBold) }
        },
        containerColor = if (c.dark) Color(0xFF1C1B23) else Color(0xFFFAF9FD),
        titleContentColor = c.text,
        textContentColor = c.textSoft,
    )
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
