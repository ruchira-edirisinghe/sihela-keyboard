package lk.singlish.keyboard.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.singlish.keyboard.Prefs
import lk.singlish.keyboard.Shared
import lk.singlish.keyboard.otp.OtpLog
import lk.singlish.keyboard.otp.OtpStore
import lk.singlish.keyboard.translit.Singlish

/** Setup, OTP diagnostics and settings for the keyboard. */
class MainActivity : ComponentActivity() {
    /** Bumped on resume so setup statuses are re-checked after visiting system settings. */
    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme { SettingsScreen(resumeTick.intValue) }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // The keyboard picker is a dialog: re-check when it closes.
        if (hasFocus) resumeTick.intValue++
    }
}

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
    }
}

@Composable
private fun SettingsScreen(tick: Int) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Singlish Keyboard", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                "Type Sinhala in Singlish, with OTP codes, emoji and clipboard. Everything stays on this phone: the app has no internet access.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item { TryItCard() }
        item { SetupCard(tick) }
        item { OtpCard(prefs, tick) }
        item { TypingCard(prefs) }
        item { LookCard(prefs) }
        item { ClipboardCard(prefs) }
        item { GuideCard() }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ---------------------------------------------------------------- building blocks

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String? = null, initial: Boolean, onChange: (Boolean) -> Unit) {
    var checked by remember { mutableStateOf(initial) }
    Row(
        Modifier.fillMaxWidth().clickable { checked = !checked; onChange(checked) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = { checked = it; onChange(it) })
    }
}

@Composable
private fun StepRow(done: Boolean, title: String, detail: String, action: String?, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(26.dp).background(
                if (done) Color(0xFF2E9E5B) else MaterialTheme.colorScheme.outlineVariant, CircleShape,
            ),
            contentAlignment = Alignment.Center,
        ) { Text(if (done) "✓" else "", color = Color.White, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (action != null) {
            Spacer(Modifier.width(8.dp))
            if (done) TextButton(onClick = onAction) { Text(action) } else Button(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun <T> ChoiceRow(options: List<Pair<T, String>>, initial: T, onChange: (T) -> Unit) {
    var selected by remember { mutableStateOf(initial) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { selected = value; onChange(value) },
                label = { Text(label) },
            )
        }
    }
}

// ---------------------------------------------------------------- sections

@Composable
private fun TryItCard() {
    Section("Try it") {
        var text by remember { mutableStateOf("") }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Type here, e.g. kohomadha machan") },
            minLines = 2,
        )
    }
}

@Composable
private fun SetupCard(tick: Int) {
    val ctx = LocalContext.current
    // Reading tick makes these re-check whenever the screen resumes.
    val enabled = remember(tick) { SetupState.keyboardEnabled(ctx) }
    val selected = remember(tick) { SetupState.keyboardSelected(ctx) }
    var sms by remember(tick) { mutableStateOf(SetupState.smsAllowed(ctx)) }
    val notif = remember(tick) { SetupState.notificationAccess(ctx) }
    var smsDenied by remember { mutableStateOf(false) }
    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        sms = ok
        smsDenied = !ok
    }

    Section("Setup") {
        StepRow(enabled, "1. Turn on the keyboard", "In Android's keyboard list, switch on Singlish Keyboard.", if (enabled) "Open" else "Turn on") {
            SetupState.openKeyboardSettings(ctx)
        }
        StepRow(selected, "2. Choose it", "Make Singlish Keyboard the keyboard you type with.", "Choose") {
            SetupState.showKeyboardPicker(ctx)
        }
        StepRow(sms, "3. OTP codes from SMS", "Reads incoming SMS on the phone to find codes.", if (sms) null else "Allow") {
            smsLauncher.launch(Manifest.permission.RECEIVE_SMS)
        }
        StepRow(notif, "4. OTP codes from WhatsApp, email and apps", "Notification access lets the keyboard read codes in notifications.", if (notif) "Open" else "Allow") {
            SetupState.openNotificationAccess(ctx)
        }
        if (smsDenied || !notif) {
            Spacer(Modifier.height(4.dp))
            Text(
                "If Android says \"Restricted setting\": open App info, tap ⋮ (top right), choose \"Allow restricted settings\", then try again. " +
                    "This happens for apps installed from a file instead of a store.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { SetupState.openAppInfo(ctx) }) { Text("Open App info") }
        }
    }
}

@Composable
private fun OtpCard(prefs: Prefs, tick: Int) {
    val ctx = LocalContext.current
    var log by remember(tick) { mutableStateOf(OtpLog.entries(ctx)) }
    val hidden = log.count { it.message.startsWith("Hidden by Android") }
    var linked by remember(tick) { mutableIntStateOf(CompanionLink.linkedCount(ctx)) }
    val linkLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        linked = CompanionLink.linkedCount(ctx)
    }

    Section("OTP codes") {
        Text(
            "New codes appear as a chip at the top of the keyboard for 10 minutes. Tap the chip to type the code. Codes are kept in memory only.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SwitchRow("From SMS", initial = prefs.otpFromSms) { prefs.otpFromSms = it }
        SwitchRow("From notifications", "WhatsApp, Gmail, Outlook, banking apps and others", prefs.otpFromNotifications) { prefs.otpFromNotifications = it }
        SwitchRow("From copied text", "Tap \"Copy code\" on a notification and the code shows in the keyboard", prefs.otpFromClipboard) { prefs.otpFromClipboard = it }
        SwitchRow("Clean up after use", "Dismiss the code's notification after you insert it", prefs.otpCleanup) { prefs.otpCleanup = it }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("If codes show as hidden", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (hidden > 0) {
            Text(
                "Android hid $hidden recent OTP notification(s) from this app.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            "Android 15 and newer hide OTP notifications from apps it doesn't trust. SMS codes still work through step 3. " +
                "To unhide WhatsApp and email codes, run this once from a computer with USB debugging on " +
                "(turn off Auto Blocker first on Samsung):",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val cmd = SetupState.adbGrantCommand(ctx)
        Box(
            Modifier.fillMaxWidth().padding(vertical = 6.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(10.dp))
                .padding(10.dp),
        ) { Text(cmd, fontFamily = FontFamily.Monospace, fontSize = 12.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("adb command", cmd))
                Toast.makeText(ctx, "Command copied", Toast.LENGTH_SHORT).show()
            }) { Text("Copy command") }
        }
        if (CompanionLink.supported(ctx)) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Or try linking a Bluetooth device you own (watch, earbuds). Android lets companion apps see hidden codes. " +
                    (if (linked > 0) "Linked devices: $linked." else "No device linked."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    CompanionLink.start(
                        ctx,
                        launch = { linkLauncher.launch(IntentSenderRequest.Builder(it).build()) },
                        onError = { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() },
                    )
                }) { Text("Link a device") }
                if (linked > 0) TextButton(onClick = { CompanionLink.unlinkAll(ctx); linked = 0 }) { Text("Unlink") }
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Recent OTP activity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                OtpStore.offer(OtpStore.Otp("123456", "Test", null, System.currentTimeMillis(), null))
                Toast.makeText(ctx, "Test code 123456 added. Open the keyboard in \"Try it\".", Toast.LENGTH_LONG).show()
            }) { Text("Test chip") }
            TextButton(onClick = { OtpLog.clear(ctx); log = emptyList() }) { Text("Clear") }
        }
        if (log.isEmpty()) {
            Text(
                "Nothing yet. When a code arrives by SMS, WhatsApp or email, it is listed here (masked), so you can see which sources work on this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        log.take(12).forEach { e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text(e.source, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(96.dp))
                Text(e.message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text(
                    DateUtils.getRelativeTimeSpanString(e.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TypingCard(prefs: Prefs) {
    val ctx = LocalContext.current
    Section("Typing") {
        Text("Start in", style = MaterialTheme.typography.bodyLarge)
        ChoiceRow(listOf(true to "සිංහල (Singlish)", false to "English"), prefs.sinhalaByDefault) { prefs.sinhalaByDefault = it }
        SwitchRow("Remember language per app", "e.g. Sinhala in WhatsApp, English in Gmail", prefs.perAppLanguage) { prefs.perAppLanguage = it }
        SwitchRow("Sinhala letters on keys", "Small hint showing what each key types", prefs.showHints) { prefs.showHints = it }
        SwitchRow("Number row", initial = prefs.numberRow) { prefs.numberRow = it }
        SwitchRow("Word suggestions", initial = prefs.suggestions) { prefs.suggestions = it }
        SwitchRow("Learn words I type", "Stored on this phone only; never in password fields", prefs.learnWords) { prefs.learnWords = it }
        SwitchRow("Auto-capitalise (English)", initial = prefs.autoCaps) { prefs.autoCaps = it }
        SwitchRow("Double-space types a full stop", initial = prefs.doubleSpacePeriod) { prefs.doubleSpacePeriod = it }
        TextButton(onClick = {
            Shared.userSinhala(ctx).clear()
            Shared.userEnglish(ctx).clear()
            Toast.makeText(ctx, "Learned words cleared", Toast.LENGTH_SHORT).show()
        }) { Text("Forget learned words") }
    }
}

@Composable
private fun LookCard(prefs: Prefs) {
    Section("Look and feel") {
        Text("Theme", style = MaterialTheme.typography.bodyLarge)
        ChoiceRow(listOf("system" to "System", "light" to "Light", "dark" to "Dark"), prefs.theme) { prefs.theme = it }
        Spacer(Modifier.height(8.dp))
        var height by remember { mutableStateOf(prefs.heightScale) }
        Text("Keyboard height: ${(height * 100).toInt()}%", style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = height,
            onValueChange = { height = it },
            onValueChangeFinished = { prefs.heightScale = height },
            valueRange = 0.8f..1.3f,
            steps = 9,
        )
        SwitchRow("Vibrate on key press", initial = prefs.vibrate) { prefs.vibrate = it }
        SwitchRow("Sound on key press", initial = prefs.sound) { prefs.sound = it }
        SwitchRow("Key preview popup", initial = prefs.keyPreview) { prefs.keyPreview = it }
    }
}

@Composable
private fun ClipboardCard(prefs: Prefs) {
    val ctx = LocalContext.current
    Section("Clipboard") {
        SwitchRow("Keep clipboard history", "Copies marked sensitive (passwords) are never saved", prefs.clipboardHistory) { prefs.clipboardHistory = it }
        Text("Keep unpinned clips for", style = MaterialTheme.typography.bodyLarge)
        ChoiceRow(listOf(1 to "1 hour", 24 to "1 day", 168 to "7 days"), prefs.clipRetentionHours) { prefs.clipRetentionHours = it }
        TextButton(onClick = {
            Shared.clipboard(ctx).clearUnpinned()
            Toast.makeText(ctx, "Unpinned clips cleared", Toast.LENGTH_SHORT).show()
        }) { Text("Clear clipboard history") }
    }
}

@Composable
private fun GuideCard() {
    var open by remember { mutableStateOf(false) }
    Section("Singlish guide") {
        Text(
            "Type how it sounds. Use h for the softer letter (th = ත, t = ට, dh = ද, d = ඩ) and capitals for the heavier one " +
                "(N = ණ, L = ළ, Sh = ෂ). Double the vowel for a long one (kaa = කා). Loose spelling still finds the right word in the suggestions.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { open = !open }) { Text(if (open) "Hide full table" else "Show full table") }
        if (open) {
            Singlish.guide().forEach { (keys, result) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(keys, fontFamily = FontFamily.Monospace, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(result, fontSize = 17.sp, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
