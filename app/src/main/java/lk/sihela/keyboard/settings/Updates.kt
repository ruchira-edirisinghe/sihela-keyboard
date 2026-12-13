package lk.sihela.keyboard.settings

import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.R
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.IconBadge
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.NavRow
import lk.sihela.keyboard.settings.ui.PillButton
import lk.sihela.keyboard.settings.ui.Rule
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.SmallPill
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.TextLink
import lk.sihela.keyboard.settings.ui.Title
import lk.sihela.keyboard.settings.ui.ToggleRow
import lk.sihela.keyboard.update.UpdateNotifier
import lk.sihela.keyboard.update.Updater
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import lk.sihela.keyboard.update.Updater.State

@Composable
fun UpdatesScreen(prefs: Prefs, tick: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) android.widget.Toast.makeText(ctx, "Notifications are off for සිhela in Android settings", android.widget.Toast.LENGTH_LONG).show()
    }
    val c = LocalSihela.current
    val state = Updater.state
    val version = remember { Updater.currentVersion(ctx) }
    val canInstall = remember(tick, state) { Updater.canInstall(ctx) }
    fun openUrl(url: String) = runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    ScreenFrame("Updates and ", "about", onBack = onBack) {
        Glass(Modifier.fillMaxWidth(), strong = true, padding = 18.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.sihela_logo), null, Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Title("සිhela", size = 18)
                    Soft("Version $version", size = 13)
                }
            }
            Spacer(Modifier.height(16.dp))
            when (state) {
                State.Idle -> {
                    Soft(lastChecked(prefs), size = 13)
                    Spacer(Modifier.height(12.dp))
                    PillButton("Check for updates", Modifier.fillMaxWidth()) { Updater.check(ctx) }
                }
                State.Checking -> {
                    Title("Checking for updates…", size = 15)
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape), color = c.cta, trackColor = c.textSoft.copy(alpha = 0.2f))
                }
                is State.UpToDate -> {
                    Title("You have the latest version", size = 15)
                    Soft(lastChecked(prefs), size = 13)
                    Spacer(Modifier.height(12.dp))
                    PillButton("Check again", Modifier.fillMaxWidth()) { Updater.check(ctx) }
                }
                is State.Available -> {
                    Title("Version ${state.release.version} is ready", size = 15)
                    Soft(sizeLine(ctx, state.release), size = 13)
                    Spacer(Modifier.height(12.dp))
                    PillButton("Download and install", Modifier.fillMaxWidth()) { Updater.download(ctx, state.release) }
                    TextLink("Not now", Modifier.align(Alignment.CenterHorizontally)) { Updater.dismiss() }
                }
                is State.Downloading -> {
                    Title("Downloading ${state.release.version}…  ${(state.progress * 100).toInt()}%", size = 15)
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.fillMaxWidth().clip(CircleShape),
                        color = c.cta, trackColor = c.textSoft.copy(alpha = 0.2f),
                    )
                }
                is State.ReadyToInstall -> {
                    if (canInstall) {
                        Title("Ready to install ${state.release.version}", size = 15)
                        Soft(state.note ?: "Android will ask you to confirm. Your settings and learned words are kept.", size = 13)
                        Spacer(Modifier.height(12.dp))
                        PillButton("Install update", Modifier.fillMaxWidth()) { Updater.installReady(ctx) }
                    } else {
                        Title("One more step", size = 15)
                        Soft(
                            "Android needs your OK before සිhela can install its own updates. Turn on " +
                                "\"Allow from this source\" (on Samsung: \"Allow permission\"), then come back here and the update installs.",
                            size = 13,
                        )
                        Spacer(Modifier.height(12.dp))
                        PillButton("Open the setting", Modifier.fillMaxWidth()) { Updater.openInstallPermission(ctx) }
                    }
                }
                is State.Installing -> {
                    Title("Installing…", size = 15)
                    Soft("Confirm on Android's screen. The app restarts when it's done.", size = 13)
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape), color = c.cta, trackColor = c.textSoft.copy(alpha = 0.2f))
                }
                is State.Failed -> {
                    Text(state.message, color = c.warning, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp)
                    Spacer(Modifier.height(12.dp))
                    val release = state.release
                    PillButton("Try again", Modifier.fillMaxWidth()) {
                        when {
                            state.file != null -> Updater.installReady(ctx)
                            release != null -> Updater.download(ctx, release)
                            else -> Updater.check(ctx)
                        }
                    }
                    TextLink("Open the release page", Modifier.align(Alignment.CenterHorizontally)) {
                        openUrl(release?.pageUrl ?: Updater.RELEASES_PAGE)
                    }
                }
            }
        }

        val installed = remember { lk.sihela.keyboard.update.WhatsNew.forVersion(Updater.currentVersion(ctx)) }
        if (installed != null) {
            SectionLabel("New in this version (${installed.version})")
            Glass(Modifier.fillMaxWidth(), padding = 16.dp) { WhatsNewList(installed) }
        }

        val release = Updater.available
        if (release != null && release.notes.isNotBlank()) {
            SectionLabel("What's new in ${release.version}")
            Glass(Modifier.fillMaxWidth(), padding = 16.dp) {
                Text(release.notes, color = c.text, fontSize = 14.sp, lineHeight = 21.sp)
            }
        }

        SectionLabel("Settings")
        Glass(Modifier.fillMaxWidth(), padding = 14.dp) {
            ToggleRow(
                "Check for new versions",
                "Looks on GitHub each time you open සිhela, and about twice a day for the notification below",
                prefs.autoUpdateCheck,
            ) { prefs.autoUpdateCheck = it; UpdateNotifier.schedule(ctx) }
            ToggleRow(
                "Tell me when there's a new version",
                "A notification when a new version is out",
                prefs.updateNotifications,
            ) {
                prefs.updateNotifications = it
                UpdateNotifier.schedule(ctx)
                if (it && Build.VERSION.SDK_INT >= 33 && !UpdateNotifier.allowed(ctx)) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            Rule()
            Soft(
                "Checking only asks GitHub for the latest version number. Nothing about you or what you type is sent. " +
                    "The keyboard itself never goes online.",
                size = 12,
            )
        }

        SectionLabel("Links")
        Glass(Modifier.fillMaxWidth(), padding = 10.dp) {
            NavRow(Icon.BOOK, "All releases", "Every version with its notes, on GitHub") { openUrl(Updater.RELEASES_PAGE) }
            NavRow(Icon.TEXT, "Source code", "github.com/${Updater.REPO}") { openUrl("https://github.com/${Updater.REPO}") }
            NavRow(Icon.BOOK, "Free and open source", "GNU GPL v3.0 licence, terms and third-party notices") {
                openUrl("https://github.com/${Updater.REPO}/blob/master/LICENSE")
            }
            NavRow(Icon.KEY, "Privacy policy", "What stays on the phone, and the few things that don't") {
                openUrl("https://github.com/${Updater.REPO}/blob/master/PRIVACY.md")
            }
            NavRow(Icon.GLOBE, "Made by Ruchira Edirisinghe", "ruchiraedirisinghe.vercel.app") { openUrl(PORTFOLIO) }
        }
    }
}

/** The developer's portfolio, linked from Updates and about. */
private const val PORTFOLIO = "https://ruchiraedirisinghe.vercel.app/"

private fun lastChecked(prefs: Prefs): String {
    val t = prefs.lastUpdateCheck
    if (t == 0L) return "Not checked yet."
    return "Last checked " + DateUtils.getRelativeTimeSpanString(t, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS) + "."
}

private fun sizeLine(ctx: android.content.Context, r: Updater.Release): String =
    if (r.apkSize > 0) "Download size ${Formatter.formatShortFileSize(ctx, r.apkSize)}. Your settings are kept."
    else "Your settings are kept."

/** The card on the home screen when a new version is out. */
@Composable
fun UpdateBanner(onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val release = Updater.available ?: return
    val state = Updater.state
    Glass(Modifier.fillMaxWidth(), strong = true, padding = 16.dp, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icon.FORWARD, 42.dp)
            Column(Modifier.weight(1f)) {
                Title("Update available", size = 15)
                Soft(
                    when (state) {
                        is State.Downloading -> "Downloading ${release.version}… ${(state.progress * 100).toInt()}%"
                        is State.ReadyToInstall -> "Version ${release.version} is downloaded"
                        is State.Failed -> "Version ${release.version} · the last try didn't finish"
                        else -> "Version ${release.version} is ready to download"
                    },
                    size = 13,
                )
            }
            SmallPill(if (state is State.ReadyToInstall) "Install" else "Update", filled = true) {
                when {
                    state is State.Available -> Updater.download(ctx, release)
                    state is State.ReadyToInstall -> Updater.installReady(ctx)
                    state is State.Failed && state.file != null -> Updater.installReady(ctx)
                    state is State.Failed -> Updater.download(ctx, release)
                }
                onOpen()
            }
        }
    }
}
