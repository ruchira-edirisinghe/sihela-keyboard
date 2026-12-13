package lk.sihela.keyboard.settings.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A text box in the app's glass style. */
@Composable
fun GlassField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    password: Boolean = false,
    minLines: Int = 1,
) {
    val c = LocalSihela.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = minLines,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = if (password) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.text, unfocusedTextColor = c.text,
            focusedBorderColor = c.cta, unfocusedBorderColor = c.rim,
            focusedLabelColor = c.cta, unfocusedLabelColor = c.textSoft,
            cursorColor = c.cta,
        ),
    )
}

/**
 * Asks for one or two lines of text. [check] returns why the text can't be used (shown under
 * the box), or null when it can.
 */
@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initial: String = "",
    confirm: String = "Save",
    note: String? = null,
    label2: String? = null,
    initial2: String = "",
    password: Boolean = false,
    check: (String, String) -> String? = { a, _ -> if (a.isBlank()) "" else null },
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalSihela.current
    var text by remember { mutableStateOf(initial) }
    var text2 by remember { mutableStateOf(initial2) }
    val problem = check(text, text2)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                if (note != null) {
                    Text(note, fontSize = 14.sp, lineHeight = 19.sp, color = c.textSoft)
                    Spacer(Modifier.height(10.dp))
                }
                GlassField(text, { text = it }, label, password = password)
                if (label2 != null) {
                    Spacer(Modifier.height(8.dp))
                    GlassField(text2, { text2 = it }, label2, singleLine = password, password = password, minLines = if (password) 1 else 2)
                }
                if (!problem.isNullOrEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(problem, color = c.warning, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = problem == null, onClick = { onDismiss(); onConfirm(text.trim(), text2.trim()) }) {
                Text(confirm, color = if (problem == null) c.cta else c.textSoft, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.text, fontWeight = FontWeight.SemiBold) }
        },
        containerColor = if (c.dark) Color(0xFF1C1B23) else Color(0xFFFAF9FD),
        titleContentColor = c.text,
        textContentColor = c.textSoft,
    )
}
