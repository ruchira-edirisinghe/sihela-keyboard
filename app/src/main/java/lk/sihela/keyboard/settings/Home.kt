package lk.sihela.keyboard.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.R
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.ime.KeyboardStyle
import lk.sihela.keyboard.ime.KeyboardTheme
import lk.sihela.keyboard.settings.ui.AccentHeadline
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.KeyboardPreview
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.NavRow
import lk.sihela.keyboard.settings.ui.PillButton
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.SmallPill
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.Title

@Composable
fun HomeScreen(prefs: Prefs, tick: Int, open: (String) -> Unit) {
    val ctx = LocalContext.current
    val c = LocalSihela.current
    val steps = remember(tick) {
        listOf(
            SetupState.keyboardEnabled(ctx),
            SetupState.keyboardSelected(ctx),
            SetupState.smsAllowed(ctx),
            SetupState.notificationAccess(ctx),
        )
    }
    val done = steps.count { it }
    val style = remember(tick) { KeyboardStyle.load(ctx, prefs) }
    val theme = style.theme

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.sihela_logo), null, Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(10.dp))
            Text("සිhela", color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            StatusPill(done == steps.size)
        }

        AccentHeadline("Type Sinhala the way\nit ", "sounds", align = androidx.compose.ui.text.style.TextAlign.Start, size = 30)
        Soft("Singlish in, සිංහල out. OTP codes, emoji and your clipboard live in the bar above the keys.")

        Glass(Modifier.fillMaxWidth(), strong = true, padding = 12.dp) {
            KeyboardPreview(style, prefs.heightScale.coerceAtMost(1f), showOtp = true)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Title(theme.name, size = 15)
                    Soft(if (KeyboardStyle.isNight(ctx)) "Your dark keyboard" else "Your light keyboard", size = 12)
                }
                SmallPill("Customize", filled = true) { open(Screens.CUSTOMIZE) }
            }
        }

        if (done < steps.size) {
            Glass(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Title("Finish setting up")
                        Soft("$done of ${steps.size} steps done", size = 13)
                    }
                    Text("${done * 100 / steps.size}%", color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.forEach { ok ->
                        Box(
                            Modifier.weight(1f).height(8.dp).clip(CircleShape)
                                .background(if (ok) c.cta else c.textSoft.copy(alpha = 0.22f))
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                PillButton("Continue setup", Modifier.fillMaxWidth()) { open(Screens.SETUP) }
            }
        }

        SectionLabel("Settings")
        Glass(Modifier.fillMaxWidth(), padding = 10.dp) {
            NavRow(Icon.KEYBOARD, "Setup", "Turn on the keyboard and allow OTP codes", "$done/${steps.size}") { open(Screens.SETUP) }
            NavRow(Icon.PALETTE, "Themes and keys", "${KeyboardTheme.ALL.size} glass themes, shapes, photo, one-handed") { open(Screens.CUSTOMIZE) }
            NavRow(Icon.KEY, "OTP codes", "SMS, WhatsApp, email and apps") { open(Screens.OTP) }
            NavRow(Icon.TEXT, "Typing", "Language, suggestions, learning") { open(Screens.TYPING) }
            NavRow(Icon.CLIPBOARD, "Clipboard", "History, pins and how long to keep clips") { open(Screens.CLIPBOARD) }
            NavRow(Icon.BOOK, "Singlish guide", "Which keys make which letters") { open(Screens.GUIDE) }
        }

        SectionLabel("Try it")
        TryField()

        Soft(
            "Everything stays on this phone. The app has no internet permission.",
            size = 12, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp),
            align = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun StatusPill(ready: Boolean) {
    val c = LocalSihela.current
    Row(
        Modifier.clip(CircleShape).background(c.glassStrong).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (ready) c.success else c.warning))
        Spacer(Modifier.width(7.dp))
        Text(if (ready) "Ready" else "Setup needed", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A glass text box to try the keyboard in. */
@Composable
fun TryField() {
    val c = LocalSihela.current
    var text by remember { mutableStateOf("") }
    Glass(Modifier.fillMaxWidth(), strong = true, padding = 16.dp) {
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(color = c.text, fontSize = 17.sp, lineHeight = 26.sp),
            cursorBrush = SolidColor(c.text),
            minLines = 3,
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) Text("Type here, e.g. kohomadha machan", color = c.textSoft, fontSize = 17.sp)
                    inner()
                }
            },
        )
    }
}
