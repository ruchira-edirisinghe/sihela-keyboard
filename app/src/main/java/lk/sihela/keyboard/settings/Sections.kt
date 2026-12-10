package lk.sihela.keyboard.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.Shared
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.otp.OtpLog
import lk.sihela.keyboard.otp.OtpStore
import lk.sihela.keyboard.settings.ui.CodeBox
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.LineIcon
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.Rule
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.Segmented
import lk.sihela.keyboard.settings.ui.SmallPill
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.TextLink
import lk.sihela.keyboard.settings.ui.Title
import lk.sihela.keyboard.settings.ui.ToggleRow
import lk.sihela.keyboard.translit.Singlish

// ---------------------------------------------------------------- setup

@Composable
fun SetupScreen(tick: Int, onBack: () -> Unit) {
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

    ScreenFrame("Get set up in\n", "four", " steps", subtitle = "Two to type, two for OTP codes.", onBack = onBack) {
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            StepRow(1, enabled, "Turn on the keyboard", "In Android's keyboard list, switch on සිhela.", if (enabled) "Open" else "Turn on") {
                SetupState.openKeyboardSettings(ctx)
            }
            Rule()
            StepRow(2, selected, "Choose it", "Make සිhela the keyboard you type with.", if (selected) "Change" else "Choose") {
                SetupState.showKeyboardPicker(ctx)
            }
            Rule()
            StepRow(3, sms, "OTP codes from SMS", "Reads incoming SMS on the phone to find codes.", if (sms) null else "Allow") {
                smsLauncher.launch(Manifest.permission.RECEIVE_SMS)
            }
            Rule()
            StepRow(4, notif, "Codes from WhatsApp, email and apps", "Notification access lets the keyboard read codes in notifications.", if (notif) "Open" else "Allow") {
                SetupState.openNotificationAccess(ctx)
            }
        }
        if (smsDenied || !notif) {
            Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
                Title("If Android says \"Restricted setting\"", size = 15)
                Spacer(Modifier.height(6.dp))
                Soft(
                    "Open App info, tap ⋮ (top right), choose \"Allow restricted settings\", then try again. " +
                        "This happens for apps installed from a file instead of a store.",
                    size = 13,
                )
                Spacer(Modifier.height(10.dp))
                SmallPill("Open App info") { SetupState.openAppInfo(ctx) }
            }
        }
        if (enabled && selected) {
            SectionLabel("Try it")
            TryField()
        }
    }
}

@Composable
private fun StepRow(n: Int, done: Boolean, title: String, detail: String, action: String?, onAction: () -> Unit) {
    val c = LocalSihela.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(34.dp).clip(CircleShape)
                .background(if (done) c.cta else c.glassStrong)
                .border(BorderStroke(1.dp, if (done) c.cta else c.rim), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) LineIcon(Icon.CHECK, Modifier.size(18.dp), c.onCta)
            else Text("$n", color = c.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Title(title, size = 15)
            Soft(detail, size = 12)
        }
        if (action != null) {
            Spacer(Modifier.width(8.dp))
            SmallPill(action, filled = !done, onClick = onAction)
        }
    }
}

// ---------------------------------------------------------------- OTP

@Composable
fun OtpScreen(prefs: Prefs, tick: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val c = LocalSihela.current
    var log by remember(tick) { mutableStateOf(OtpLog.entries(ctx)) }
    val hidden = log.count { it.message.startsWith("Hidden by Android") }
    var linked by remember(tick) { mutableIntStateOf(CompanionLink.linkedCount(ctx)) }
    val linkLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        linked = CompanionLink.linkedCount(ctx)
    }

    ScreenFrame(
        "Codes, right where\nyou ", "type",
        subtitle = "New codes show at the top of the keyboard for 10 minutes. Tap to type one. Codes are kept in memory only.",
        onBack = onBack,
    ) {
        SectionLabel("Where to look")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            ToggleRow("SMS", initial = prefs.otpFromSms) { prefs.otpFromSms = it }
            ToggleRow("Notifications", "WhatsApp, Gmail, Outlook, banking apps and others", prefs.otpFromNotifications) { prefs.otpFromNotifications = it }
            ToggleRow("Copied text", "Tap \"Copy code\" on a notification and the code shows in the keyboard", prefs.otpFromClipboard) { prefs.otpFromClipboard = it }
            Rule()
            ToggleRow("Clean up after use", "Dismiss the code's notification after you type it", prefs.otpCleanup) { prefs.otpCleanup = it }
        }

        SectionLabel("If codes show as hidden")
        Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
            if (hidden > 0) {
                Text(
                    "Android hid $hidden recent OTP notification(s) from this app.",
                    color = c.warning, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
            }
            Soft(
                "Android 15 and newer hide OTP notifications from apps it doesn't trust. SMS codes still work. " +
                    "To unhide WhatsApp and email codes, run this once from a computer with USB debugging on " +
                    "(turn off Auto Blocker first on Samsung):",
                size = 13,
            )
            Spacer(Modifier.height(10.dp))
            val cmd = SetupState.adbGrantCommand(ctx)
            CodeBox(cmd)
            Spacer(Modifier.height(10.dp))
            SmallPill("Copy command", filled = true) {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("adb command", cmd))
                Toast.makeText(ctx, "Command copied", Toast.LENGTH_SHORT).show()
            }
            if (CompanionLink.supported(ctx)) {
                Rule()
                Soft(
                    "Or link a Bluetooth device you own (watch, earbuds). Android lets companion apps see hidden codes. " +
                        (if (linked > 0) "Linked devices: $linked." else "No device linked."),
                    size = 13,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallPill("Link a device") {
                        CompanionLink.start(
                            ctx,
                            launch = { linkLauncher.launch(IntentSenderRequest.Builder(it).build()) },
                            onError = { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() },
                        )
                    }
                    if (linked > 0) SmallPill("Unlink") { CompanionLink.unlinkAll(ctx); linked = 0 }
                }
            }
        }

        SectionLabel("Recent activity")
        Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallPill("Test chip") {
                    OtpStore.offer(OtpStore.Otp("123456", "Test", null, System.currentTimeMillis(), null))
                    Toast.makeText(ctx, "Test code 123456 added. Open the keyboard to see it.", Toast.LENGTH_LONG).show()
                }
                if (log.isNotEmpty()) SmallPill("Clear") { OtpLog.clear(ctx); log = emptyList() }
            }
            Spacer(Modifier.height(10.dp))
            if (log.isEmpty()) {
                Soft(
                    "Nothing yet. When a code arrives by SMS, WhatsApp or email it is listed here (masked), so you can see which sources work on this phone.",
                    size = 13,
                )
            }
            log.take(12).forEach { e ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(e.source, color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(92.dp))
                    Text(e.message, color = c.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(
                        DateUtils.getRelativeTimeSpanString(e.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
                        color = c.textSoft, fontSize = 11.sp,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- typing

@Composable
fun TypingScreen(prefs: Prefs, onBack: () -> Unit) {
    val ctx = LocalContext.current
    ScreenFrame("Typing, your ", "way", onBack = onBack) {
        SectionLabel("Start in")
        var sinhala by remember { mutableStateOf(prefs.sinhalaByDefault) }
        Segmented(listOf(true to "සිංහල (Singlish)", false to "English"), sinhala) { sinhala = it; prefs.sinhalaByDefault = it }
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            ToggleRow("Remember language per app", "e.g. Sinhala in WhatsApp, English in Gmail", prefs.perAppLanguage) { prefs.perAppLanguage = it }
            ToggleRow("Sinhala letters on keys", "Small hint showing what each key types", prefs.showHints) { prefs.showHints = it }
            ToggleRow("Number row", initial = prefs.numberRow) { prefs.numberRow = it }
        }
        SectionLabel("Words")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            ToggleRow("Word suggestions", initial = prefs.suggestions) { prefs.suggestions = it }
            ToggleRow("Learn words I type", "Stored on this phone only; never in password fields", prefs.learnWords) { prefs.learnWords = it }
            ToggleRow("Auto-capitalise (English)", initial = prefs.autoCaps) { prefs.autoCaps = it }
            ToggleRow("Double-space types a full stop", initial = prefs.doubleSpacePeriod) { prefs.doubleSpacePeriod = it }
            Rule()
            TextLink("Forget learned words") {
                Shared.userSinhala(ctx).clear()
                Shared.userEnglish(ctx).clear()
                Toast.makeText(ctx, "Learned words cleared", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

// ---------------------------------------------------------------- clipboard

@Composable
fun ClipboardScreen(prefs: Prefs, onBack: () -> Unit) {
    val ctx = LocalContext.current
    ScreenFrame(
        "Everything you\n", "copied",
        subtitle = "Open it from the clipboard button above the keys. Pin a clip to keep it.",
        onBack = onBack,
    ) {
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            ToggleRow("Keep clipboard history", "Copies marked sensitive (passwords) are never saved", prefs.clipboardHistory) { prefs.clipboardHistory = it }
        }
        SectionLabel("Keep unpinned clips for")
        var hours by remember { mutableIntStateOf(prefs.clipRetentionHours) }
        Segmented(listOf(1 to "1 hour", 24 to "1 day", 168 to "7 days"), hours) { hours = it; prefs.clipRetentionHours = it }
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            TextLink("Clear clipboard history") {
                Shared.clipboard(ctx).clearUnpinned()
                Toast.makeText(ctx, "Unpinned clips cleared", Toast.LENGTH_SHORT).show()
            }
            Soft("Pinned clips are kept.", size = 12, modifier = Modifier.padding(start = 14.dp))
        }
    }
}

// ---------------------------------------------------------------- guide

@Composable
fun GuideScreen(onBack: () -> Unit) {
    ScreenFrame(
        "Type how it ", "sounds",
        subtitle = "Use h for the softer letter (th = ත, t = ට, dh = ද, d = ඩ) and capitals for the heavier one " +
            "(N = ණ, L = ළ, Sh = ෂ). Double the vowel for a long one (kaa = කා). Loose spelling still finds the right word.",
        onBack = onBack,
    ) {
        SectionLabel("Examples")
        Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
            listOf("kohomadha" to "කොහොමද", "gedhara" to "ගෙදර", "lassana" to "ලස්සන", "laxkaava" to "ලංකාව", "sthuuthiyi" to "ස්තූතියි")
                .forEach { (k, v) -> GuideRow(k, v) }
        }
        SectionLabel("Every key")
        Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
            Singlish.guide().forEach { (keys, result) -> GuideRow(keys, result) }
        }
        Soft("ං is x, ඃ is H. A consonant on its own gets the hal mark (k = ක්).", size = 12, modifier = Modifier.padding(horizontal = 6.dp))
    }
}

@Composable
private fun GuideRow(keys: String, result: String) {
    val c = LocalSihela.current
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(keys, color = c.textSoft, fontFamily = FontFamily.Monospace, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(result, color = c.text, fontSize = 18.sp, modifier = Modifier.weight(1f))
    }
}
