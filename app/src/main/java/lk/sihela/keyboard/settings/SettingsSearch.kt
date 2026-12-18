package lk.sihela.keyboard.settings

import lk.sihela.keyboard.ime.Icon

/**
 * Every setting the app has, for the search box on Home. [anchor] is the exact title of the row
 * (or section) on [screen], which scrolls into view and lights up when the result is opened.
 * [keywords] are other words people might search with.
 */
object SettingsSearch {
    class Entry(
        val title: String,
        val screen: String,
        val anchor: String? = title,
        val keywords: String = "",
    ) {
        val where: String get() = SCREEN_NAMES[screen] ?: ""
        val icon: Icon get() = SCREEN_ICONS[screen] ?: Icon.SETTINGS
    }

    /** "Your name" opens the name box on Home itself. */
    const val NAME = "name"

    private val SCREEN_NAMES = mapOf(
        Screens.TYPING to "Typing", Screens.CUSTOMIZE to "Themes and keys", Screens.TOP_BAR to "Top bar",
        Screens.OTP to "OTP codes", Screens.CLIPBOARD to "Clipboard", Screens.WRITING to "Writing tools",
        Screens.PRIVACY to "Privacy", Screens.UPDATES to "Updates and about", Screens.MY_WORDS to "My words",
        Screens.SHORTCUTS to "Text shortcuts", Screens.CONVERT to "Singlish ⇄ සිංහල", Screens.GUIDE to "Singlish guide",
        Screens.SETUP to "Setup", Screens.HELP to "Help", Screens.BACKUP to "Backup and restore", NAME to "Home",
    )
    private val SCREEN_ICONS = mapOf(
        Screens.TYPING to Icon.TEXT, Screens.CUSTOMIZE to Icon.PALETTE, Screens.TOP_BAR to Icon.APPS,
        Screens.OTP to Icon.KEY, Screens.CLIPBOARD to Icon.CLIPBOARD, Screens.WRITING to Icon.SPARKLE,
        Screens.PRIVACY to Icon.SHIELD, Screens.UPDATES to Icon.FORWARD, Screens.MY_WORDS to Icon.BOOK,
        Screens.SHORTCUTS to Icon.KEYBOARD, Screens.CONVERT to Icon.GLOBE, Screens.GUIDE to Icon.BOOK,
        Screens.SETUP to Icon.KEYBOARD, Screens.HELP to Icon.SEARCH, Screens.BACKUP to Icon.SAVE, NAME to Icon.EDIT,
    )

    private fun typing(title: String, keywords: String = "", anchor: String? = title) = Entry(title, Screens.TYPING, anchor, keywords)
    private fun look(title: String, keywords: String = "", anchor: String? = title) = Entry(title, Screens.CUSTOMIZE, anchor, keywords)

    val ALL: List<Entry> = listOf(
        // Typing
        typing("Swipe typing", "gesture glide draw drawing slide trace swype"),
        typing("Start in", "default language english sinhala singlish first"),
        typing("Sinhala keyboard", "wijesekara singlish phonetic layout typewriter"),
        typing("Remember language per app", "per-app each app language switch"),
        typing("Sinhala letters on keys", "hints hint labels small letters"),
        typing("Number row", "numbers digits top row 1234"),
        typing("Forget per-app choices", "reset app language"),
        typing("Word suggestions", "predictions suggestion strip candidates"),
        typing("Learn words I type", "learning dictionary personal remember words"),
        typing("Auto-capitalise (English)", "capital letters caps uppercase shift"),
        typing("Double-space types a full stop", "period dot space twice"),
        typing("Forget learned words", "clear delete learned words reset"),
        typing("Password manager suggestions", "autofill proton bitwarden logins passwords"),
        typing("Voice typing", "mic microphone speech speak dictation talk"),
        typing("Emoji suggestions", "emoji for words"),
        typing("Next-word prediction", "predict next word suggestions"),
        typing("Sinhala spelling check", "spell check spellcheck correct sinhala"),
        typing("Autocorrect (English)", "auto correct spelling typos fix"),
        typing("Smart punctuation", "full stop comma space before punctuation"),
        typing("Slide from delete to delete words", "backspace swipe delete words gesture"),
        // Themes and keys
        look("Theme", "colours colors dark light themes midnight frost wallpaper style"),
        look("Keyboard follows", "dark mode light mode night system phone", anchor = "Keyboard follows"),
        look("Accent colour", "accent color highlight"),
        look("Key colour", "key color"),
        look("Key height", "keyboard height size taller bigger smaller"),
        look("Key width", "narrow wide key size"),
        look("Sinhala letters", "sinhala font typeface letters"),
        look("Emoji style", "emoji font twemoji noto apple look"),
        look("Key roundness", "rounded corners round square shape"),
        look("Space between keys", "gap spacing"),
        look("Letter size", "text size font size label size bigger"),
        look("Space under the top bar", "gap toolbar spacing"),
        look("Space under the keys", "bottom padding gap"),
        look("Bold letters", "bold text labels"),
        look("Key shadows", "shadow"),
        look("Key outlines", "border outline"),
        look("Key transparency", "transparent opacity see through"),
        look("Glass effect", "blur glass frosted"),
        look("One-handed", "one hand left right small thumb"),
        look("Floating keyboard", "float move drag"),
        look("Split keyboard", "split tablet foldable fold"),
        look("Background photo", "picture image wallpaper photo background"),
        look("Darken photo", "dim photo darker"),
        look("Pop-up letter on key press", "popup preview key press bubble"),
        look("Vibrate on key press", "vibration haptic haptics buzz"),
        look("Sound on key press", "sound click audio tap"),
        look("Volume", "sound loudness"),
        look("Long-press delay", "long press hold timing speed"),
        look("Swipe sensitivity", "swipe slide gesture sensitive distance"),
        look("Use the photo", "photo background on off"),
        look("Reset look", "default reset themes"),
        // Top bar
        Entry("Top bar buttons", Screens.TOP_BAR, "Buttons", "toolbar buttons clipboard emoji settings icons"),
        Entry("Paste chip", Screens.TOP_BAR, keywords = "paste copied clipboard"),
        Entry("Language switch position", Screens.TOP_BAR, "Language switch", "en සිං toggle left right"),
        // OTP codes
        Entry("OTP codes from SMS", Screens.OTP, "SMS", "otp code sms text messages verification"),
        Entry("OTP codes from notifications", Screens.OTP, "Notifications", "otp whatsapp gmail bank notification"),
        Entry("OTP codes from copied text", Screens.OTP, "Copied text", "otp copy code clipboard"),
        Entry("Clean up after use", Screens.OTP, keywords = "dismiss otp notification"),
        Entry("If codes show as hidden", Screens.OTP, keywords = "otp hidden restricted adb permission"),
        Entry("OTP recent activity", Screens.OTP, "Recent activity", "test chip otp log"),
        // Clipboard
        Entry("Keep clipboard history", Screens.CLIPBOARD, keywords = "clipboard copy history clips"),
        Entry("Keep unpinned clips for", Screens.CLIPBOARD, keywords = "clipboard how long retention hours days"),
        Entry("Clear clipboard history", Screens.CLIPBOARD, keywords = "delete clips clipboard"),
        // Writing tools
        Entry("Writing tools", Screens.WRITING, keywords = "ai rewrite proofread summarise summarize grammar"),
        Entry("Where the AI runs", Screens.WRITING, keywords = "on device online gemini ai"),
        Entry("Online mode (optional)", Screens.WRITING, keywords = "gemini online ai google"),
        Entry("Gemini API key", Screens.WRITING, keywords = "gemini key api google ai studio"),
        Entry("Gemini model", Screens.WRITING, "Model", "flash lite pro model gemini"),
        // Privacy
        Entry("Forget everything I typed", Screens.PRIVACY, "Kept on this phone", "delete data clear privacy wipe"),
        Entry("What leaves the phone", Screens.PRIVACY, "When something leaves the phone", "privacy internet online data google"),
        // Updates
        Entry("Check for new versions", Screens.UPDATES, keywords = "update updates auto check github"),
        Entry("Tell me when there's a new version", Screens.UPDATES, keywords = "update notification notify"),
        Entry("Check for updates now", Screens.UPDATES, null, "update upgrade new version download install about"),
        Entry("Privacy policy", Screens.UPDATES, keywords = "privacy policy"),
        Entry("Source code", Screens.UPDATES, keywords = "github open source code"),
        // Whole screens
        Entry("Your name", NAME, null, "name greeting ayubowan"),
        Entry("My words", Screens.MY_WORDS, null, "dictionary learned words user words library add edit delete vocabulary"),
        Entry("Text shortcuts", Screens.SHORTCUTS, null, "shortcut expansion address abbreviations snippets"),
        Entry("Singlish ⇄ සිංහල", Screens.CONVERT, null, "convert converter transliterate translate message"),
        Entry("Singlish guide", Screens.GUIDE, null, "letters keys chart how to type guide"),
        Entry("Setup", Screens.SETUP, null, "enable keyboard default permissions install steps"),
        Entry("Help", Screens.HELP, null, "faq questions answers support problems"),
        Entry("Backup and restore", Screens.BACKUP, null, "backup restore export import new phone transfer"),
    )

    private fun words(s: String): List<String> =
        s.lowercase().split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.isNotEmpty() }

    /** Settings matching every word of [query], best first: title matches before keyword ones. */
    fun search(query: String): List<Entry> {
        val q = words(query)
        if (q.isEmpty()) return emptyList()
        val whole = q.joinToString(" ")
        return ALL.mapNotNull { e ->
            val title = words(e.title)
            val other = words(e.where + " " + e.keywords)
            var score = 0
            for (w in q) {
                score += when {
                    title.any { it.startsWith(w) } -> 3
                    w.length >= 3 && title.any { w in it } -> 2
                    other.any { it.startsWith(w) } -> 1
                    else -> return@mapNotNull null
                }
            }
            if (title.joinToString(" ").startsWith(whole)) score += 5
            e to score
        }.sortedByDescending { it.second }.map { it.first }
    }
}
