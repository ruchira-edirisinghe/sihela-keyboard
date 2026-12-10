package lk.sihela.keyboard.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import lk.sihela.keyboard.R
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.ime.KeyboardStyle
import lk.sihela.keyboard.ime.KeyboardTheme
import lk.sihela.keyboard.settings.ui.AccentHeadline
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.IconBadge
import lk.sihela.keyboard.settings.ui.KeyboardPreview
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.PageDots
import lk.sihela.keyboard.settings.ui.PillButton
import lk.sihela.keyboard.settings.ui.Soft
import lk.sihela.keyboard.settings.ui.TextLink
import lk.sihela.keyboard.settings.ui.ThemeTile
import lk.sihela.keyboard.settings.ui.Title

/** Three intro pages in the style of the design: art on top, headline, text, pill button, skip. */
@Composable
fun Onboarding(onDone: () -> Unit) {
    val pager = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when (page) {
                        0 -> Image(painterResource(R.drawable.sihela_logo), "සිhela logo", Modifier.fillMaxWidth(0.8f).aspectRatio(560f / 566f))
                        1 -> OtpArt()
                        else -> ThemesArt()
                    }
                }
                when (page) {
                    0 -> Intro("Your Sinhala keyboard\nfor ", "everything", "Type Singlish and get සිංහල as you go. The EN | සිං switch at the top flips to English.")
                    1 -> Intro("OTP codes, right\nwhere you ", "type", "Codes from SMS, WhatsApp and email appear at the top of the keyboard. One tap types them in.")
                    else -> Intro("Make the keyboard\ntruly ", "yours", "Glass themes, colours, key shapes, your own photo and a one-handed mode.")
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        PillButton(
            if (pager.currentPage == 2) "Get started" else "Continue",
            Modifier.fillMaxWidth(),
        ) {
            if (pager.currentPage == 2) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
        }
        TextLink(if (pager.currentPage == 2) "Set up later" else "Skip for now", Modifier.align(Alignment.CenterHorizontally)) { onDone() }
    }
}

@Composable
private fun Intro(before: String, accent: String, body: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PageDotsFor(before)
        Spacer(Modifier.height(18.dp))
        AccentHeadline(before, accent, align = TextAlign.Center, size = 31)
        Spacer(Modifier.height(12.dp))
        Soft(body, align = TextAlign.Center, size = 15, modifier = Modifier.padding(horizontal = 8.dp))
    }
}

@Composable
private fun PageDotsFor(before: String) {
    val page = when {
        before.startsWith("Your") -> 0
        before.startsWith("OTP") -> 1
        else -> 2
    }
    PageDots(3, page)
}

/** Floating glass cards with codes, like the design's "Humanize Reply" cards. */
@Composable
private fun OtpArt() {
    val c = LocalSihela.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OtpCard("WhatsApp", "Your code is 482913", "482913", Modifier.padding(end = 34.dp).rotate(-2f))
        OtpCard("Bank SMS", "OTP 7781 for your transaction", "7781", Modifier.padding(start = 34.dp).rotate(1.5f))
        OtpCard("Gmail", "Use 530118 to sign in", "530118", Modifier.padding(end = 18.dp).rotate(-1f))
        Text("Codes stay on this phone", color = c.textSoft, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun OtpCard(app: String, text: String, code: String, modifier: Modifier) {
    val c = LocalSihela.current
    Glass(modifier.fillMaxWidth(), strong = true, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icon.KEY, 38.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Title(app, size = 15)
                Soft(text, size = 12)
            }
            Text(
                code, color = c.onCta, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                modifier = Modifier.padding(start = 6.dp)
                    .background(c.cta, RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun ThemesArt() {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        KeyboardPreview(KeyboardStyle(KeyboardTheme.FROST), 0.78f, showOtp = false)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(KeyboardTheme.MIDNIGHT, KeyboardTheme.NEON, KeyboardTheme.SUNSET, KeyboardTheme.OCEAN).forEachIndexed { i, t ->
                ThemeTile(t, false, null, Modifier.weight(1f).offset(y = if (i % 2 == 0) 0.dp else 10.dp))
            }
        }
    }
}
