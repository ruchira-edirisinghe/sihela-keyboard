package lk.sihela.keyboard.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.settings.ui.Glass
import lk.sihela.keyboard.settings.ui.LineIcon
import lk.sihela.keyboard.settings.ui.LocalSihela
import lk.sihela.keyboard.settings.ui.Rule
import lk.sihela.keyboard.settings.ui.ScreenFrame
import lk.sihela.keyboard.settings.ui.SectionLabel
import lk.sihela.keyboard.settings.ui.SmallPill
import lk.sihela.keyboard.settings.ui.Soft

private class Faq(val question: String, val answer: String, val action: String? = null, val screen: String? = null)

private val TYPING = listOf(
    Faq(
        "How do I change the key sounds or their volume?",
        "Open Themes and keys and go to Sound and vibration. Turn on Sound on key press, then pick a sound (the phone's " +
            "own, click, soft, typewriter, mechanical or bubble) and set the volume. Each choice plays a sample. " +
            "Vibration strength is there too.",
        "Open sound settings", Screens.CUSTOMIZE,
    ),
    Faq(
        "How do I switch between Sinhala and English?",
        "Tap the EN | සිං switch at the top left of the keyboard. The highlighted side is the language you're typing. " +
            "Each app remembers its own language, so WhatsApp can stay in Sinhala while Gmail stays in English.",
    ),
    Faq(
        "How do I type a Sinhala letter?",
        "Type how it sounds: kohomadha becomes කොහොමද and hari nee becomes හරි නේ. Add h for the softer letter " +
            "(th = ත, dh = ද), a second h for the aspirated one (dhh = ධ) and a capital for the heavier one (N = ණ, D = ඪ). Double a vowel to make it long " +
            "(kaa = කා, nee = නේ, nii = නී). The small letter in the corner of each key shows what it types.",
        "Open the Singlish guide", Screens.GUIDE,
    ),
    Faq(
        "A word came out wrong. How do I fix it?",
        "While you type, suggestions appear above the keys. Tap the right one. Loose spelling still finds the word, " +
            "and the keyboard learns the words you use.",
    ),
    Faq(
        "How do I switch to another keyboard?",
        "Press and hold the EN | සිං switch. Android's keyboard list opens.",
    ),
    Faq(
        "How does swipe typing work, and how do I turn it off?",
        "Slide your finger from letter to letter without lifting it, then let go: the word goes in with a space. " +
            "In Sinhala mode, slide the Singlish letters (k-o-h-o-m-a-d-a for කොහොමද). If it picked the wrong word, tap the " +
            "right one above the keys; backspace deletes the whole word. To turn it off or on, open Typing: the Swipe typing " +
            "switch is at the top.",
        "Open typing settings", Screens.TYPING,
    ),
    Faq(
        "Autocorrect changed my word. How do I undo it?",
        "Press backspace straight away: your word comes back and won't be changed again. If the keyboard learned a " +
            "word you don't want (a typo, say), press and hold it above the keys to forget it. You can turn autocorrect, " +
            "next-word prediction, smart punctuation and sliding from delete on or off under Typing.",
        "Open typing settings", Screens.TYPING,
    ),
    Faq(
        "Can I type on the Wijesekara layout?",
        "Yes. Under Typing, pick Wijesekara for the Sinhala keyboard. Type the kombuva (ෙ) before its letter, as on a typewriter: " +
            "ෙ ක ා gives කො. Shift types the second letter shown in each key's corner; ඳ ඟ ඬ are on long press.",
        "Open typing settings", Screens.TYPING,
    ),
    Faq(
        "I type mn or ekk in English mode. Can I get Sinhala?",
        "Yes. Common Singlish shorthand (mn, ekk, dn, krnna, ow …) shows the Sinhala word (මං, එකක්, දැන්, කරන්න, ඔව්) " +
            "as a suggestion; tap it. To change a whole message, open the tools (the arrow at the top left) and tap the " +
            "globe: it turns the text in the box into Sinhala, or back into Singlish.",
        "Open the converter", Screens.CONVERT,
    ),
    Faq(
        "How do I get ශ්‍රී, ක්‍ෂ or a vowel form like කෙ?",
        "Press and hold a consonant key in Sinhala mode: a grid opens with all its vowel forms (ක කා කැ … ක්), the " +
            "yansaya (ක්‍ය) and rakaransaya (ක්‍ර) forms, and ශ්‍රී or ක්‍ෂ on their keys. Slide to one and let go. The " +
            "Singlish guide shows how to type joined letters too.",
        "Open the Singlish guide", Screens.GUIDE,
    ),
    Faq(
        "When does the keyboard save a new word?",
        "After you type it twice, or straight away if it's in the dictionary, so a one-off typo isn't learned. " +
            "See, edit and delete saved words in My words, or press and hold a suggestion to forget it.",
        "Open My words", Screens.MY_WORDS,
    ),
    Faq(
        "How do I find an emoji?",
        "In the emoji panel, tap the search button at the bottom and type in English, Singlish or Sinhala " +
            "(hinawa or හිනා finds 😂). While you type a message, a matching emoji also shows above the keys (love → ❤️).",
    ),
    Faq(
        "How do I make a text shortcut?",
        "Open Text shortcuts and add one, such as @addr for your address. Type @addr and tap the suggestion above the keys.",
        "Open text shortcuts", Screens.SHORTCUTS,
    ),
    Faq(
        "How do I move the cursor or select text?",
        "Slide your finger along the space bar to move the cursor. For more, open the tools and tap the cursor icon: " +
            "arrows, select, select all, copy, cut, paste, undo and redo.",
    ),
    Faq(
        "Can the keyboard float, or split on a tablet?",
        "Yes. In Themes and keys, under Floating and split, turn on Floating keyboard: drag the bar on top to move it, " +
            "and tap the arrows at its right to dock it. On tablets and unfolded foldables the letters split in two halves.",
        "Open Themes and keys", Screens.CUSTOMIZE,
    ),
    Faq(
        "Can I change the Sinhala font on the keys?",
        "Yes: Themes and keys › Sinhala letters. Pick Noto Sans Sinhala, Abhaya Libre or the phone's own font. " +
            "Iskoola Pota belongs to Microsoft and can't come with the app, but if you have the file (iskpota.ttf from a " +
            "Windows PC), choose Your font and pick it.",
        "Open Themes and keys", Screens.CUSTOMIZE,
    ),
    Faq(
        "How do I type by voice?",
        "Turn on Voice typing under Typing and allow the microphone. A mic button appears above the keys: tap it, pick " +
            "සිංහල or English and speak. It uses the phone's speech service (usually Google's), which may send your voice to Google.",
        "Open typing settings", Screens.TYPING,
    ),
)

private val CODES = listOf(
    Faq(
        "Where do OTP codes appear?",
        "In the bar above the keys, as a highlighted chip with a key icon, for 10 minutes. Tap it to type the code into the box you're in.",
    ),
    Faq(
        "Codes from SMS aren't showing.",
        "Check that SMS access is allowed in setup. If Android said \"Restricted setting\", allow restricted settings in App info first.",
        "Open setup", Screens.SETUP,
    ),
    Faq(
        "Codes from WhatsApp or email aren't showing.",
        "Android 15 and newer hide OTP notifications from apps it doesn't trust. The OTP screen explains how to unhide them. " +
            "Tapping \"Copy code\" on the notification always works.",
        "Open OTP codes", Screens.OTP,
    ),
)

private val OTHER = listOf(
    Faq(
        "How do I get Proton Pass (or another password manager) logins above the keys?",
        "On Android 11 or newer, set the password manager as Android's autofill service: Settings › Passwords & " +
            "accounts (on some phones Passwords, passkeys and autofill) › Autofill service › Proton Pass. Then turn " +
            "on its inline or keyboard suggestions option in the password manager's own settings. On a login screen " +
            "its logins show as chips in the keyboard's top bar; tap one to fill the username and password. The " +
            "password manager draws the chips and Android fills the field, so සිhela never sees your passwords. " +
            "Turn it off with Password manager suggestions in Typing; the password manager then shows its own drop-down.",
        "Open Typing", Screens.TYPING,
    ),
    Faq(
        "How do I change how the keyboard looks?",
        "Open Themes and keys here. From the keyboard, tap the gear button in its top bar to open the app, then tap " +
            "Themes and keys. You can pick a theme for light " +
            "and dark mode, an accent colour, key size and height, or your own photo.",
        "Open Themes and keys", Screens.CUSTOMIZE,
    ),
    Faq(
        "Can I make the keys rounder, see-through or glass?",
        "Yes. In Themes and keys, the Keys section sets key roundness, space between keys, space under the top bar " +
            "and key outlines. Glass and transparency lets the background show through the keys: Key transparency " +
            "for plain see-through keys, Glass effect for frosted keys that blur what is behind them. Glass looks best " +
            "with a background photo or a theme with glows. The preview at the top shows each change as you make it.",
        "Open Themes and keys", Screens.CUSTOMIZE,
    ),
    Faq(
        "Can I move the EN | සිං switch to the right?",
        "Yes. In Top bar, under Language switch, choose Right. The switch then sits next to the hide arrow, and " +
            "emoji moves to the left end of the bar.",
        "Open Top bar", Screens.TOP_BAR,
    ),
    Faq(
        "How do I choose the top bar buttons?",
        "Open Top bar and turn each button on or off: emoji, writing tools, voice typing, the Singlish ⇄ සිංහල " +
            "converter, text editing, clipboard and settings. The converter and text editing are off at first. You can " +
            "also hide the paste chip, emoji suggestions and password manager suggestions there. Fewer buttons leave " +
            "more room for word suggestions.",
        "Open Top bar", Screens.TOP_BAR,
    ),
    Faq(
        "Can I get Samsung or Apple emoji?",
        "On a Samsung phone, \"Phone default\" already shows Samsung's emoji. Apple's emoji can't be included in the app " +
            "because Apple doesn't allow it, but you can load an emoji font file you have under Emoji style. You can also " +
            "pick Twemoji or Noto. The style only changes the keyboard: the people you message see their own phone's emoji.",
        "Open Emoji style", Screens.CUSTOMIZE,
    ),
    Faq(
        "Where is what I copied?",
        "Tap the clipboard button in the keyboard's top bar. Pin a clip to keep it. Something you just copied also shows as a paste chip.",
    ),
    Faq(
        "How do I rewrite, proofread or summarise?",
        "Turn on Writing tools, then tap ✨ above the keys. Rewrite shows every tone at once: tap the one you want, then " +
            "Replace or Copy. On this phone they use the built-in AI (Gemini Nano) on supported phones such as the Galaxy " +
            "S25 and Pixel 9 series, in English only. Online mode works on any phone and also handles Sinhala and Singlish.",
        "Open writing tools", Screens.WRITING,
    ),
    Faq(
        "How do I use the online writing tools?",
        "Get a free Gemini API key at aistudio.google.com/apikey (sign in, tap Create API key, copy it). In Writing tools, " +
            "tap Gemini API key, paste it and choose Online. The key is stored encrypted on this phone and never in backups. " +
            "The text you run a tool on is sent to Google, which may use it on the free tier, so keep private messages on " +
            "the on-device AI. The free key has a daily limit; Rewrite uses one request for all six tones.",
        "Open writing tools", Screens.WRITING,
    ),
    Faq(
        "Is what I type private?",
        "Yes. Words you type and learned words stay on this phone. OTP codes are kept in memory only. The app goes online " +
            "only to check GitHub for updates, which you can switch off. If you turn on the writing tools, your text is " +
            "processed on the phone, but Google's ML Kit sends Google basic usage diagnostics (never the text). Only if " +
            "you choose online mode is the text you run a tool on sent to Google's Gemini. " +
            "Voice typing, if you turn it on, uses the phone's speech service, which may send your voice to Google. " +
            "In password fields and incognito tabs nothing is learned, and the space bar says Private. " +
            "Android shows a standard warning for every keyboard that isn't built in.",
        "Open Privacy", Screens.PRIVACY,
    ),
    Faq(
        "How do I move to a new phone?",
        "Open Backup and restore, save a backup file (to Google Drive, for example), then restore it in සිhela on the new phone. " +
            "It brings your settings, text shortcuts and the words the keyboard learned. Lock it with a passphrase so " +
            "nobody else can read it; you'll need the passphrase to restore it.",
        "Open backup", Screens.BACKUP,
    ),
    Faq(
        "How do I get updates?",
        "සිhela checks for a new version each time you open the app and shows a card on the home screen, and a " +
            "notification tells you when one is out. After an update, it shows what's new. You can also check by hand.",
        "Open updates", Screens.UPDATES,
    ),
)

@Composable
fun HelpScreen(onBack: () -> Unit, open: (String) -> Unit) {
    ScreenFrame("How can we ", "help", "?", subtitle = "Tap a question to see the answer.", onBack = onBack) {
        SectionLabel("Typing")
        FaqGroup(TYPING, open)
        SectionLabel("OTP codes")
        FaqGroup(CODES, open)
        SectionLabel("Everything else")
        FaqGroup(OTHER, open)
    }
}

@Composable
private fun FaqGroup(items: List<Faq>, open: (String) -> Unit) {
    Glass(Modifier.fillMaxWidth(), padding = 8.dp) {
        items.forEachIndexed { i, faq ->
            if (i > 0) Rule()
            FaqItem(faq, open)
        }
    }
}

@Composable
private fun FaqItem(faq: Faq, open: (String) -> Unit) {
    val c = LocalSihela.current
    var expanded by rememberSaveable(faq.question) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).clip(RoundedCornerShape(14.dp)).clickable { expanded = !expanded }
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(faq.question, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            LineIcon(Icon.FORWARD, Modifier.size(18.dp).rotate(if (expanded) 90f else 0f), c.textSoft)
        }
        if (expanded) {
            Column(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 12.dp)) {
                Soft(faq.answer, size = 14)
                if (faq.action != null && faq.screen != null) {
                    Spacer(Modifier.height(10.dp))
                    SmallPill(faq.action, filled = true) { open(faq.screen) }
                }
            }
        }
    }
}
