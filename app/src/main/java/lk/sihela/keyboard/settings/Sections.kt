package lk.sihela.keyboard.settings

import android.Manifest
import android.content.pm.PackageManager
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
import lk.sihela.keyboard.otp.OtpNotificationListener
import lk.sihela.keyboard.otp.OtpStore
import androidx.core.content.edit
import lk.sihela.keyboard.settings.ui.ActionRow
import lk.sihela.keyboard.settings.ui.CodeBox
import lk.sihela.keyboard.settings.ui.FoldCard
import lk.sihela.keyboard.settings.ui.SettingsTab
import lk.sihela.keyboard.settings.ui.SettingsTabs
import lk.sihela.keyboard.settings.ui.TabPages
import lk.sihela.keyboard.settings.ui.rememberSettingsTab
import lk.sihela.keyboard.settings.ui.ConfirmDialog
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.LineIcon
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.Rule
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.Segmented
import lk.sihela.keyboard.settings.ui.SmallPill
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.Title
import lk.sihela.keyboard.settings.ui.ToggleRow
import lk.sihela.keyboard.translit.Singlish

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
    var smsOn by remember { mutableStateOf(prefs.otpFromSms) }
    var notifOn by remember { mutableStateOf(prefs.otpFromNotifications) }
    var smsAllowed by remember(tick) { mutableStateOf(SetupState.smsAllowed(ctx)) }
    val notifAllowed = remember(tick) { SetupState.notificationAccess(ctx) }
    // Android stops asking after the user says no twice; then only App info can allow it.
    var smsBlocked by remember { mutableStateOf(false) }
    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        smsAllowed = ok
        smsBlocked = !ok && SetupState.smsBlocked(ctx)
    }

    ScreenFrame(
        "Codes, right where\nyou ", "type",
        subtitle = "New codes show at the top of the keyboard for 10 minutes. Tap to type one. Codes are kept in memory only.",
        onBack = onBack,
    ) {
        SectionLabel("Where to look")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            ToggleRow("SMS", initial = prefs.otpFromSms) { prefs.otpFromSms = it; smsOn = it }
            if (smsOn && !smsAllowed) {
                if (smsBlocked) {
                    PermissionNote(
                        "Android won't ask again. Open App info, then Permissions, then SMS, and choose Allow.",
                        "Open App info",
                    ) { SetupState.openAppInfo(ctx) }
                } else {
                    PermissionNote("SMS access is off, so codes from texts can't show.", "Allow") {
                        smsLauncher.launch(Manifest.permission.RECEIVE_SMS)
                    }
                }
            }
            ToggleRow("Notifications", "WhatsApp, Gmail, Outlook, banking apps and others", prefs.otpFromNotifications) {
                prefs.otpFromNotifications = it; notifOn = it
                OtpNotificationListener.sync(ctx)
            }
            if (notifOn && !notifAllowed) {
                PermissionNote("Notification access is off, so codes from notifications can't show.", "Allow") {
                    SetupState.openNotificationAccess(ctx)
                }
            }
            ToggleRow("Copied text", "Tap \"Copy code\" on a notification and the code shows in the keyboard", prefs.otpFromClipboard) { prefs.otpFromClipboard = it }
            Rule()
            ToggleRow("Clean up after use", "Dismiss the code's notification after you type it", prefs.otpCleanup) { prefs.otpCleanup = it }
        }

        FoldCard(
            "If codes show as hidden",
            "Android 15 and newer can hide WhatsApp and email codes. Tap for the fix.",
            startOpen = hidden > 0,
        ) {
            if (hidden > 0) {
                Text(
                    "Android hid $hidden recent OTP " + (if (hidden == 1) "notification" else "notifications") + " from this app.",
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
fun TypingScreen(prefs: Prefs, onBack: () -> Unit, open: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    var confirmForget by remember { mutableStateOf(false) }
    if (confirmForget) {
        ConfirmDialog(
            "Forget all learned words?",
            "Words the keyboard learned from your typing are deleted from this phone. This can't be undone.",
            "Forget",
            icon = Icon.TRASH,
            onConfirm = {
                Shared.userSinhala(ctx).clear()
                Shared.userEnglish(ctx).clear()
                Shared.pairsSinhala(ctx).clear()
                Shared.pairsEnglish(ctx).clear()
                Toast.makeText(ctx, "Learned words cleared", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { confirmForget = false },
        )
    }
    val tab = rememberSettingsTab(TYPING_TABS)
    ScreenFrame(
        "Typing, your ", "way", onBack = onBack,
        sticky = { SettingsTabs(TYPING_TABS.map { it.name }, tab.intValue) { tab.intValue = it } },
    ) {
        TabPages(tab.intValue) { page ->
        when (page) {
            0 -> TypingLanguage(prefs)
            1 -> {
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    ToggleRow("Word suggestions", "Words to tap above the keys as you type", prefs.suggestions) { prefs.suggestions = it }
                    ToggleRow("Next-word prediction", "After a space, the words you are likely to type next", prefs.prediction) { prefs.prediction = it }
                    ToggleRow("Emoji suggestions", "love → ❤️, හිනා or hinawa → 😂", prefs.emojiSuggestions) { prefs.emojiSuggestions = it }
                    ToggleRow(
                        "Password manager suggestions",
                        "Your password manager's logins in the top bar (Android 11+). සිhela never sees your passwords.",
                        prefs.passwordSuggestions,
                    ) { prefs.passwordSuggestions = it }
                }
                Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                    ToggleRow("Learn words I type", "Saved on this phone once typed twice, never from password fields. See them in My words.", prefs.learnWords) { prefs.learnWords = it }
                    Rule()
                    ActionRow("My words", "See, search, edit or delete every learned word") { open(Screens.MY_WORDS) }
                    ActionRow("Forget learned words", "Delete every word the keyboard learned", danger = true) { confirmForget = true }
                }
            }
            2 -> Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
                ToggleRow("Autocorrect (English)", "Fixes slips like teh or dont when you press space. Backspace puts your word back.", prefs.autocorrect) { prefs.autocorrect = it }
                ToggleRow("Sinhala spelling check", "kohomada → කොහොමද, not කොහොමඩ, when space is pressed. Backspace puts yours back.", prefs.sinhalaSpelling) { prefs.sinhalaSpelling = it }
                ToggleRow("Auto-capitalise (English)", "A capital letter at the start of a sentence", prefs.autoCaps) { prefs.autoCaps = it }
                ToggleRow("Double-space types a full stop", initial = prefs.doubleSpacePeriod) { prefs.doubleSpacePeriod = it }
                ToggleRow("Smart punctuation", "After a suggestion or swiped word, . , ? and ! go right after the word. A space you type stays.", prefs.smartPunctuation) { prefs.smartPunctuation = it }
            }
            else -> TypingSwipeAndVoice(prefs)
        }
        }
    }
}

/** The pages of the Typing screen, with the rows on each (search opens the right one). */
internal val TYPING_TABS = listOf(
    SettingsTab("Language", listOf("Start in", "Sinhala keyboard", "Remember language per app", "Sinhala letters on keys", "Number row", "Forget per-app choices")),
    SettingsTab("Suggestions", listOf("Word suggestions", "Next-word prediction", "Emoji suggestions", "Password manager suggestions", "Learn words I type", "Forget learned words")),
    SettingsTab("Corrections", listOf("Autocorrect (English)", "Sinhala spelling check", "Auto-capitalise (English)", "Double-space types a full stop", "Smart punctuation")),
    SettingsTab("Swipe & voice", listOf("Swipe typing", "Slide from delete to delete words", "Voice typing")),
)

@Composable
private fun TypingLanguage(prefs: Prefs) {
    val ctx = LocalContext.current
    var sinhala by remember { mutableStateOf(prefs.sinhalaByDefault) }
    var sinhalaLayout by remember { mutableStateOf(prefs.sinhalaLayout) }
    Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
        Title("Start in", size = 15)
        Spacer(Modifier.height(8.dp))
        Segmented(listOf(true to "සිංහල (Singlish)", false to "English"), sinhala) { sinhala = it; prefs.sinhalaByDefault = it }
        Spacer(Modifier.height(14.dp))
        Title("Sinhala keyboard", size = 15)
        Spacer(Modifier.height(8.dp))
        Segmented(listOf("singlish" to "Singlish (phonetic)", "wijesekara" to "Wijesekara"), sinhalaLayout) {
            sinhalaLayout = it; prefs.sinhalaLayout = it
        }
        Spacer(Modifier.height(6.dp))
        Soft(
            if (sinhalaLayout == "wijesekara") "The typewriter layout: each key types a Sinhala letter, shift the second one. Type the kombuva (ෙ) before its letter."
            else "Type Sinhala as it sounds on the English letters: kohomada → කොහොමද.",
            size = 13,
        )
    }
    Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
        ToggleRow("Sinhala letters on keys", "A small hint of what each key types", prefs.showHints) { prefs.showHints = it }
        ToggleRow("Number row", "1 to 0 above the letters", initial = prefs.numberRow) { prefs.numberRow = it }
        ToggleRow("Remember language per app", "Each app keeps the language you last used in it", prefs.perAppLanguage) { prefs.perAppLanguage = it }
        Rule()
        ActionRow("Forget per-app choices", "Every app starts in your \"Start in\" language again") {
            forgetAppLanguages(prefs)
            Toast.makeText(ctx, "Every app now starts in " + (if (sinhala) "Sinhala" else "English"), Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun TypingSwipeAndVoice(prefs: Prefs) {
    val ctx = LocalContext.current
    Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
        ToggleRow(
            "Swipe typing",
            "Draw across the letters without lifting your finger, in English or Singlish. Turn it off if words appear when you only meant to tap.",
            prefs.swipeTyping,
        ) { prefs.swipeTyping = it }
        ToggleRow("Slide from delete to delete words", "Slide left from delete to select words, let go to delete them", prefs.deleteSwipe) { prefs.deleteSwipe = it }
    }
    var voiceOn by remember { mutableStateOf(prefs.voiceTyping) }
    var micAllowed by remember { mutableStateOf(ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    var micAsked by remember { mutableStateOf(false) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        micAllowed = ok
        micAsked = true
    }
    Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
        ToggleRow(
            "Voice typing",
            "A mic button above the keys: speak Sinhala or English. Uses the phone's speech service (usually Google's), which may send your voice to Google.",
            prefs.voiceTyping,
        ) {
            prefs.voiceTyping = it
            voiceOn = it
            if (it && !micAllowed) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        if (voiceOn && !micAllowed) {
            if (micAsked) {
                PermissionNote("The microphone isn't allowed. Open App info, then Permissions, then Microphone.", "App info") {
                    SetupState.openAppInfo(ctx)
                }
            } else {
                PermissionNote("Voice typing needs the microphone.", "Allow") { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
            }
        }
    }
}

// ---------------------------------------------------------------- clipboard

@Composable
fun ClipboardScreen(prefs: Prefs, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) {
        ConfirmDialog(
            "Clear clipboard history?",
            "Unpinned clips are deleted. Pinned clips are kept.",
            "Clear",
            icon = Icon.CLIPBOARD,
            onConfirm = {
                Shared.clipboard(ctx).clearUnpinned()
                Toast.makeText(ctx, "Unpinned clips cleared", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { confirmClear = false },
        )
    }
    ScreenFrame(
        "Everything you\n", "copied",
        subtitle = "Open it from the clipboard button above the keys. Pin a clip to keep it.",
        onBack = onBack,
    ) {
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            ToggleRow(
                "Keep clipboard history",
                "Copies marked sensitive (passwords) are never saved. Turning it off deletes the unpinned clips.",
                prefs.clipboardHistory,
            ) {
                prefs.clipboardHistory = it
                // Off means nothing copied stays on the phone; pinned clips were kept on purpose.
                if (!it) {
                    Shared.clipboard(ctx).clearUnpinned()
                    Toast.makeText(ctx, "Clipboard history off. Unpinned clips deleted.", Toast.LENGTH_SHORT).show()
                }
            }
            Rule()
            Title("Keep unpinned clips for", size = 15)
            Spacer(Modifier.height(8.dp))
            var hours by remember { mutableIntStateOf(prefs.clipRetentionHours) }
            Segmented(listOf(1 to "1 hour", 24 to "1 day", 168 to "7 days"), hours) { hours = it; prefs.clipRetentionHours = it }
            Spacer(Modifier.height(4.dp))
            Rule()
            ActionRow("Clear clipboard history", "Pinned clips are kept", danger = true) { confirmClear = true }
        }
    }
}

/** Removes every app's remembered language (Prefs keeps them as "lang_<package>"). */
private fun forgetAppLanguages(prefs: Prefs) {
    val keys = prefs.sp.all.keys.filter { it.startsWith("lang_") }
    if (keys.isNotEmpty()) prefs.sp.edit { keys.forEach { remove(it) } }
}

/** A short warning under a switch whose Android permission is missing, with a button to fix it. */
@Composable
private fun PermissionNote(text: String, action: String, onClick: () -> Unit) {
    val c = LocalSihela.current
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = c.warning, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        SmallPill(action, filled = true, onClick = onClick)
    }
}

// ---------------------------------------------------------------- guide

@Composable
fun GuideScreen(onBack: () -> Unit) {
    ScreenFrame(
        "Type how it ", "sounds",
        subtitle = "Use h for the softer letter (th = ත, dh = ද), a second h for the aspirated one (thh = ථ, dhh = ධ) and " +
            "capitals for the heavier one (N = ණ, D = ඪ, Sh = ෂ). Double the vowel for a long one (kaa = කා, nee = නේ, nii = නී). " +
            "Loose spelling still finds the right word.",
        onBack = onBack,
    ) {
        SectionLabel("Examples")
        Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
            listOf("kohomadha" to "කොහොමද", "hari nee" to "හරි නේ", "adee" to "අඩේ", "dhayanna" to "දයන්න", "gedhara" to "ගෙදර", "karayi" to "කරයි", "mee" to "මේ",
                "eeka" to "ඒක", "lassana" to "ලස්සන", "laxkaava" to "ලංකාව", "sthuuthiyi" to "ස්තූතියි")
                .forEach { (k, v) -> GuideRow(k, v) }
        }
        SectionLabel("Joined letters")
        Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
            Soft(
                "Yansaya and rakaransaya join by themselves: a y or r straight after a consonant joins it. " +
                    "Or hold a consonant key: its pop-up has every vowel form and the joined letters.",
                size = 13,
            )
            Spacer(Modifier.height(8.dp))
            listOf(
                "kya" to "Yansaya: y after a consonant", "vaakya" to null,
                "kra" to "Rakaransaya: r after a consonant", "prashnaya" to null, "graamaya" to null,
                "shrii" to "Shri: sh, r, then ii", "shrii laxkaa" to null,
                "ksha" to "k then sh makes ෂ", "pakshaya" to null,
                "kaxda" to "x is ං (anusvara)", "nnda" to "nnd / nndh: ඬ / ඳ", "mmba" to "mmb: ඹ", "nnga" to "nng: ඟ",
            ).forEach { (keys, note) ->
                GuideRow(keys, Singlish.toSinhala(keys))
                if (note != null) Soft(note, size = 12, modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(Modifier.height(6.dp))
            Soft("On the Wijesekara layout, ්‍ය is shift + ය and ්‍ර has its own key, typed after the letter.", size = 12)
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
