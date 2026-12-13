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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalContext
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.translit.Singlish
import lk.sihela.keyboard.settings.ui.GlassField
import lk.sihela.keyboard.settings.ui.SmallPill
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

/** Practice words for the Singlish page: what to type, and the Sinhala it makes. */
object Practice {
    val WORDS = listOf("kohomadha" to "කොහොමද", "mama" to "මම", "sthuthiyi" to "ස්තුතියි")
    val CHEATS = listOf(
        "a" to "අ", "aa" to "ආ", "i" to "ඉ", "u" to "උ", "e" to "එ", "o" to "ඔ",
        "ka" to "ක", "kaa" to "කා", "ki" to "කි", "th" to "ත්", "dh" to "ද්", "sh" to "ශ්",
    )
}

private const val PAGES = 5

/**
 * Intro pages in the style of the design: art on top, headline, text, pill button, skip.
 * One page teaches Singlish with a little practice, and the last asks what to call the user.
 * Skipping jumps to that name page, so every new user is asked; Get started needs a name.
 */
@Composable
fun Onboarding(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var name by remember { mutableStateOf(prefs.userName) }
    val pager = rememberPagerState { PAGES }
    val scope = rememberCoroutineScope()
    val finish = {
        prefs.userName = name
        prefs.nameAsked = true
        onDone()
    }
    val last = pager.currentPage == PAGES - 1
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when (page) {
                        0 -> Image(painterResource(R.drawable.sihela_logo), "සිhela logo", Modifier.fillMaxWidth(0.8f).aspectRatio(560f / 566f))
                        1 -> SinglishArt()
                        2 -> OtpArt()
                        3 -> ThemesArt()
                        else -> NameArt(name) { name = it }
                    }
                }
                when (page) {
                    0 -> Intro(page, "Your Sinhala keyboard\nfor ", "everything", "Type Singlish and get සිංහල as you go. The EN | සිං switch at the top flips to English.")
                    1 -> Intro(page, "Type it the way\nit ", "sounds", "Try a word above. Add h for the softer sound: th → ත, dh → ද. The Singlish guide in settings has the rest.")
                    2 -> Intro(page, "OTP codes, right\nwhere you ", "type", "Codes from SMS, WhatsApp and email appear at the top of the keyboard. One tap types them in.")
                    3 -> Intro(page, "Make the keyboard\ntruly ", "yours", "Glass themes, colours, key shapes, your own photo and a one-handed mode.")
                    else -> Intro(page, "What should we\n", "call you?", "So සිhela can greet you. Your name stays on this phone; you can change it any time in settings.")
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        PillButton(if (last) "Get started" else "Continue", Modifier.fillMaxWidth(), enabled = !last || name.isNotBlank()) {
            if (last) finish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
        }
        if (last) {
            // Keeps the button where it was, without a way past the name.
            Box(Modifier.height(48.dp).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
                Soft(if (name.isBlank()) "Type your name to continue" else "You can change it later in settings", size = 13)
            }
        } else {
            TextLink("Skip to your name", Modifier.align(Alignment.CenterHorizontally)) {
                scope.launch { pager.animateScrollToPage(PAGES - 1) }
            }
        }
    }
}

@Composable
private fun Intro(page: Int, before: String, accent: String, body: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PageDots(PAGES, page)
        Spacer(Modifier.height(18.dp))
        AccentHeadline(before, accent, align = TextAlign.Center, size = 31)
        Spacer(Modifier.height(12.dp))
        Soft(body, align = TextAlign.Center, size = 15, modifier = Modifier.padding(horizontal = 8.dp))
    }
}

/** A cheat-sheet of sounds, and practice: type the Singlish for a word and see it turn Sinhala. */
@Composable
private fun SinglishArt() {
    val c = LocalSihela.current
    var index by remember { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf("") }
    val (hint, target) = Practice.WORDS[index]
    val result = Singlish.toSinhala(typed.trim().lowercase())
    val right = result == target
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Glass(Modifier.fillMaxWidth(), padding = 12.dp) {
            Practice.CHEATS.chunked(6).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { (latin, si) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(si, color = c.text, fontSize = 20.sp)
                            Text(latin, color = c.textSoft, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        Glass(Modifier.fillMaxWidth(), strong = true, padding = 14.dp) {
            Text("Make $target", color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            GlassField(typed, { typed = it }, "Type it in English letters")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    result.ifEmpty { " " }, color = if (right) c.success else c.text, fontSize = 22.sp,
                    modifier = Modifier.weight(1f),
                )
                when {
                    right -> SmallPill(if (index < Practice.WORDS.size - 1) "Next word" else "Again", filled = true) {
                        index = (index + 1) % Practice.WORDS.size
                        typed = ""
                    }
                    typed.isNotBlank() -> TextLink("Show me") { typed = hint }
                }
            }
            if (right) Soft("That's it!", size = 13)
        }
    }
}

@Composable
private fun NameArt(name: String, onChange: (String) -> Unit) {
    val c = LocalSihela.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (name.isBlank()) "ආයුබෝවන්!" else "ආයුබෝවන්, ${name.trim()}!",
            color = c.text, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        GlassField(name, { onChange(it.take(40)) }, "Your name", Modifier.fillMaxWidth())
    }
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
