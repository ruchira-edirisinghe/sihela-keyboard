package lk.sihela.keyboard.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.LineIcon
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.PillButton
import lk.sihela.keyboard.settings.ui.Rule
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.SmallPill
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.TextLink
import lk.sihela.keyboard.settings.ui.Title

/** One setup step, in plain words: what to do, why, and the button that does it. */
class SetupStep(
    val number: Int,
    val title: String,
    val why: String,
    val action: String,
    val done: Boolean,
    val optional: Boolean,
    val run: () -> Unit,
)

/** The four setup steps and where the user is. The two OTP steps can be skipped. */
class SetupProgress(
    val steps: List<SetupStep>,
    val otpSkipped: Boolean,
    /** Android refused SMS or notification access: show the "restricted setting" help. */
    val needsRestrictedHelp: Boolean,
    /** Android won't ask for SMS access again: only App info can allow it. */
    val smsBlocked: Boolean,
    val skipOtp: () -> Unit,
    val resumeOtp: () -> Unit,
) {
    val keyboardReady get() = steps[0].done && steps[1].done
    /** A step can be started once every required step before it is done (optional steps any time). */
    fun canStart(step: SetupStep): Boolean =
        step.optional || steps.takeWhile { it !== step }.all { it.done || it.optional }
    /** The step to do now, or null when setup is finished (or only skipped steps remain). */
    val next: SetupStep? get() = steps.firstOrNull { !it.done && !(it.optional && otpSkipped) }
    val doneCount get() = steps.count { it.done }
    val complete get() = next == null
}

@Composable
fun rememberSetup(tick: Int, prefs: Prefs): SetupProgress {
    val ctx = LocalContext.current
    // Reading tick re-checks everything when the app comes back from system settings.
    val enabled = remember(tick) { SetupState.keyboardEnabled(ctx) }
    val selected = remember(tick) { SetupState.keyboardSelected(ctx) }
    var sms by remember(tick) { mutableStateOf(SetupState.smsAllowed(ctx)) }
    val notif = remember(tick) { SetupState.notificationAccess(ctx) }
    var smsDenied by remember { mutableStateOf(false) }
    var smsBlocked by remember { mutableStateOf(false) }
    var askedNotif by remember { mutableStateOf(false) }
    var skipped by remember { mutableStateOf(prefs.otpSetupSkipped) }
    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        sms = ok
        smsDenied = !ok
        smsBlocked = !ok && SetupState.smsBlocked(ctx)
    }
    val steps = listOf(
        SetupStep(
            1, "Turn on සිhela",
            "Android keeps a list of keyboards. Find සිhela there and switch it on. Android shows the same " +
                "warning for every keyboard that isn't built in.",
            "Open keyboard list", enabled, false,
        ) { SetupState.openKeyboardSettings(ctx) },
        SetupStep(
            2, "Make it your keyboard",
            "Pick සිhela in the list that pops up, so it opens whenever you type.",
            "Choose keyboard", selected, false,
        ) { SetupState.showKeyboardPicker(ctx) },
        SetupStep(
            3, "Show codes from SMS",
            "When a code arrives by text message, it appears above the keys so you can type it with one tap. " +
                "Messages stay on your phone.",
            "Allow SMS", sms, true,
        ) { smsLauncher.launch(Manifest.permission.RECEIVE_SMS) },
        SetupStep(
            4, "Show codes from WhatsApp and email",
            "Notification access lets the keyboard spot codes in notifications from WhatsApp, Gmail, banks and other apps.",
            "Allow access", notif, true,
        ) { askedNotif = true; SetupState.openNotificationAccess(ctx) },
    )
    return SetupProgress(
        steps = steps,
        otpSkipped = skipped,
        needsRestrictedHelp = (smsDenied && !sms) || (askedNotif && !notif),
        smsBlocked = smsBlocked && !sms,
        skipOtp = { skipped = true; prefs.otpSetupSkipped = true },
        resumeOtp = { skipped = false; prefs.otpSetupSkipped = false },
    )
}

// ---------------------------------------------------------------- setup screen

@Composable
fun SetupScreen(prefs: Prefs, tick: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val setup = rememberSetup(tick, prefs)
    val next = setup.next

    ScreenFrame(
        if (setup.complete) "You're all " else "Set up in a\n", if (setup.complete) "set" else "minute",
        subtitle = if (setup.complete) "Open any app and start typing. Tap සිං | EN at the top left of the keyboard to switch language."
        else "Two steps to start typing, two optional ones for OTP codes.",
        onBack = onBack,
    ) {
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            setup.steps.forEachIndexed { i, step ->
                if (i > 0) Rule()
                if (i == 2) {
                    Text(
                        "OPTIONAL · OTP CODES", color = LocalSihela.current.textSoft, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                StepItem(
                    step, current = step === next, skipped = step.optional && setup.otpSkipped && !step.done,
                    canStart = setup.canStart(step),
                )
            }
        }
        if (next != null && next.optional) {
            TextLink("Skip OTP codes for now", Modifier.align(Alignment.CenterHorizontally)) { setup.skipOtp() }
        } else if (setup.otpSkipped && setup.steps.any { it.optional && !it.done }) {
            TextLink("Set up OTP codes", Modifier.align(Alignment.CenterHorizontally)) { setup.resumeOtp() }
        }
        if (setup.needsRestrictedHelp) RestrictedHelp(setup.smsBlocked)
        if (setup.keyboardReady) {
            SectionLabel("Try it")
            TryField()
        }
    }
}

@Composable
private fun StepItem(step: SetupStep, current: Boolean, skipped: Boolean, canStart: Boolean) {
    val c = LocalSihela.current
    Column(Modifier.fillMaxWidth().animateContentSize().alpha(if (!step.done && !current) 0.6f else 1f)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).clip(CircleShape)
                    .background(if (step.done) c.cta else c.glassStrong)
                    .border(BorderStroke(if (current) 2.dp else 1.dp, if (current || step.done) c.cta else c.rim), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (step.done) LineIcon(Icon.CHECK, Modifier.size(18.dp), c.onCta)
                else Text("${step.number}", color = c.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Title(step.title, size = 15)
                Soft(
                    when {
                        step.done -> "Done"
                        skipped -> "Skipped"
                        current -> "Do this now"
                        else -> "Next"
                    },
                    size = 12,
                )
            }
            if (!current && !step.done && !skipped && canStart) {
                SmallPill(step.action, onClick = step.run)
            } else if (step.done && step.number <= 2) {
                SmallPill("Change", onClick = step.run)
            }
        }
        if (current) {
            Soft(step.why, size = 13, modifier = Modifier.padding(start = 46.dp, top = 2.dp, bottom = 10.dp))
            PillButton(step.action, Modifier.fillMaxWidth().padding(start = 46.dp), onClick = step.run)
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
fun RestrictedHelp(smsBlocked: Boolean = false) {
    val ctx = LocalContext.current
    Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
        if (smsBlocked) {
            Title("Android won't ask for SMS again", size = 15)
            Spacer(Modifier.height(6.dp))
            Soft(
                "You can still allow it yourself: open App info, then Permissions, then SMS, and choose Allow. " +
                    "If Android says \"Restricted setting\", first tap ⋮ at the top right of App info and choose " +
                    "\"Allow restricted settings\".",
                size = 13,
            )
        } else {
            Title("Android says \"Restricted setting\"?", size = 15)
            Spacer(Modifier.height(6.dp))
            Soft(
                "Android blocks these permissions for apps installed from a file. To allow them: open App info, " +
                    "tap ⋮ at the top right, choose \"Allow restricted settings\", then come back and try again.",
                size = 13,
            )
        }
        Spacer(Modifier.height(10.dp))
        SmallPill("Open App info", filled = true) { SetupState.openAppInfo(ctx) }
    }
}
