package lk.sihela.keyboard.settings.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import lk.sihela.keyboard.ime.Icon

/**
 * The app's popup: a rounded glass card on the app's base colour with a soft glow, a bold title
 * (with an optional icon badge), the [content], and pill buttons. [dismiss] is the plain glass
 * button (null hides it); [confirm] is the filled one, in the warning colour when [destructive].
 */
@Composable
fun SihelaDialog(
    title: String,
    onDismiss: () -> Unit,
    icon: Icon? = null,
    confirm: String? = null,
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
    onConfirm: () -> Unit = {},
    dismiss: String? = "Cancel",
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalSihela.current
    val shape = RoundedCornerShape(28.dp)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 20.dp).widthIn(max = 440.dp).fillMaxWidth()
                .clip(shape)
                .background(c.base)
                .background(Brush.linearGradient(listOf(c.glowA.copy(alpha = 0.35f), Color.Transparent, c.glowB.copy(alpha = 0.25f))))
                .background(c.glassStrong)
                .border(BorderStroke(1.dp, c.rim), shape)
                .padding(22.dp),
        ) {
            if (icon != null) {
                IconBadge(icon, 46.dp)
                Spacer(Modifier.height(14.dp))
            }
            Text(title, color = c.text, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
            Spacer(Modifier.height(10.dp))
            content()
            if (dismiss != null || confirm != null) {
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (dismiss != null) DialogButton(dismiss, filled = false, warning = false, enabled = true, Modifier.weight(1f), onDismiss)
                    if (confirm != null) {
                        DialogButton(confirm, filled = true, warning = destructive, enabled = confirmEnabled, Modifier.weight(1f)) {
                            onDismiss(); onConfirm()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogButton(text: String, filled: Boolean, warning: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalSihela.current
    val fill = if (warning) c.warning else c.cta
    Box(
        modifier.height(50.dp).alpha(if (enabled) 1f else 0.35f).clip(CircleShape)
            .background(if (filled) fill else c.glassStrong)
            .border(BorderStroke(1.dp, if (filled) Color.Transparent else c.rim), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1,
            color = when {
                !filled -> c.text
                warning -> if (c.dark) c.onCta else Color.White
                else -> c.onCta
            },
        )
    }
}
