package lk.sihela.keyboard.update

import android.content.Context
import lk.sihela.keyboard.Prefs

/**
 * Release notes that ship inside the app, shown once on the first open after an update (the
 * GitHub notes need the internet and can be switched off). Add an entry for every version.
 */
object WhatsNew {
    class Notes(val version: String, val items: List<String>)

    val ALL: List<Notes> = listOf(
        Notes(
            "1.7.1",
            listOf(
                "Fixed: the keys could stay shifted to one side and faded when the keyboard opened.",
                "Settings screens and tabs change with a cleaner fade-and-slide, and never overlap mid-way.",
            ),
        ),
        Notes(
            "1.7.0",
            listOf(
                "Search settings: the search bar at the bottom of Home finds any setting and opens it, lit up.",
                "Typing and Themes and keys are split into tabs, so you scroll much less. Every screen has a slimmer top.",
                "My words is your learned-word library: every word, search (Sinhala words in Singlish too), sort, edit and delete.",
                "Three symbol pages, laid out like Samsung's keyboard; the 1/3 key turns the page.",
                "The emoji tabs are line drawings, as in WhatsApp.",
                "Smoother motion: the keys rise into place as the keyboard opens and slide in on the symbol pages.",
            ),
        ),
        Notes(
            "1.6.4",
            listOf(
                "Backspace into a word and keep typing: the keyboard carries on with that word, with its suggestions (in Singlish too).",
                "Space on the numbers and symbols page, or in the emoji panel, takes you back to the letters.",
                "A space you type before punctuation stays: hi ! is fine.",
                "Swipe typing has its own on/off switch at the top of Typing.",
                "Updating from the app works again.",
            ),
        ),
        Notes(
            "1.6.3",
            listOf(
                "Codes from SMS now fill the one-digit code boxes many banking apps use, not just the first box.",
                "The emoji tab uses WhatsApp's groups and order: hearts in Symbols, clothes with people, sports in Activity.",
            ),
        ),
        Notes(
            "1.6.2",
            listOf(
                "Online writing tools are much faster: they use Gemini Flash-Lite first, which answers in about a second.",
                "The Gemini key box no longer says keys start with AIza. Newer keys from Google AI Studio start with AQ. and work too.",
            ),
        ),
        Notes(
            "1.6.1",
            listOf(
                "Rewrite shows every tone at once: tap the one you like, then Replace, Copy or Try again.",
                "Writing tools online (optional): use Google's Gemini with your own free key. Works on any phone, in Sinhala and Singlish too.",
                "Writing tools answers no longer vanish as the AI screen closes.",
                "Top bar settings: choose which buttons and chips show above the keys. The converter and text editing start hidden.",
                "Popups now match the app's design.",
                "සිhela asks your name, to greet you.",
                "Camera photos as the keyboard background now show upright.",
                "Turning clipboard history off deletes the saved clips.",
                "Themed app icon on Android 13 and newer, smoother copying, and TalkBack works on the edit panel's buttons.",
            ),
        ),
        Notes(
            "1.6.0",
            listOf(
                "Singlish shorthand in English mode: mn, ekk, dn, krnna and more show the Sinhala word as a suggestion.",
                "Convert a whole message: Singlish ⇄ සිංහල from the keyboard's tools, or select text and share it to සිhela.",
                "Dictionary-checked Sinhala: kohomada becomes කොහොමද, with 2–3 spellings to choose from.",
                "Hold a consonant for all its vowel forms (ක කා කැ … ක්), plus ශ්‍රී, ක්‍ෂ, yansaya and rakaransaya.",
                "Words are saved after you type them twice. See, edit and delete them in My words; hold a suggestion to forget it.",
                "Emoji suggestions as you type (love → ❤️, ආදරෙයි → ❤️) and emoji search in Sinhala or Singlish (hinawa → 😂).",
                "Editing panel: arrows, select, select all, copy, paste, undo and redo.",
                "Text shortcuts: type @addr and get your whole address.",
                "Password manager logins (e.g. Proton Pass) in the top bar on Android 11 and up.",
                "Choose the font for Sinhala letters: Noto Sans Sinhala, Abhaya Libre or your own.",
                "Floating keyboard, and a split keyboard on tablets and foldables.",
                "Privacy screen, a Private label in password and incognito fields, and backups locked with a passphrase.",
                "Writing tools no longer spin forever: they time out with a clear message, and you can cancel.",
                "A notification when a new version is out (you can turn it off in Updates).",
            ),
        ),
    )

    fun forVersion(version: String): Notes? = ALL.firstOrNull { it.version == version.substringBefore('-').substringBefore('+') }

    /**
     * The notes to show now, once per version: after an update, not on a fresh install
     * (onboarding marks its version as seen), and only if this version has notes. Marks the
     * version as seen. Before 1.6.0 nothing was recorded, so an empty record after onboarding
     * means an update from an older version.
     */
    fun takeUnseen(ctx: Context): Notes? {
        val prefs = Prefs(ctx)
        if (!prefs.onboardingDone) return null
        val current = Updater.currentVersion(ctx)
        if (prefs.whatsNewSeen == current) return null
        prefs.whatsNewSeen = current
        return forVersion(current)
    }

    /** Onboarding just finished: this version's news isn't news. */
    fun markSeen(ctx: Context) { Prefs(ctx).whatsNewSeen = Updater.currentVersion(ctx) }
}
