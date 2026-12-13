package lk.sihela.keyboard.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.Shared
import lk.sihela.keyboard.dict.Shortcuts
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.otp.OtpLog
import lk.sihela.keyboard.settings.ui.ConfirmDialog
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.IconBadge
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.PillButton
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.Title

/** What the keyboard keeps on the phone, what it never keeps, and the few things that go online. */
class PrivacyCounts(
    val savedWords: Int,
    val seenOnce: Int,
    val pairs: Int,
    val clips: Int,
    val pinnedClips: Int,
    val shortcuts: Int,
    val recentEmoji: Int,
    val otpLog: Int,
)

fun privacyCounts(ctx: android.content.Context, prefs: Prefs): PrivacyCounts {
    val words = listOf(Shared.userSinhala(ctx), Shared.userEnglish(ctx))
    val all = words.sumOf { it.snapshot().size }
    val saved = words.sumOf { it.savedWords().size }
    val clips = Shared.clipboard(ctx).all()
    return PrivacyCounts(
        savedWords = saved,
        seenOnce = all - saved,
        pairs = Shared.pairsSinhala(ctx).snapshot().size + Shared.pairsEnglish(ctx).snapshot().size,
        clips = clips.size,
        pinnedClips = clips.count { it.pinned },
        shortcuts = Shortcuts.parse(prefs.textShortcuts).size,
        recentEmoji = prefs.recentEmoji().size,
        otpLog = OtpLog.entries(ctx).size,
    )
}

@Composable
fun PrivacyScreen(prefs: Prefs, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var forgetting by remember { mutableStateOf(false) }
    val n = remember(version) { privacyCounts(ctx, prefs) }

    if (forgetting) {
        ConfirmDialog(
            "Forget what you typed?",
            "Deletes learned words, word pairs, clipboard history (pinned too), recent emoji and the OTP log. " +
                "Your settings and text shortcuts stay.",
            "Forget",
            icon = Icon.SHIELD,
            onConfirm = {
                listOf(Shared.userSinhala(ctx), Shared.userEnglish(ctx), Shared.pairsSinhala(ctx), Shared.pairsEnglish(ctx))
                    .forEach { it.clear() }
                val clip = Shared.clipboard(ctx)
                clip.all().forEach { clip.remove(it.id) }
                prefs.clearRecentEmoji()
                OtpLog.clear(ctx)
                forgetting = false
                version++
                Toast.makeText(ctx, "Forgotten", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { forgetting = false },
        )
    }

    ScreenFrame(
        "Your typing stays ", "here", ".",
        subtitle = "සිhela has no account, no ads and no analytics. It works with no internet; " +
            "the few things that can go online are listed below, each one your choice.",
        onBack = onBack,
    ) {
        SectionLabel("Kept on this phone")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            Stat("Learned words", "${n.savedWords} saved" + if (n.seenOnce > 0) " · ${n.seenOnce} typed once (not suggested yet)" else "")
            Stat("Word pairs", "${n.pairs}, for guessing your next word")
            Stat("Clipboard", "${n.clips} items" + if (n.pinnedClips > 0) ", ${n.pinnedClips} pinned" else "")
            Stat("Text shortcuts", "${n.shortcuts}")
            Stat("Recent emoji", "${n.recentEmoji}")
            Stat("OTP log", "${n.otpLog} entries · which app sent a code, never the digits")
            Spacer(Modifier.padding(top = 6.dp))
            Soft("All of it sits in the app's private storage. Only you can see it, in My words, Clipboard and OTP codes.", size = 13)
        }
        PillButton("Forget everything I typed", Modifier.fillMaxWidth()) { forgetting = true }

        SectionLabel("Never kept")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            Point(Icon.KEY, "Passwords", "Nothing typed in a password field is learned or suggested.")
            Point(Icon.SHIELD, "Private fields", "Incognito tabs and apps that ask not to be learned from get the same treatment. The space bar says Private.")
            Point(Icon.KEY, "Password manager logins", "The login chips are drawn by your password manager and filled by Android. සිhela never sees them.")
        }

        SectionLabel("When something leaves the phone")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            Point(
                Icon.FORWARD, "Update check",
                (if (prefs.autoUpdateCheck) "On" else "Off") + ". When you open the app, and about twice a day for the new-version notification, it asks GitHub for the latest version number. Nothing you typed is sent.",
            )
            Point(Icon.MIC, "Voice typing", "Only when you tap the mic. Your voice goes to the phone's speech service, often Google's.")
            Point(
                Icon.SPARKLE, "Writing tools",
                (if (!prefs.aiTools) "Off" else if (prefs.aiOnline) "On, online" else "On, on this phone") +
                    ". On this phone (Gemini Nano) your text isn't sent anywhere. In online mode, the text you run a tool on " +
                    "is sent to Google's Gemini with your own key; private fields always stay on the phone.",
            )
            Point(Icon.SAVE, "Backups", "Only when you make one, saved where you choose. You can lock it with a passphrase.")
        }
        Soft("Full details are in the privacy policy on GitHub.", size = 12)
    }
}

@Composable
private fun Stat(title: String, value: String) {
    val c = LocalSihela.current
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(title, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Soft(value, size = 13)
    }
}

@Composable
private fun Point(icon: Icon, title: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        IconBadge(icon, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Title(title, size = 15)
            Soft(text, size = 13)
        }
    }
}
