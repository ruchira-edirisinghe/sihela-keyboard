package lk.sihela.keyboard.ime

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.app.KeyguardManager
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.Shared
import lk.sihela.keyboard.ai.AiRelay
import lk.sihela.keyboard.ai.AiRunActivity
import lk.sihela.keyboard.ai.AiTask
import lk.sihela.keyboard.ai.Gemini
import lk.sihela.keyboard.ai.GeminiKey
import lk.sihela.keyboard.ai.GeminiWritingEngine
import lk.sihela.keyboard.ai.MlKitWritingEngine
import lk.sihela.keyboard.ai.WritingEngine
import lk.sihela.keyboard.clip.ClipboardHistory
import lk.sihela.keyboard.clip.ClipboardPanel
import lk.sihela.keyboard.dict.AutoCorrect
import lk.sihela.keyboard.dict.EmojiKeywords
import lk.sihela.keyboard.dict.NextWords
import lk.sihela.keyboard.dict.Shorthand
import lk.sihela.keyboard.dict.Shortcuts
import lk.sihela.keyboard.dict.Suggester
import lk.sihela.keyboard.dict.UserWords
import lk.sihela.keyboard.dict.WordList
import lk.sihela.keyboard.swipe.SwipeDecoder
import lk.sihela.keyboard.swipe.SwipeWords
import lk.sihela.keyboard.otp.OtpExtractor
import lk.sihela.keyboard.otp.OtpIntake
import lk.sihela.keyboard.otp.OtpNotificationListener
import lk.sihela.keyboard.otp.OtpStore
import lk.sihela.keyboard.otp.OtpTyper
import lk.sihela.keyboard.translit.Converter
import lk.sihela.keyboard.translit.Fuzzy
import lk.sihela.keyboard.settings.Screens
import lk.sihela.keyboard.translit.Singlish
import lk.sihela.keyboard.translit.SinhalaForms
import lk.sihela.keyboard.translit.Wijesekara
import java.util.concurrent.Executors

/**
 * The keyboard. In Sinhala mode, letters are collected in [buffer] as Singlish and shown in
 * the app as underlined "composing" Sinhala text, converted again on every key press; space,
 * punctuation or a suggestion tap commits it. English mode composes the plain word so
 * suggestions can replace it.
 */
class SinglishIME : InputMethodService(), KeyboardView.Listener {

    companion object {
        /**
         * In a field's privateImeOptions: start in English there (the language switch still
         * works), and don't remember a switch made there for the app. Sihela's settings search uses it.
         */
        const val START_IN_ENGLISH = "lk.sihela.keyboard.startInEnglish"
        private const val PASTE_CHIP_MS = 60_000L
        /** How long the writing tools' screen may take to open before we say it didn't. */
        private const val RELAY_START_MS = 4_000L
        /**
         * After the answer is shown, Android may still restart the input once (the writing tools'
         * screen closing hands the text box back), which resets the keyboard to its keys. Within
         * this long the answer is put back.
         */
        private const val RELAY_RESHOW_MS = 3_000L
        /** Height of the system keyboard nav bar (back, switcher, hide) in AOSP and One UI. */
        private const val IME_NAV_BAR_DP = 48f
    }

    private lateinit var prefs: Prefs
    private var style = KeyboardStyle(KeyboardTheme.FROST)
    private val theme: KeyboardTheme get() = style.theme

    private lateinit var root: LinearLayout
    /** Holds [root]: just as tall as the keyboard, or the whole screen when it floats. */
    private lateinit var stage: Stage
    private lateinit var floatHandle: FloatHandle
    private var floating = false
    private var floatX = 0.5f
    private var floatY = 1f
    private lateinit var header: HeaderBar
    private lateinit var content: FrameLayout
    private lateinit var keyboard: KeyboardView
    private var emojiPanel: EmojiPanel? = null
    private var clipboardPanel: ClipboardPanel? = null
    private var aiPanel: AiPanel? = null
    private var voicePanel: VoicePanel? = null
    private var convertPanel: ConvertPanel? = null
    private var editPanel: EditPanel? = null
    /** Voice typing: words heard so far are composing text, after this space (or none). */
    private var voicePrefix: String? = null
    /** Started the first time the writing tools are used. */
    private var writing: WritingEngine? = null
    /** The online writing tools' job in progress (Gemini), so Cancel can silence it. */
    private var onlineWriting: WritingEngine? = null
    /** Network requests for the online writing tools, off the main thread. */
    private val onlineExecutor by lazy { java.util.concurrent.Executors.newSingleThreadExecutor() }
    private var onlineExecutorStarted = false
    /** The view shown in [content] instead of the keys (emoji, clipboard), or null for the keys. */
    private var openPanel: View? = null

    private val background = Executors.newSingleThreadExecutor()
    /** Suggestions are looked up off the main thread so a key press never waits for them. */
    private val suggestExecutor = Executors.newSingleThreadExecutor()
    private var suggestGeneration = 0
    @Volatile private var suggester: Suggester? = null
    @Volatile private var autoCorrect: AutoCorrect? = null
    /** The last word autocorrect changed, until something else is typed; backspace undoes it. */
    private class Correction(val original: String, val corrected: String) { var tail = "" }
    private var lastCorrection: Correction? = null
    /** Words put back with backspace: not corrected again this session. */
    private val keptWords = HashSet<String>()
    private lateinit var userSi: UserWords
    private lateinit var userEn: UserWords
    private lateinit var pairsSi: UserWords
    private lateinit var pairsEn: UserWords
    @Volatile private var nextSi: NextWords = NextWords.EMPTY
    @Volatile private var nextEn: NextWords = NextWords.EMPTY
    @Volatile private var siWords: WordList? = null
    @Volatile private var enWords: WordList? = null
    @Volatile private var emojiWords: EmojiKeywords = EmojiKeywords.EMPTY
    /** Emoji search: the keys type into this query instead of the app; null when not searching. */
    private var emojiQuery: StringBuilder? = null
    /** The text shortcut in the strip for the word being typed: what it shows, and the match. */
    private var shortcutShown: Pair<String, Pair<Shortcuts.Shortcut, Int>>? = null
    private var shortcutList: List<Shortcuts.Shortcut> = emptyList()
    /** Emoji now in the strip as suggestions for the word being typed. */
    private var emojiSuggested: Set<String> = emptySet()
    @Volatile private var swipeSi: SwipeDecoder? = null
    @Volatile private var swipeEn: SwipeDecoder? = null
    @Volatile private var swipeBuilding = false
    /** The last swiped word and the other words the swipe could have meant. */
    private class Swiped(val word: String, val options: List<String>)
    private var lastSwipe: Swiped? = null
    /** The word before the one being composed, read when it started (for prediction). */
    private var composePrev: String? = null

    private val buffer = StringBuilder()
    private var sinhala = true
    private var shift = ShiftState.OFF
    private var autoShifted = false
    private var lastShiftTap = 0L
    private var lastSpaceTap = 0L
    private var layoutKind = LayoutKind.ALPHA
    private var fieldIsNumeric = false
    private var emailOrUrl = false
    /**
     * The keyboard itself just put a space after a word (a suggestion, a swiped word, punctuation
     * moved up): punctuation typed next goes right after the word. A space the user typed stays
     * where it is, so "hi !" can be written.
     */
    private var spaceJustAdded = false
    private var password = false
    private var incognito = false
    private var englishSuggestions = true
    /** Passwords, email, web addresses and numbers: English only, the switch is dimmed. */
    private var englishOnly = false
    /** The field asked to start in English ([START_IN_ENGLISH]). */
    private var startEnglish = false
    private var currentPackage = ""
    /**
     * The phone is locked (the keyboard is typing a PIN or password on the lock screen). Nothing
     * copied or received is shown then: no clipboard, paste chip or OTP code.
     */
    private var locked = false

    private lateinit var clipHistory: ClipboardHistory
    private lateinit var clipManager: ClipboardManager
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { onClipChanged() }
    private val mainHandler = Handler(Looper.getMainLooper())
    /** Most recent copy, offered as a one-tap paste chip for a short while. */
    private var recentClip: String? = null
    private var recentClipAt = 0L
    private val refreshLeadingRunnable = Runnable { refreshLeading() }
    /** The keys are on screen (between onStartInputView and onFinishInputView). */
    private var viewActive = false
    /**
     * A new code. The SMS receiver and the notification listener already run on the main
     * thread, so the chip goes up in this same pass instead of waiting for the next message.
     */
    private val otpListener: () -> Unit = {
        if (Looper.myLooper() == Looper.getMainLooper()) refreshLeading() else mainHandler.post { refreshLeading() }
    }
    /** When the keyboard last asked Android to reconnect the notification listener. */
    private var listenerRebindAt = 0L
    /** Types codes a digit at a time, following one-digit code boxes from box to box. */
    private val otpTyper = OtpTyper(
        type = { typeCodeChar(it) },
        later = { ms, job -> mainHandler.postDelayed(job, ms) },
        now = { SystemClock.uptimeMillis() },
    )

    private val rowHeightDp: Float get() {
        val base = KeyboardView.ROW_HEIGHT_DP * prefs.heightScale.coerceIn(0.8f, 1.3f)
        val conf = resources.configuration
        if (conf.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE) return base
        // Sideways the screen is short: keep the whole keyboard, top bar included, to about
        // half of it so the text being typed stays in view. Rows never go below 30dp.
        val rows = if (prefs.numberRow) 4 + Layouts.NUMBER_ROW_HEIGHT else 4f
        val room = conf.screenHeightDp * 0.55f - HeaderBar.HEIGHT_DP - style.topGapDp - KeyboardView.PAD_BOTTOM_DP - style.bottomPaddingDp
        return minOf(base, maxOf(room / rows, 30f))
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        // The keyboard starts with the phone: keep the twice-a-day new-version check scheduled.
        // (Scheduling only; the check itself runs in its own job, not in the keyboard.)
        lk.sihela.keyboard.update.UpdateNotifier.schedule(this)
        userSi = Shared.userSinhala(this)
        userEn = Shared.userEnglish(this)
        pairsSi = Shared.pairsSinhala(this)
        pairsEn = Shared.pairsEnglish(this)
        background.execute { loadDictionaries() }
        buildSwipeWords()
        clipHistory = Shared.clipboard(this)
        clipManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipManager.addPrimaryClipChangedListener(clipListener)
        OtpStore.addListener(otpListener)
    }

    private fun loadDictionaries() {
        val si = runCatching {
            assets.open("si_words.tsv").bufferedReader(Charsets.UTF_8).use { WordList.read(it, Fuzzy::ofSinhala) }
        }.getOrDefault(WordList.EMPTY)
        val en = runCatching {
            assets.open("en_words.tsv").bufferedReader(Charsets.UTF_8).use { WordList.read(it) { w -> w } }
        }.getOrDefault(WordList.EMPTY)
        suggester = Suggester(si, en, userSi, userEn)
        siWords = si
        enWords = en
        autoCorrect = AutoCorrect(si, en, userSi, userEn)
        nextSi = runCatching { assets.open("si_next.tsv").bufferedReader(Charsets.UTF_8).use { NextWords.read(it) } }
            .getOrDefault(NextWords.EMPTY)
        nextEn = runCatching { assets.open("en_next.tsv").bufferedReader(Charsets.UTF_8).use { NextWords.read(it) } }
            .getOrDefault(NextWords.EMPTY)
        emojiWords = runCatching { assets.open("emoji_keywords.tsv").bufferedReader(Charsets.UTF_8).use { EmojiKeywords.read(it) } }
            .getOrDefault(EmojiKeywords.EMPTY)
        // A word typed while the lists loaded showed only itself: give it its suggestions now.
        mainHandler.post { if (viewActive) updateSuggestions() }
    }

    /** The swipe-typing word lists take a moment to build: only once swipe typing is on. */
    private fun buildSwipeWords() {
        if (!prefs.swipeTyping || swipeBuilding || (swipeEn != null && swipeSi != null) || background.isShutdown) return
        swipeBuilding = true
        background.execute {
            try {
                val en = enWords ?: return@execute
                val si = siWords ?: return@execute
                if (swipeEn == null) swipeEn = runCatching { SwipeWords.english(en) }.getOrNull()
                if (swipeSi == null) swipeSi = runCatching { SwipeWords.sinhala(si) }.getOrNull()
            } finally {
                swipeBuilding = false
            }
        }
    }

    private fun saveLearned() {
        if (background.isShutdown) return
        background.execute { userSi.save(); userEn.save(); pairsSi.save(); pairsEn.save() }
    }

    override fun onDestroy() {
        clipManager.removePrimaryClipChangedListener(clipListener)
        OtpStore.removeListener(otpListener)
        AiRelay.onFinished = null
        AiRelay.job?.cancelled = true
        AiRelay.job = null
        // super.onDestroy() can still call onFinishInputView, which uses the executors: shut
        // them down only after it.
        super.onDestroy()
        writing?.close()
        onlineWriting?.close()
        if (onlineExecutorStarted) onlineExecutor.shutdownNow()
        keySounds?.release()
        mainHandler.removeCallbacksAndMessages(null)
        saveLearned()
        background.shutdown()
        suggestExecutor.shutdownNow()
    }

    // ---------------------------------------------------------------- views

    override fun onEvaluateFullscreenMode(): Boolean = false

    @android.annotation.SuppressLint("ClickableViewAccessibility") // forwards touches to the keys; never a click
    override fun onCreateInputView(): View {
        style = KeyboardStyle.load(this, prefs)
        // A new view tree (rotation, dark mode): the panels still belong to the old one.
        (emojiPanel?.parent as? ViewGroup)?.removeView(emojiPanel)
        (clipboardPanel?.parent as? ViewGroup)?.removeView(clipboardPanel)
        (aiPanel?.parent as? ViewGroup)?.removeView(aiPanel)
        (convertPanel?.parent as? ViewGroup)?.removeView(convertPanel)
        (editPanel?.parent as? ViewGroup)?.removeView(editPanel)
        voicePanel?.release()
        (voicePanel?.parent as? ViewGroup)?.removeView(voicePanel)
        voicePanel = null
        openPanel = null
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        header = HeaderBar(this)
        header.onSuggestion = { _, word -> pickSuggestion(word) }
        header.onSuggestionLongPress = { word -> forgetWord(word) }
        header.onHide = { requestHideSelf(0) }
        header.onLanguage = {
            if (openPanel != null) showKeys()
            toggleLanguage()
        }
        header.onLanguageLongPress = {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }
        content = FrameLayout(this).apply { clipChildren = false; clipToPadding = false }
        keyboard = KeyboardView(this)
        keyboard.listener = this
        keyboard.popupFor = { sinhalaPopup(it) }
        layoutNumberRow = null // a new view: setLayout must build its layout
        content.addView(keyboard, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, header.heightPx))
        root.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, contentHeight()))
        root.setOnApplyWindowInsetsListener { v, insets ->
            val bottom = if (Build.VERSION.SDK_INT >= 30) imeNavBarSpace(insets)
            else @Suppress("DEPRECATION") insets.systemWindowInsetBottom
            navInset = bottom
            v.setPadding(0, 0, 0, bottomPadding())
            insets
        }
        // A finger that lands just under the bottom row (in the space kept for the system's
        // keyboard bar) still means the bottom row: hand those touches to the keys.
        root.setOnTouchListener { _, e -> forwardBelowKeys(e) }
        floatHandle = FloatHandle(this).apply {
            onDrag = { dx, dy -> moveFloating(dx, dy) }
            onDragEnd = { prefs.floatX = floatX; prefs.floatY = floatY }
            onDock = { prefs.floatingKeyboard = false; applyFloating() }
        }
        root.addView(floatHandle, 0, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (22 * resources.displayMetrics.density).toInt()))
        stage = Stage(this)
        stage.addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        header.setTools(toolbarTools())
        applyTheme()
        return stage
    }

    // ---------------------------------------------------------------- floating keyboard

    /** Lays [root] out where the user dragged it when floating; otherwise a plain frame. */
    private inner class Stage(ctx: Context) : FrameLayout(ctx) {
        init { clipChildren = false; clipToPadding = false }

        override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
            super.onLayout(changed, left, top, right, bottom)
            if (!floating) return
            val freeX = (width - root.measuredWidth).coerceAtLeast(0)
            // Clear of the navigation bar or gesture handle at the bottom.
            val freeY = (height - navInset - root.measuredHeight).coerceAtLeast(0)
            val x = (freeX * floatX).toInt()
            val y = (freeY * floatY).toInt()
            root.layout(x, y, x + root.measuredWidth, y + root.measuredHeight)
        }
    }

    private val floatOutline = object : android.view.ViewOutlineProvider() {
        override fun getOutline(view: View, outline: android.graphics.Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, 18 * resources.displayMetrics.density)
        }
    }

    private fun bottomPadding(): Int = (if (floating) 0 else navInset) + extraBottomPx()

    /** Docks or floats the keyboard, from the setting. */
    private fun applyFloating() {
        floating = prefs.floatingKeyboard
        floatX = prefs.floatX
        floatY = prefs.floatY
        val dm = resources.displayMetrics
        floatHandle.visibility = if (floating) View.VISIBLE else View.GONE
        floatHandle.theme = theme
        val lp = root.layoutParams as FrameLayout.LayoutParams
        if (floating) {
            val d = dm.density
            lp.width = (dm.widthPixels * 0.8f).toInt().coerceIn(minOf((300 * d).toInt(), dm.widthPixels), minOf((480 * d).toInt(), dm.widthPixels))
            stage.minimumHeight = dm.heightPixels
            root.outlineProvider = floatOutline
            root.clipToOutline = true
            root.elevation = 10 * d
        } else {
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT
            stage.minimumHeight = 0
            root.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            root.clipToOutline = false
            root.elevation = 0f
        }
        root.layoutParams = lp
        root.setPadding(0, 0, 0, bottomPadding())
        stage.requestLayout()
    }

    private fun moveFloating(dx: Float, dy: Float) {
        val freeX = (stage.width - root.width).coerceAtLeast(1)
        val freeY = (stage.height - navInset - root.height).coerceAtLeast(1)
        floatX = (floatX + dx / freeX).coerceIn(0f, 1f)
        floatY = (floatY + dy / freeY).coerceIn(0f, 1f)
        // A new layout also has Android ask for the touchable area again (onComputeInsets).
        stage.requestLayout()
    }

    /**
     * Floating: the app keeps the whole screen (nothing is pushed up), and only the keyboard
     * itself takes touches; everywhere else they go through to the app.
     */
    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (!floating || !::stage.isInitialized || stage.height == 0 || !isInputViewShown) return
        val loc = IntArray(2)
        stage.getLocationInWindow(loc)
        val bottom = loc[1] + stage.height
        outInsets.contentTopInsets = bottom
        outInsets.visibleTopInsets = bottom
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(loc[0] + root.left, loc[1] + root.top, loc[0] + root.right, loc[1] + root.bottom)
    }

    private fun contentHeight(): Int {
        val rows = if (prefs.numberRow) 4 + Layouts.NUMBER_ROW_HEIGHT else 4f
        return keyboard.heightFor(rows, rowHeightDp)
    }

    private var navInset = 0
    private var forwarding = false

    private fun forwardBelowKeys(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            val slack = 28f * resources.displayMetrics.density
            forwarding = openPanel == null && keyboard.visibility == View.VISIBLE &&
                e.y >= content.bottom && e.y <= content.bottom + slack
        }
        if (!forwarding) return false
        val copy = MotionEvent.obtain(e)
        copy.offsetLocation(-(content.left + keyboard.left).toFloat(), -(content.top + keyboard.top).toFloat())
        keyboard.dispatchTouchEvent(copy)
        copy.recycle()
        if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) forwarding = false
        return true
    }

    /**
     * Space to keep free under the keys for the system's keyboard bar.
     *
     * With gesture navigation the keyboard window reaches the bottom of the screen, and
     * the system (One UI in particular) draws its keyboard switcher and hide button there.
     * The navigation bar inset alone only covers the thin gesture handle, so the bottom
     * row ended up under those buttons. Reserve the largest bottom inset the system
     * reports, and at least the standard 48dp keyboard nav bar whenever there is one.
     */
    @androidx.annotation.RequiresApi(30)
    private fun imeNavBarSpace(insets: WindowInsets): Int {
        val nav = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
        if (nav <= 0) return 0
        val gestures = insets.getInsets(WindowInsets.Type.mandatorySystemGestures()).bottom
        val tappable = insets.getInsets(WindowInsets.Type.tappableElement()).bottom
        val minBar = (IME_NAV_BAR_DP * resources.displayMetrics.density).toInt()
        return maxOf(nav, gestures, tappable, minBar)
    }

    private fun extraBottomPx(): Int = (style.bottomPaddingDp * resources.displayMetrics.density).toInt()

    private fun applyTheme() {
        style = KeyboardStyle.load(this, prefs)
        root.background = KeyboardBackground(style)
        header.theme = theme
        header.switchOnRight = style.switchOnRight
        header.sinhalaFont = style.sinhalaFont
        keyboard.style = style
        emojiPanel?.applyTheme(theme)
        emojiPanel?.emojiTypeface = EmojiStyle.current(this, prefs)
        clipboardPanel?.applyTheme(theme)
        aiPanel?.applyTheme(theme)
        convertPanel?.applyTheme(theme)
        editPanel?.applyTheme(theme)
        applyFloating()
    }

    /** Toolbar buttons shown when nothing is being typed: those turned on in Settings › Top bar. */
    private fun toolbarTools(): List<HeaderBar.Tool> = listOfNotNull(
        if (prefs.barTool("emoji")) HeaderBar.Tool(Icon.EMOJI, "Emoji", pinned = true) { togglePanel(Icon.EMOJI) } else null,
        // Writing tools: only when turned on, never on the lock screen or in password fields.
        if (prefs.aiTools && prefs.barTool("ai") && !locked && !password) HeaderBar.Tool(Icon.SPARKLE, "Writing tools") { togglePanel(Icon.SPARKLE) } else null,
        if (prefs.voiceTyping && prefs.barTool("voice") && !locked && !password) HeaderBar.Tool(Icon.MIC, "Voice typing") { togglePanel(Icon.MIC) } else null,
        if (prefs.barTool("convert") && !locked && !password) HeaderBar.Tool(Icon.GLOBE, "Convert Singlish and Sinhala") { togglePanel(Icon.GLOBE) } else null,
        if (prefs.barTool("edit")) HeaderBar.Tool(Icon.EDIT, "Text editing") { togglePanel(Icon.EDIT) } else null,
        if (prefs.barTool("clipboard") && !locked) HeaderBar.Tool(Icon.CLIPBOARD, "Clipboard") { togglePanel(Icon.CLIPBOARD) } else null,
        if (prefs.barTool("settings") && !locked) HeaderBar.Tool(Icon.SETTINGS, "Keyboard settings") { openSettings() } else null,
    )

    private fun phoneLocked(): Boolean =
        (getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true

    // ---------------------------------------------------------------- panels

    private fun togglePanel(icon: Icon) {
        if (openPanel != null && openPanel === panelFor(icon)) showKeys() else showPanel(icon)
    }

    private fun panelFor(icon: Icon): View? = when (icon) {
        Icon.EMOJI -> emojiPanel
        Icon.CLIPBOARD -> clipboardPanel
        Icon.SPARKLE -> aiPanel
        Icon.MIC -> voicePanel
        Icon.GLOBE -> convertPanel
        Icon.EDIT -> editPanel
        else -> null
    }

    private fun showPanel(icon: Icon) {
        // Another panel chosen: a writing-tools answer waiting to come back no longer should.
        if (icon != Icon.SPARKLE) dropRelay()
        if (icon == Icon.CLIPBOARD && phoneLocked()) return
        if (emojiQuery != null) { emojiQuery = null; refreshLeading() }
        commitBuffer()
        val panel: View = when (icon) {
            Icon.EMOJI -> emojiPanel ?: EmojiPanel(this, prefs).also { p ->
                p.applyTheme(theme)
                p.emojiTypeface = EmojiStyle.current(this, prefs)
                p.incognito = incognito
                p.onEmoji = { commitText(it) }
                p.onBack = { showKeys() }
                p.onDelete = { onDelete() }
                p.onSpace = { onSpace(); showKeys(); backToLetters() }
                p.onSearch = { startEmojiSearch() }
                emojiPanel = p
            }
            Icon.CLIPBOARD -> clipboardPanel ?: ClipboardPanel(this, clipHistory, prefs).also { p ->
                p.applyTheme(theme)
                p.onPaste = { commitText(it); showKeys() }
                p.onBack = { showKeys() }
                p.onDelete = { onDelete() }
                clipboardPanel = p
            }
            Icon.SPARKLE -> aiPanel ?: AiPanel(this).also { p ->
                p.applyTheme(theme)
                p.onBack = { dropRelay(); showKeys() }
                p.onRun = { runWritingTool(it) }
                p.onCancel = { writing?.cancel(); onlineWriting?.cancel(); AiRelay.job?.cancelled = true; dropRelay() }
                p.onCopy = { dropRelay(); copyText(it) }
                p.onReplace = { dropRelay(); replaceWithAi(it) }
                aiPanel = p
            }
            Icon.MIC -> voicePanel ?: VoicePanel(this).also { p ->
                p.applyTheme(theme)
                p.onBack = { showKeys() }
                p.onPartial = { voiceText(it, final = false) }
                p.onFinal = { voiceText(it, final = true) }
                p.onDelete = { finishVoiceText(); onDelete() }
                p.onNeedPermission = { askForMic() }
                voicePanel = p
            }
            Icon.GLOBE -> convertPanel ?: ConvertPanel(this).also { p ->
                p.applyTheme(theme)
                p.onBack = { showKeys() }
                p.onConvert = { convertText(it) }
                p.onCopy = { copyText(it) }
                p.onReplace = { replaceCaptured(it, convertSource) { msg -> convertPanel?.showMessage(msg) } }
                convertPanel = p
            }
            Icon.EDIT -> editPanel ?: EditPanel(this).also { p ->
                p.applyTheme(theme)
                p.onBack = { showKeys() }
                p.onAction = { a, select -> editAction(a, select) }
                editPanel = p
            }
            else -> return
        }
        if (panel is EditPanel) panel.reset()
        if (panel is EmojiPanel) panel.refresh()
        if (panel is ConvertPanel) panel.showMenu(convertNote(captureAiText()))
        if (panel is ClipboardPanel) panel.refresh()
        if (panel is AiPanel) { panel.online = aiOnline(); panel.showMenu(writingNote(captureAiText())) }
        // Leaving voice typing for another panel: stop listening (keep what was heard).
        if (openPanel != null && openPanel === voicePanel && panel !== voicePanel) { voicePanel?.release(); finishVoiceText() }
        if (panel is VoicePanel) { panel.sinhala = sinhala && !englishOnly; voicePrefix = null }
        val switching = openPanel !== panel
        openPanel?.let { content.removeView(it) }
        if (panel.parent == null) content.addView(panel, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        openPanel = panel
        keyboard.cancelAll()
        keyboard.visibility = View.INVISIBLE
        if (switching) slideIn(panel)
        header.setActiveTool(icon)
        if (panel is VoicePanel) panel.open()
    }

    private fun showKeys() {
        // Leaving the writing tools stops their job; an online one would still use a free request.
        if (openPanel != null && openPanel === aiPanel) { writing?.cancel(); onlineWriting?.cancel(); onlineWriting = null }
        if (openPanel != null && openPanel === voicePanel) { voicePanel?.release(); finishVoiceText() }
        val fromPanel = openPanel != null
        openPanel?.let { content.removeView(it) }
        openPanel = null
        keyboard.visibility = View.VISIBLE
        if (fromPanel) slideIn(keyboard)
        header.setActiveTool(null)
    }

    /**
     * A panel (or the keys) taking the keyboard's place: a quick fade with a short rise, so
     * the switch reads as one motion instead of a jump. Only while the keyboard is on
     * screen; the phone's animation scale (and "Remove animations") applies.
     */
    private fun slideIn(v: View) {
        v.animate().cancel()
        if (!content.isShown) { v.alpha = 1f; v.translationY = 0f; return }
        v.alpha = 0f
        v.translationY = 14f * resources.displayMetrics.density
        // Material's "emphasised decelerate": quick to start, long soft landing.
        v.animate().alpha(1f).translationY(0f).setDuration(240)
            .setInterpolator(android.view.animation.PathInterpolator(0.05f, 0.7f, 0.1f, 1f)).start()
    }

    private fun openSettings(screen: String? = null) {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (screen != null) intent.putExtra("screen", screen)
        requestHideSelf(0)
        startActivity(intent)
    }

    // ---------------------------------------------------------------- input lifecycle

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        viewActive = true
        // A new field: the last field's logins go (Android sends this field's own, if any, next).
        if (!restarting) clearInlineSuggestions()
        reconnectOtpListener()
        applyTheme()
        (content.layoutParams as LinearLayout.LayoutParams).let {
            val h = contentHeight()
            if (it.height != h) { it.height = h; content.layoutParams = it }
        }
        // Some apps restart the input after every change. If our word is still in front of the
        // cursor, keep composing it; otherwise leave the text as typed and start fresh. Clearing
        // the buffer while the app still had our composing text made the next letter replace it.
        val samePackage = info.packageName == currentPackage
        val keepWord = restarting && samePackage && buffer.isNotEmpty() && resyncComposing()
        if (!keepWord) {
            if (buffer.isNotEmpty()) currentInputConnection?.finishComposingText()
            buffer.clear()
        }
        currentPackage = info.packageName ?: ""
        locked = phoneLocked()
        if (locked && openPanel != null && (openPanel === clipboardPanel || openPanel === aiPanel || openPanel === voicePanel || openPanel === convertPanel || openPanel === editPanel)) showKeys()

        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        password = when (cls) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
        emailOrUrl = cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_URI)
        incognito = password || (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
        englishSuggestions = prefs.suggestions && cls == InputType.TYPE_CLASS_TEXT && !password && !emailOrUrl &&
            (info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0

        fieldIsNumeric = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME
        englishOnly = password || emailOrUrl || fieldIsNumeric
        startEnglish = info.privateImeOptions?.split(',')?.any { it.trim() == START_IN_ENGLISH } == true
        if (password && openPanel != null && (openPanel === aiPanel || openPanel === voicePanel || openPanel === convertPanel)) showKeys()
        header.setTools(toolbarTools())
        header.setLanguageEnabled(!englishOnly)
        emojiPanel?.incognito = incognito
        sinhala = when {
            keepWord -> sinhala
            password || emailOrUrl || fieldIsNumeric || startEnglish -> false
            prefs.perAppLanguage -> prefs.appLanguage(currentPackage) ?: prefs.sinhalaByDefault
            else -> prefs.sinhalaByDefault
        }

        if (!restarting) showKeys()
        keyboard.showHints = prefs.showHints
        keyboard.deleteSwipe = prefs.deleteSwipe
        keyboard.longPressMs = prefs.longPressMs.toLong()
        keyboard.swipeSensitivity = prefs.swipeSensitivity
        wijesekaraPref = prefs.sinhalaLayout == "wijesekara"
        shortcutList = Shortcuts.parse(prefs.textShortcuts)
        buildSwipeWords()
        lastSwipe = null
        // No letter pop-ups in password fields: they show each character to anyone watching.
        keyboard.showPreview = prefs.keyPreview && !password
        setEnterKey(info)
        if (!keepWord) {
            shift = ShiftState.OFF
            autoShifted = false
        }
        spaceJustAdded = false
        setLayout(
            when (cls) {
                InputType.TYPE_CLASS_NUMBER -> LayoutKind.NUMBER
                InputType.TYPE_CLASS_DATETIME -> LayoutKind.DATETIME
                InputType.TYPE_CLASS_PHONE -> LayoutKind.PHONE
                else -> LayoutKind.ALPHA
            }
        )
        updateLanguageLabels()
        updateAutoShift()
        updateSuggestions()
        if (relayJob?.finished == true) showRelayResult()
        // Back from the microphone prompt: open the voice panel again if it was allowed.
        // (Only for a real text box: the prompt's own screen starts an input with no editor.)
        if (MicPermissionActivity.pendingPackage == info.packageName && info.inputType != InputType.TYPE_NULL) {
            MicPermissionActivity.pendingPackage = null
            if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED && prefs.voiceTyping) {
                showPanel(Icon.MIC)
            }
        }
    }

    /** Asks for the microphone over the app being typed in, then comes back to the voice panel. */
    private fun askForMic() {
        MicPermissionActivity.pendingPackage = currentPackage
        runCatching {
            startActivity(
                Intent(this, MicPermissionActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_MULTIPLE_TASK,
                ),
            )
        }.onFailure {
            MicPermissionActivity.pendingPackage = null
            openSettings(Screens.TYPING)
        }
    }

    override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        // A code being typed: the app moved on to the next code box, so the next digit goes there.
        otpTyper.onNewField(attribute.packageName ?: "")
        // Back from the writing tools' screen with an answer: make sure the keyboard shows.
        val job = relayJob
        if (job != null && job.packageName == attribute.packageName && Build.VERSION.SDK_INT >= 28) {
            mainHandler.postDelayed({ if (relayJob === job && !isInputViewShown) requestShowSelf(0) }, 250)
        }
        // Back from the microphone prompt: the same.
        val mic = MicPermissionActivity.pendingPackage
        if (mic != null && mic == attribute.packageName && attribute.inputType != InputType.TYPE_NULL && Build.VERSION.SDK_INT >= 28) {
            mainHandler.postDelayed({ if (MicPermissionActivity.pendingPackage == mic && !isInputViewShown) requestShowSelf(0) }, 250)
        }
    }

    override fun onWindowShown() {
        super.onWindowShown()
        if (openPanel == null) keyboard.playReveal()
        // An answer that came back while the keyboard was away: show it now it is on screen.
        if (relayJob?.finished == true) showRelayResult()
    }

    // ---------------------------------------------------------------- text editing

    private fun editAction(a: EditAction, select: Boolean) {
        val ic = currentInputConnection ?: return
        commitBuffer()
        lastCorrection = null
        lastSwipe = null
        spaceJustAdded = false
        if (prefs.vibrate) haptics.key(prefs.vibrationStrength)
        fun key(code: Int, meta: Int = 0) {
            val now = SystemClock.uptimeMillis()
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, meta))
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, meta))
        }
        val shiftMeta = if (select) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0
        when (a) {
            EditAction.LEFT -> key(KeyEvent.KEYCODE_DPAD_LEFT, shiftMeta)
            EditAction.RIGHT -> key(KeyEvent.KEYCODE_DPAD_RIGHT, shiftMeta)
            EditAction.UP -> key(KeyEvent.KEYCODE_DPAD_UP, shiftMeta)
            EditAction.DOWN -> key(KeyEvent.KEYCODE_DPAD_DOWN, shiftMeta)
            EditAction.LINE_START -> key(KeyEvent.KEYCODE_MOVE_HOME, shiftMeta)
            EditAction.LINE_END -> key(KeyEvent.KEYCODE_MOVE_END, shiftMeta)
            EditAction.SELECT_ALL -> ic.performContextMenuAction(android.R.id.selectAll)
            EditAction.COPY -> ic.performContextMenuAction(android.R.id.copy)
            EditAction.CUT -> ic.performContextMenuAction(android.R.id.cut)
            EditAction.PASTE -> ic.performContextMenuAction(android.R.id.paste)
            // Ctrl+Z / Ctrl+Shift+Z: what Android's text boxes (and most apps) take for undo / redo.
            EditAction.UNDO -> key(KeyEvent.KEYCODE_Z, KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON)
            EditAction.REDO -> key(KeyEvent.KEYCODE_Z, KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON)
            EditAction.DELETE -> {
                val selected = ic.getSelectedText(0)
                if (!selected.isNullOrEmpty()) ic.commitText("", 1) else key(KeyEvent.KEYCODE_DEL)
            }
        }
    }

    // ---------------------------------------------------------------- emoji search

    private fun startEmojiSearch() {
        emojiQuery = StringBuilder()
        showKeys()
        if (layoutKind != LayoutKind.ALPHA) { setLayout(LayoutKind.ALPHA); updateLanguageLabels() }
        updateSuggestions()
    }

    private fun endEmojiSearch(backToPanel: Boolean) {
        emojiQuery = null
        if (backToPanel) showPanel(Icon.EMOJI) else updateSuggestions()
    }

    /** A key while searching emoji: true when it went into the query. */
    private fun emojiSearchKey(key: Key): Boolean {
        val q = emojiQuery ?: return false
        when (key.code) {
            Code.SHIFT, Code.LANG, Code.SYMBOLS, Code.SYMBOLS2, Code.SYMBOLS3, Code.ALPHA -> return false
            Code.EMOJI -> { endEmojiSearch(backToPanel = true); return true }
            Code.DELETE -> if (q.isEmpty()) { endEmojiSearch(backToPanel = true); return true } else q.setLength(q.length - 1)
            Code.ENTER -> {
                val first = emojiResults(q.toString()).firstOrNull()
                if (first != null) pickSuggestion(first) else endEmojiSearch(backToPanel = true)
                return true
            }
            Code.SPACE -> if (q.isNotEmpty() && q.last() != ' ') q.append(' ')
            else -> {
                val t = when {
                    key.isSinhalaLetter -> if (shift != ShiftState.OFF) key.shiftText!! else key.label
                    key.text != null -> key.text
                    key.code > 0 -> String(Character.toChars(key.code))
                    else -> return false
                }
                q.append(t.lowercase())
            }
        }
        updateSuggestions()
        return true
    }

    /** Emoji for [query]: by English, Sinhala or Singlish words; Singlish also as Sinhala letters. */
    private fun emojiResults(query: String): List<String> {
        if (query.isBlank()) return emptyList()
        val found = LinkedHashSet(emojiWords.search(query, 30))
        if (sinhala && !wijesekara && query.any { it in 'a'..'z' }) found += emojiWords.search(Singlish.toSinhala(query), 10)
        return found.toList()
    }

    // ---------------------------------------------------------------- password manager (inline autofill)

    /** Bumped for every new response (and when cleared), so a late inflation never shows. */
    private var inlineGeneration = 0

    /**
     * Android 11+: asks the autofill service (Proton Pass, Bitwarden ...) for its logins as chips
     * in our top bar, styled like our own chips. The service draws them in its own process and a
     * tap fills the field through Android: the keyboard never sees the vault or the password.
     *
     * RestrictedApi: setBackground/setPadding/setLayoutMargin are declared on a library-private
     * base class but are public on the style builders (ViewStyle, TextViewStyle ...) that apps
     * use; AOSP's own inline-autofill keyboard sample calls them the same way. Lint can't tell.
     */
    @android.annotation.SuppressLint("RestrictedApi")
    @androidx.annotation.RequiresApi(30)
    override fun onCreateInlineSuggestionsRequest(uiExtras: android.os.Bundle): android.view.inputmethod.InlineSuggestionsRequest? {
        if (!prefs.passwordSuggestions) return null
        if (androidx.autofill.inline.UiVersions.INLINE_UI_VERSION_1 !in androidx.autofill.inline.UiVersions.getVersions(uiExtras)) return null
        val d = resources.displayMetrics.density
        val t = style.theme.withKeyColor(style.keyColor)
        val chipBg = android.graphics.drawable.Icon.createWithResource(this, lk.sihela.keyboard.R.drawable.inline_chip_bg).setTint(t.chip)
        val pad = (10 * d).toInt()
        val ui = androidx.autofill.inline.v1.InlineSuggestionUi.newStyleBuilder()
            .setChipStyle(
                androidx.autofill.inline.common.ViewStyle.Builder()
                    .setBackground(chipBg)
                    .setPadding(pad, 0, pad, 0)
                    .build()
            )
            .setTitleStyle(
                androidx.autofill.inline.common.TextViewStyle.Builder()
                    .setTextColor(t.label)
                    .setTextSize(15f)
                    .setTypeface("sans-serif-medium", android.graphics.Typeface.BOLD)
                    .build()
            )
            .setSubtitleStyle(
                androidx.autofill.inline.common.TextViewStyle.Builder()
                    .setTextColor(t.labelHint)
                    .setTextSize(13f)
                    .setLayoutMargin((6 * d).toInt(), 0, 0, 0)
                    .build()
            )
            .setStartIconStyle(
                androidx.autofill.inline.common.ImageViewStyle.Builder()
                    .setLayoutMargin(0, 0, (6 * d).toInt(), 0)
                    .build()
            )
            .build()
        val styles = androidx.autofill.inline.UiVersions.newStylesBuilder().addStyle(ui).build()
        val h = (HeaderBar.CHIP_HEIGHT_DP * d).toInt()
        val spec = android.widget.inline.InlinePresentationSpec.Builder(
            android.util.Size((60 * d).toInt(), h), android.util.Size((240 * d).toInt(), h),
        ).setStyle(styles).build()
        // The last spec is used for any further suggestions and the pinned one.
        return android.view.inputmethod.InlineSuggestionsRequest.Builder(listOf(spec))
            .setMaxSuggestionCount(3)
            .build()
    }

    @androidx.annotation.RequiresApi(30)
    override fun onInlineSuggestionsResponse(response: android.view.inputmethod.InlineSuggestionsResponse): Boolean {
        val gen = ++inlineGeneration
        val list = response.inlineSuggestions
        // Locked phone: nothing from the password manager, as for codes and copies.
        if (list.isEmpty() || !prefs.passwordSuggestions || phoneLocked() || !::header.isInitialized) {
            clearInlineSuggestions()
            return false
        }
        val h = (HeaderBar.CHIP_HEIGHT_DP * resources.displayMetrics.density).toInt()
        val views = arrayOfNulls<View>(list.size)
        var waiting = list.size
        list.forEachIndexed { i, suggestion ->
            val done: (View?) -> Unit = { v ->
                views[i] = v
                if (--waiting == 0 && gen == inlineGeneration && viewActive) {
                    // Same order as the service gave; its pinned chip (the logo) stays beside the tools.
                    val pinnedAt = list.indices.firstOrNull { list[it].info.isPinned && views[it] != null }
                    val chips = list.indices.filter { it != pinnedAt }.mapNotNull { views[it] }
                    header.setInlineSuggestions(chips, pinnedAt?.let { views[it] })
                }
            }
            runCatching {
                suggestion.inflate(this, android.util.Size(ViewGroup.LayoutParams.WRAP_CONTENT, h), mainExecutor) { v -> done(v) }
            }.onFailure { done(null) }
        }
        return true
    }

    private fun clearInlineSuggestions() {
        inlineGeneration++
        if (::header.isInitialized) header.setInlineSuggestions(emptyList(), null)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        clearInlineSuggestions()
        emojiQuery = null
        // Hidden: no timers left to wake the phone. Opening the keyboard refreshes the strip.
        viewActive = false
        mainHandler.removeCallbacks(refreshLeadingRunnable)
        mainHandler.removeCallbacks(predictRunnable)
        if (openPanel != null && openPanel === voicePanel) { voicePanel?.release(); finishVoiceText() }
        currentInputConnection?.finishComposingText()
        buffer.clear()
        if (::keyboard.isInitialized) keyboard.cancelAll()
        saveLearned()
        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (buffer.isNotEmpty() &&
            (candidatesStart == -1 || newSelStart != candidatesEnd || newSelEnd != candidatesEnd)
        ) {
            // Updates can arrive late, describing the text before our last few edits. Only give up
            // the word when the editor really moved on (cursor elsewhere, text changed or selected).
            if (newSelStart == newSelEnd && resyncComposing()) return
            // The user moved the cursor or the app changed the text: stop composing here.
            buffer.clear()
            currentInputConnection?.finishComposingText()
            updateSuggestions()
        }
        if (buffer.isEmpty()) {
            updateAutoShift()
            // The cursor moved or the text changed: predict for the word now before it.
            if (openPanel == null && newSelStart != oldSelStart) {
                mainHandler.removeCallbacks(predictRunnable)
                mainHandler.postDelayed(predictRunnable, 40)
            }
        }
    }

    private val predictRunnable = Runnable { if (buffer.isEmpty()) updateSuggestions() }

    private fun setEnterKey(info: EditorInfo) {
        keyboard.enterLabel = null
        keyboard.enterIcon = Icon.ENTER
        if ((info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return
        when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_GO -> keyboard.enterLabel = "Go"
            EditorInfo.IME_ACTION_NEXT -> keyboard.enterLabel = "Next"
            EditorInfo.IME_ACTION_DONE -> keyboard.enterLabel = "Done"
            EditorInfo.IME_ACTION_PREVIOUS -> keyboard.enterLabel = "Prev"
            EditorInfo.IME_ACTION_SEARCH -> keyboard.enterIcon = Icon.SEARCH
            EditorInfo.IME_ACTION_SEND -> keyboard.enterIcon = Icon.SEND
        }
    }

    /**
     * True when our composing word is still right before the cursor with nothing selected; marks
     * it as the composing region again in case the app dropped it.
     */
    private fun resyncComposing(): Boolean {
        val ic = currentInputConnection ?: return false
        val text = rendered()
        if (text.isEmpty()) return false
        val cursor: Int
        if (Build.VERSION.SDK_INT >= 31) {
            val st = ic.getSurroundingText(text.length, 0, 0) ?: return false
            if (st.selectionStart != st.selectionEnd || st.offset < 0) return false
            if (st.text.subSequence(0, st.selectionStart).toString() != text) return false
            cursor = st.offset + st.selectionStart
        } else {
            val et = ic.getExtractedText(ExtractedTextRequest().apply { hintMaxChars = 0 }, 0) ?: return false
            if (et.selectionStart != et.selectionEnd || et.startOffset < 0) return false
            if (ic.getTextBeforeCursor(text.length, 0)?.toString() != text) return false
            cursor = et.startOffset + et.selectionStart
        }
        if (cursor < text.length) return false
        ic.setComposingRegion(cursor - text.length, cursor)
        return true
    }

    private var layoutNumberRow: Boolean? = null
    private var layoutWijesekara = false
    /** Sinhala is typed on the Wijesekara layout (a setting) rather than in Singlish. */
    private var wijesekaraPref = false
    private val wijesekara: Boolean get() = sinhala && wijesekaraPref

    /** [slide]: the user turned the page (a key), so the new keys slide in; never on a reset. */
    private fun setLayout(kind: LayoutKind, slide: Boolean = false) {
        // Rebuilding the same layout would cancel a key the finger is still holding.
        if (kind == layoutKind && layoutNumberRow != null &&
            (kind != LayoutKind.ALPHA || (layoutNumberRow == prefs.numberRow && layoutWijesekara == wijesekara))
        ) {
            keyboard.shift = shift
            return
        }
        layoutNumberRow = prefs.numberRow
        layoutWijesekara = wijesekara
        // Into the symbols and on through their pages: from the right; back to the letters: from the left.
        val direction = when {
            !slide -> 0
            kind == LayoutKind.ALPHA && layoutKind.isSymbols -> -1
            kind.isSymbols && (layoutKind == LayoutKind.ALPHA || layoutKind.isSymbols) -> 1
            else -> 0
        }
        layoutKind = kind
        keyboard.showLayout(when (kind) {
            LayoutKind.ALPHA -> if (wijesekara) Layouts.wijesekara(prefs.numberRow) else Layouts.alpha(prefs.numberRow)
            LayoutKind.SYMBOLS -> Layouts.symbols()
            LayoutKind.SYMBOLS2 -> Layouts.symbols2()
            LayoutKind.SYMBOLS3 -> Layouts.symbols3()
            LayoutKind.NUMBER -> Layouts.number()
            LayoutKind.PHONE -> Layouts.phone()
            LayoutKind.DATETIME -> Layouts.datetime()
        }, direction)
        keyboard.shift = shift
    }

    private fun updateLanguageLabels() {
        keyboard.sinhala = sinhala && layoutKind == LayoutKind.ALPHA
        // Not in addresses: a swiped word comes with spaces, which an email or web address can't have.
        keyboard.swipeTyping = prefs.swipeTyping && !password && !emailOrUrl && layoutKind == LayoutKind.ALPHA && !wijesekara
        keyboard.langLabel = if (sinhala) "සිං" else "EN"
        // Nothing is learned in this field (a password, or the app asked): show it, as Gboard does.
        keyboard.spaceLabel = (if (sinhala) "සිංහල" else "English") + if (incognito) " · Private" else ""
        keyboard.invalidate()
        if (::header.isInitialized) header.setLanguage(sinhala)
    }

    // ---------------------------------------------------------------- keys

    override fun onPress(key: Key) {
        if (prefs.vibrate) haptics.key(prefs.vibrationStrength)
        if (prefs.sound) {
            val pack = prefs.soundPack
            val s = keySounds?.takeIf { it.pack == pack } ?: run {
                keySounds?.release()
                KeySounds(this, pack).also { keySounds = it }
            }
            val big = key.code == Code.SPACE || key.code == Code.ENTER || key.code == Code.DELETE
            s.play(if (big) KeySounds.Kind.BIG else KeySounds.Kind.KEY, key.code, prefs.soundVolume)
        }
    }

    private var keySounds: KeySounds? = null

    private val haptics by lazy { Haptics(this) }

    override fun onSlide() {
        if (prefs.vibrate) haptics.tick(prefs.vibrationStrength)
    }

    override fun onKey(key: Key) {
        if (emojiQuery != null && emojiSearchKey(key)) return
        when (key.code) {
            Code.SHIFT -> onShift()
            Code.DELETE -> onDelete()
            Code.ENTER -> onEnter()
            Code.SPACE -> { onSpace(); backToLetters() }
            Code.SYMBOLS -> { commitBuffer(); setLayout(LayoutKind.SYMBOLS, slide = true); updateLanguageLabels() }
            Code.SYMBOLS2 -> { setLayout(LayoutKind.SYMBOLS2, slide = true); updateLanguageLabels() }
            Code.SYMBOLS3 -> { setLayout(LayoutKind.SYMBOLS3, slide = true); updateLanguageLabels() }
            Code.ALPHA -> {
                setLayout(LayoutKind.ALPHA, slide = true)
                updateLanguageLabels()
                updateAutoShift()
            }
            Code.LANG -> toggleLanguage()
            Code.EMOJI -> showPanel(Icon.EMOJI)
            else -> {
                val text = key.text
                when {
                    key.isSinhalaLetter -> onSinhalaKey(if (shift != ShiftState.OFF) key.shiftText!! else key.label)
                    text != null -> commitText(text)
                    else -> onChar(key.code)
                }
            }
        }
    }

    override fun onPopupText(text: String) {
        emojiQuery?.let { it.append(text.lowercase()); updateSuggestions(); return }
        // ? and ! from the full stop's pop-up get the same treatment as a key (smart punctuation).
        when {
            text.length == 1 && text[0] in ".,?!;:" -> onChar(text[0].code)
            wijesekara && layoutKind == LayoutKind.ALPHA && text.any { it in '\u0D80'..'\u0DFF' } -> onSinhalaKey(text)
            sinhala && layoutKind == LayoutKind.ALPHA && popupLatin.containsKey(text) -> onSinhalaForm(text, popupLatin[text])
            else -> commitText(text)
        }
    }

    /** The Singlish for each vowel form in the open long-press pop-up. */
    private val popupLatin = HashMap<String, String?>()

    /**
     * Sinhala mode: a consonant's long-press pop-up has its vowel forms and joined letters
     * (ක කා කැ … ක්‍ය ක්‍ර), plus the key's digit on the top row. Null elsewhere (the key's own).
     */
    private fun sinhalaPopup(key: Key): List<String>? {
        if (!sinhala || layoutKind != LayoutKind.ALPHA) return null
        val consonant: Char = if (wijesekara) {
            if (!key.isSinhalaLetter) return null
            val letter = if (shift != ShiftState.OFF) key.shiftText!! else key.label
            letter.singleOrNull()?.takeIf { SinhalaForms.isConsonant(it) } ?: return null
        } else {
            if (key.code !in 'a'.code..'z'.code) return null
            val letter = if (shift != ShiftState.OFF) key.label.uppercase() else key.label
            Singlish.consonants[letter] ?: return null
        }
        val forms = SinhalaForms.of(consonant)
        popupLatin.clear()
        forms.forEach { popupLatin[it.text] = it.latin }
        val extra = if (wijesekara) key.popup else key.popup.filter { it.length == 1 && it[0].isDigit() }
        return forms.map { it.text } + extra.filter { it !in popupLatin }
    }

    /**
     * A vowel form picked from a pop-up in Singlish mode: its Singlish joins the word being typed
     * when that types exactly the word so far plus the form; otherwise the word ends there.
     */
    private fun onSinhalaForm(form: String, latin: String?) {
        if (wijesekara || latin == null) { commitText(form); return }
        val before = rendered()
        if (buffer.isNotEmpty() && Singlish.toSinhala(buffer.toString() + latin) != before + form) commitBuffer()
        lastSpaceTap = 0
        spaceJustAdded = false
        lastSwipe = null
        lastCorrection = null
        if (buffer.isEmpty()) composePrev = previousWord()
        buffer.append(latin)
        showComposing()
        if (shift == ShiftState.ON) { shift = ShiftState.OFF; autoShifted = false; keyboard.shift = shift }
    }

    /** A Wijesekara key: its Sinhala letter joins the word being typed. */
    private fun onSinhalaKey(s: String) {
        lastSpaceTap = 0
        spaceJustAdded = false
        lastSwipe = null
        lastCorrection = null
        if (buffer.isEmpty()) composePrev = previousWord()
        buffer.append(s)
        showComposing()
        if (shift == ShiftState.ON) {
            shift = ShiftState.OFF
            autoShifted = false
            keyboard.shift = shift
        }
    }

    override fun onOneHanded(action: Int) {
        prefs.oneHanded = if (action == 1) (if (prefs.oneHanded == 1) 2 else 1) else 0
        applyTheme()
    }

    override fun onLongPressAction(code: Int) {
        when (code) {
            Code.LANG -> (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            Code.EMOJI -> showPanel(Icon.EMOJI)
        }
    }

    override fun onCursorMove(steps: Int) {
        commitBuffer()
        lastCorrection = null
        spaceJustAdded = false
        lastSwipe = null
        val keyCode = if (steps < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        repeat(kotlin.math.abs(steps)) { sendDownUpKeyEvents(keyCode) }
    }

    override fun onSwipe(xs: FloatArray, ys: FloatArray) {
        if (emojiQuery != null) return
        val decoder = (if (sinhala) swipeSi else swipeEn) ?: run { buildSwipeWords(); return }
        val ic = currentInputConnection ?: return
        commitBuffer(correct = true)
        lastCorrection = null
        val before = ic.getTextBeforeCursor(1, 0)
        if (!before.isNullOrEmpty() && !before[0].isWhitespace() && before[0] !in "([{\"'/@#") ic.commitText(" ", 1)
        val prev = previousWord()
        val predicted = if (prev != null && prefs.prediction) predictionsFor(prev, 8).toHashSet() else emptySet()
        val user = if (sinhala) userSi else userEn
        val found = runCatching {
            decoder.decode(xs, ys, keyboard.swipeKeys(), 5) { w -> (if (w in predicted) 1.5 else 0.0) + 0.8 * kotlin.math.ln(1.0 + user.count(w)) }
        }.getOrDefault(emptyList())
        if (found.isEmpty()) return
        val words = found.map { w ->
            if (sinhala) w else {
                val fixed = autoCorrect?.apostrophe(w) ?: w
                when (shift) {
                    ShiftState.LOCKED -> fixed.uppercase()
                    ShiftState.ON -> fixed.replaceFirstChar { it.uppercaseChar() }
                    ShiftState.OFF -> fixed
                }
            }
        }.distinct()
        val word = words.first()
        ic.commitText("$word ", 1)
        learn(word)
        learnPair(prev, word)
        lastSwipe = Swiped(word, words)
        spaceJustAdded = true
        lastSpaceTap = 0
        if (shift == ShiftState.ON) { shift = ShiftState.OFF; autoShifted = false; keyboard.shift = shift }
        ++suggestGeneration
        header.showSuggestions(words)
        updateAutoShift()
    }

    /** Backspace right after a swipe deletes the whole swiped word. */
    private fun deleteSwipedWord(): Boolean {
        val s = lastSwipe ?: return false
        lastSwipe = null
        val ic = currentInputConnection ?: return false
        if (ic.getTextBeforeCursor(s.word.length + 1, 0)?.toString() != "${s.word} ") return false
        ic.deleteSurroundingText(s.word.length + 1, 0)
        updateSuggestions()
        updateAutoShift()
        return true
    }

    /** The cursor where a delete swipe started, and the text before it. */
    private var swipeCursor = -1
    private var swipeBefore = ""

    override fun onDeleteSwipe(words: Int) {
        val ic = currentInputConnection ?: return
        if (swipeCursor < 0) {
            commitBuffer()
            lastCorrection = null
            spaceJustAdded = false
            val et = ic.getExtractedText(ExtractedTextRequest().apply { hintMaxChars = 0 }, 0) ?: return
            if (et.startOffset < 0 || et.selectionStart < 0) return
            swipeCursor = et.startOffset + minOf(et.selectionStart, et.selectionEnd)
            swipeBefore = ic.getTextBeforeCursor(2000, 0)?.toString() ?: ""
        }
        var cut = swipeBefore.length
        repeat(words) {
            while (cut > 0 && swipeBefore[cut - 1].isWhitespace()) cut--
            while (cut > 0 && !swipeBefore[cut - 1].isWhitespace()) cut--
        }
        ic.setSelection(swipeCursor - (swipeBefore.length - cut), swipeCursor)
    }

    override fun onDeleteSwipeEnd(delete: Boolean) {
        val ic = currentInputConnection
        val cursor = swipeCursor
        swipeCursor = -1
        swipeBefore = ""
        if (ic == null || cursor < 0) return
        if (delete && !ic.getSelectedText(0).isNullOrEmpty()) ic.commitText("", 1) else ic.setSelection(cursor, cursor)
        updateSuggestions()
        updateAutoShift()
    }

    private fun onChar(code: Int) {
        lastSpaceTap = 0
        val isLetter = code in 'a'.code..'z'.code
        val punctuation = code.toChar() in ".,?!;:"
        val swapSpace = punctuation && spaceJustAdded && buffer.isEmpty() && prefs.smartPunctuation &&
            !emailOrUrl && !fieldIsNumeric && !password
        spaceJustAdded = false
        lastSwipe = null
        if (swapSpace && smartPunctuation(String(Character.toChars(code)))) return
        var ch = String(Character.toChars(code))
        if (isLetter && shift != ShiftState.OFF) ch = ch.uppercase()
        val compose = layoutKind == LayoutKind.ALPHA && isLetter && !password && (sinhala || englishSuggestions)
        if (compose) {
            if (buffer.isEmpty() && !resumeWord()) { composePrev = previousWord(); lastCorrection = null }
            buffer.append(ch)
            showComposing()
        } else {
            val hadWord = buffer.isNotEmpty()
            commitBuffer(correct = punctuation)
            // Digits as key presses, as Android's sendKeyChar and its own keyboard send them: code
            // boxes on web pages and in some apps only move on when they see the key.
            if (ch.length == 1 && ch[0] in '0'..'9') sendDownUpKeyEvents(KeyEvent.KEYCODE_0 + (ch[0] - '0'))
            else currentInputConnection?.commitText(ch, 1)
            val c = lastCorrection
            if (c != null && punctuation && (hadWord || c.tail.isNotEmpty())) c.tail += ch else lastCorrection = null
        }
        if (shift == ShiftState.ON) {
            shift = ShiftState.OFF
            autoShifted = false
            keyboard.shift = shift
        }
        if (!compose) updateAutoShift()
    }

    private fun commitText(text: String) {
        commitBuffer()
        lastCorrection = null
        spaceJustAdded = false
        lastSwipe = null
        currentInputConnection?.commitText(text, 1)
        lastSpaceTap = 0
        if (shift == ShiftState.ON) {
            // A one-shot shift also ends after a long-press character such as É.
            shift = ShiftState.OFF
            autoShifted = false
            keyboard.shift = shift
        }
        updateAutoShift()
    }

    private fun onShift() {
        val now = SystemClock.uptimeMillis()
        val quick = now - lastShiftTap < 350
        shift = when (shift) {
            ShiftState.OFF -> ShiftState.ON
            ShiftState.ON -> if (quick && !autoShifted) ShiftState.LOCKED else ShiftState.OFF
            ShiftState.LOCKED -> ShiftState.OFF
        }
        autoShifted = false
        lastShiftTap = now
        keyboard.shift = shift
    }

    private fun onDelete() {
        lastSpaceTap = 0
        val ic = currentInputConnection ?: return
        spaceJustAdded = false
        if (buffer.isEmpty() && deleteSwipedWord()) return
        if (buffer.isEmpty() && undoCorrection()) return
        lastCorrection = null
        if (buffer.isNotEmpty()) {
            // A joined letter (්‍ය, ්‍ර) is one key, so one delete.
            val n = if (buffer.length >= 3 && buffer[buffer.length - 2] == '\u200D') 3 else 1
            buffer.setLength(buffer.length - n)
            if (buffer.isEmpty()) {
                ic.commitText("", 1)
                updateSuggestions()
                updateAutoShift()
            } else {
                showComposing()
            }
            return
        }
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) ic.commitText("", 1) else sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        updateAutoShift()
    }

    private fun onSpace() {
        val ic = currentInputConnection ?: return
        val hadWord = buffer.isNotEmpty()
        // A swiped word already has its space after it.
        lastSwipe?.let { s ->
            lastSwipe = null
            if (!hadWord && ic.getTextBeforeCursor(s.word.length + 1, 0)?.toString() == "${s.word} ") {
                spaceJustAdded = true
                updateSuggestions()
                return
            }
        }
        commitBuffer(correct = true)
        if (!hadWord) lastCorrection?.let { if (it.tail.isEmpty() || it.tail.last() == ' ') lastCorrection = null }
        val now = SystemClock.uptimeMillis()
        // Never in passwords, addresses or numbers, where ". " would silently change what is typed.
        if (!hadWord && prefs.doubleSpacePeriod && now - lastSpaceTap < 600 && layoutKind == LayoutKind.ALPHA &&
            !password && !emailOrUrl && !fieldIsNumeric
        ) {
            val before = ic.getTextBeforeCursor(2, 0)
            // Sinhala words mostly end in a vowel sign, hal or ං, which aren't "letters" to Java.
            if (before != null && before.length == 2 && before[1] == ' ' &&
                (before[0].isLetterOrDigit() || before[0] in '\u0D80'..'\u0DFF')
            ) {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                lastSpaceTap = 0
                updateAutoShift()
                return
            }
        }
        ic.commitText(" ", 1)
        lastCorrection?.let { it.tail += " " }
        // Typed by the user: punctuation after it stays after the space ("hi !").
        spaceJustAdded = false
        lastSpaceTap = now
        updateAutoShift()
    }

    /**
     * After a space on the numbers and symbols page (or in the emoji panel): back to the letters,
     * as most keyboards do, since the next word is letters. Number, phone and date fields keep
     * their own pad.
     */
    private fun backToLetters() {
        if (!layoutKind.isSymbols) return
        setLayout(LayoutKind.ALPHA, slide = true)
        updateLanguageLabels()
        updateAutoShift()
    }

    private fun onEnter() {
        commitBuffer(correct = true)
        lastCorrection = null
        spaceJustAdded = false
        lastSwipe = null
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val action = info.imeOptions and EditorInfo.IME_MASK_ACTION
        val noAction = (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (!noAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            sendKeyChar('\n')
        }
        updateAutoShift()
    }

    private fun toggleLanguage() {
        // These fields can only take English; switching (and remembering it for the app) would
        // only show Sinhala letters on keys that type English.
        if (englishOnly) return
        commitBuffer()
        sinhala = !sinhala
        if (prefs.perAppLanguage && currentPackage.isNotEmpty() && !startEnglish) prefs.setAppLanguage(currentPackage, sinhala)
        if (layoutKind.isSymbols || layoutKind == LayoutKind.ALPHA) setLayout(LayoutKind.ALPHA)
        shift = ShiftState.OFF
        autoShifted = false
        keyboard.shift = shift
        updateLanguageLabels()
        updateAutoShift()
        updateSuggestions()
    }

    /** Capitalise the first letter of a sentence in English mode (never in Sinhala mode: case changes letters). */
    private fun updateAutoShift() {
        if (!::keyboard.isInitialized || shift == ShiftState.LOCKED) return
        val info = currentInputEditorInfo ?: return
        val want = !sinhala && layoutKind == LayoutKind.ALPHA && prefs.autoCaps && buffer.isEmpty() && !password &&
            (currentInputConnection?.getCursorCapsMode(info.inputType) ?: 0) != 0
        if (want && shift == ShiftState.OFF) {
            shift = ShiftState.ON; autoShifted = true
        } else if (!want && shift == ShiftState.ON && autoShifted) {
            shift = ShiftState.OFF; autoShifted = false
        }
        keyboard.shift = shift
    }

    // ---------------------------------------------------------------- composing & suggestions

    private fun rendered(): String = when {
        wijesekara -> Wijesekara.render(buffer)
        sinhala -> Singlish.toSinhala(buffer)
        else -> buffer.toString()
    }

    private fun showComposing() {
        currentInputConnection?.setComposingText(rendered(), 1)
        updateSuggestions()
    }

    /** The Singlish typed for recent Sinhala words, so typing on after one carries on with it. */
    private val latinOf = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 64
    }

    /**
     * A letter typed right after a word already in the text (backspaced into it, the cursor put at
     * its end, or the app ended our word): that word becomes the word being typed again, so the
     * suggestions and Singlish carry on from all of it ([WordResume]). False: start a new word.
     */
    private fun resumeWord(): Boolean {
        if (buffer.isNotEmpty() || wijesekara || password || layoutKind != LayoutKind.ALPHA) return false
        val ic = currentInputConnection ?: return false
        if (!ic.getSelectedText(0).isNullOrEmpty()) return false
        val before = ic.getTextBeforeCursor(WordResume.MAX + 1, 0)?.toString() ?: return false
        val after = ic.getTextAfterCursor(1, 0)?.firstOrNull()
        val found = WordResume.find(before, after, sinhala) { latinOf[it] } ?: return false
        buffer.append(found.latin)
        if (rendered() != found.word) { buffer.clear(); return false }
        if (!resyncComposing()) {
            // This app doesn't say where the cursor is: put the same word back as the one being typed.
            ic.beginBatchEdit()
            ic.deleteSurroundingText(found.word.length, 0)
            ic.setComposingText(found.word, 1)
            ic.endBatchEdit()
        }
        composePrev = previousWord()
        lastCorrection = null
        lastSwipe = null
        return true
    }

    /** [correct]: the word ends with space or punctuation, so autocorrect may change it. */
    private fun commitBuffer(correct: Boolean = false) {
        if (buffer.isEmpty()) return
        val typed = rendered()
        val fix = if (correct) correctionFor(buffer.toString(), typed) else null
        val word = fix ?: typed
        currentInputConnection?.commitText(word, 1)
        if (sinhala && !wijesekara && fix == null) latinOf[word] = buffer.toString()
        lastCorrection = fix?.let { Correction(typed, it) }
        learn(word)
        learnPair(composePrev, word)
        buffer.clear()
        updateSuggestions()
    }

    private fun learn(word: String, times: Int = 1) {
        if (incognito || !prefs.learnWords) return
        if (word.any { it in '඀'..'෿' }) userSi.learn(word, times)
        else if (word.all { it.isLetter() || it == '\'' }) userEn.learn(word.lowercase(), times)
    }

    /**
     * The word right before the cursor when a single space follows it ("how |"), for next-word
     * prediction; null after punctuation, a new line or two spaces. English words in lower case.
     */
    private fun previousWord(): String? {
        val before = currentInputConnection?.getTextBeforeCursor(48, 0)?.toString() ?: return null
        val text = before.dropLast(if (buffer.isEmpty()) 0 else rendered().length)
        if (text.length < 2 || text.last() != ' ') return null
        val m = Regex("""([\p{L}\p{M}\u0D80-\u0DFF\u200D']+) $""").find(text) ?: return null
        val w = m.groupValues[1].trim('\'')
        if (w.isEmpty()) return null
        return if (w.any { it in '\u0D80'..'\u0DFF' }) w else w.lowercase()
    }

    /** Remembers that [word] followed [prev], so it is predicted next time. Same language only. */
    private fun learnPair(prev: String?, word: String) {
        if (prev == null || incognito || !prefs.learnWords || !prefs.prediction) return
        val si = word.any { it in '\u0D80'..'\u0DFF' }
        if (si != prev.any { it in '\u0D80'..'\u0DFF' }) return
        if (si) pairsSi.learn("$prev $word")
        else if (word.all { it.isLetter() || it == '\'' }) pairsEn.learn("$prev ${word.lowercase()}")
    }

    /** What autocorrect would type instead of [shown] (typed as [latin]), or null. */
    private fun correctionFor(latin: String, shown: String): String? {
        val ac = autoCorrect ?: return null
        if (!wantCorrection() || shown in keptWords) return null
        val fix = runCatching { if (sinhala) ac.sinhala(latin) else ac.english(latin) }.getOrNull()
        return fix?.takeIf { it != shown }
    }

    private fun wantCorrection(): Boolean = !password && layoutKind == LayoutKind.ALPHA && !wijesekara &&
        (if (sinhala) prefs.sinhalaSpelling && !englishOnly && prefs.suggestions else prefs.autocorrect && englishSuggestions)

    /** Backspace right after autocorrect: put back the word as typed (and keep it from now on). */
    private fun undoCorrection(): Boolean {
        val c = lastCorrection ?: return false
        lastCorrection = null
        val ic = currentInputConnection ?: return false
        val expect = c.corrected + c.tail
        if (ic.getTextBeforeCursor(expect.length, 0)?.toString() != expect) return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(expect.length, 0)
        ic.commitText(c.original + c.tail.dropLast(1), 1)
        ic.endBatchEdit()
        keptWords += c.original
        // Put back on purpose: saved now, not after a second time.
        learn(c.original, UserWords.SAVED)
        updateSuggestions()
        updateAutoShift()
        return true
    }

    /** "word |" + "." -> "word. |". False if the space isn't there any more. */
    private fun smartPunctuation(mark: String): Boolean {
        val ic = currentInputConnection ?: return false
        if (ic.getTextBeforeCursor(1, 0)?.toString() != " ") return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(1, 0)
        ic.commitText("$mark ", 1)
        ic.endBatchEdit()
        lastCorrection?.let { it.tail = it.tail.dropLast(1) + mark + " " }
        spaceJustAdded = true
        lastSpaceTap = 0
        if (shift == ShiftState.ON) { shift = ShiftState.OFF; autoShifted = false; keyboard.shift = shift }
        updateSuggestions()
        updateAutoShift()
        return true
    }

    /**
     * Press and hold on a suggestion the keyboard learned (a misspelling, a one-off): forget it,
     * along with the word pairs it is in, so it isn't suggested or kept from autocorrect again.
     * Words from the bundled dictionary stay.
     */
    private fun forgetWord(word: String): Boolean {
        val si = word.any { it in '\u0D80'..'\u0DFF' }
        val key = if (si) word else word.lowercase()
        val words = if (si) userSi else userEn
        val pairs = if (si) pairsSi else pairsEn
        val learned = words.count(key) > 0
        val inPairs = pairs.forgetMatching { it.endsWith(" $key") || it.startsWith("$key ") }
        if (!learned && !inPairs && word !in keptWords) return false
        words.forget(key)
        keptWords -= word
        if (!background.isShutdown) background.execute { words.save(); pairs.save() }
        if (prefs.vibrate) haptics.key(prefs.vibrationStrength)
        header.dropWord(word)
        android.widget.Toast.makeText(this, "Forgot “$word”", android.widget.Toast.LENGTH_SHORT).show()
        return true
    }

    private fun pickSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        if (emojiQuery != null) {
            ic.commitText(word, 1)
            if (!incognito) prefs.addRecentEmoji(word)
            endEmojiSearch(backToPanel = true)
            return
        }
        val sc = shortcutShown
        if (sc != null && sc.first == word && buffer.isNotEmpty()) {
            // A text shortcut: the trigger (with the symbols before it) becomes the whole text.
            shortcutShown = null
            ic.beginBatchEdit()
            ic.setComposingText("", 1)
            ic.finishComposingText()
            if (sc.second.second > 0) ic.deleteSurroundingText(sc.second.second, 0)
            ic.commitText(sc.second.first.text + " ", 1)
            ic.endBatchEdit()
            buffer.clear()
            lastCorrection = null
            lastSwipe = null
            spaceJustAdded = true
            updateSuggestions()
            updateAutoShift()
            return
        }
        if (word in emojiSuggested && buffer.isNotEmpty()) {
            // An emoji for the word: the word stays (as space would type it) and the emoji follows.
            emojiSuggested = emptySet()
            commitBuffer(correct = true)
            lastCorrection = null
            ic.commitText(" $word ", 1)
            if (!incognito) prefs.addRecentEmoji(word)
            spaceJustAdded = true
            updateSuggestions()
            updateAutoShift()
            return
        }
        lastCorrection = null
        val swiped = lastSwipe
        if (swiped != null && buffer.isEmpty() && ic.getTextBeforeCursor(swiped.word.length + 1, 0)?.toString() == "${swiped.word} ") {
            // Another word the swipe could have meant: swap it in.
            ic.beginBatchEdit()
            ic.deleteSurroundingText(swiped.word.length + 1, 0)
            ic.commitText("$word ", 1)
            ic.endBatchEdit()
            learn(word)
            lastSwipe = Swiped(word, swiped.options)
            spaceJustAdded = true
            header.showSuggestions(listOf(word) + swiped.options.filter { it != word })
            return
        }
        lastSwipe = null
        val prev = if (buffer.isEmpty()) previousWord() else composePrev
        ic.commitText(word, 1)
        learn(word)
        learnPair(prev, word)
        buffer.clear()
        ic.commitText(" ", 1)
        spaceJustAdded = true
        updateSuggestions()
        updateAutoShift()
    }

    // ---------------------------------------------------------------- writing tools

    /** The text the writing tools work on: the selection, or else everything in the box. */
    private class AiText(
        val text: String,
        /** Absolute range in the editor, or -1 when the editor didn't say. */
        val start: Int, val end: Int,
        val selected: Boolean,
        /** Without a range: characters before and after the cursor. */
        val before: Int, val after: Int,
    )

    private fun captureAiText(): AiText? {
        val ic = currentInputConnection ?: return null
        commitBuffer()
        val et = runCatching { ic.getExtractedText(ExtractedTextRequest().apply { hintMaxChars = 20_000 }, 0) }.getOrNull()
        val full = et?.text?.toString()
        if (et != null && full != null && et.startOffset >= 0 && et.selectionStart >= 0) {
            val a = minOf(et.selectionStart, et.selectionEnd).coerceIn(0, full.length)
            val b = maxOf(et.selectionStart, et.selectionEnd).coerceIn(0, full.length)
            return if (a != b) AiText(full.substring(a, b), et.startOffset + a, et.startOffset + b, true, 0, 0)
            else AiText(full, et.startOffset, et.startOffset + full.length, false, 0, 0)
        }
        val sel = ic.getSelectedText(0)?.toString()
        if (!sel.isNullOrEmpty()) return AiText(sel, -1, -1, true, 0, 0)
        val before = ic.getTextBeforeCursor(5000, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(5000, 0)?.toString().orEmpty()
        return AiText(before + after, -1, -1, false, before.length, after.length)
    }

    /**
     * The online (Gemini) writing tools are used: turned on, with a key saved, and never in a
     * private (incognito) field, whose text must not leave the phone.
     */
    private fun aiOnline(): Boolean = prefs.aiOnline && !incognito && GeminiKey.has(this)

    private fun writingNote(t: AiText?): String {
        val online = aiOnline()
        return when {
            t == null || t.text.isBlank() -> if (online) "Type or select some text first." else "Type or select some English text first."
            online && t.selected -> "Works on the text you selected. Sent to Google's Gemini."
            online -> "Works on all the text in this box. Sent to Google's Gemini."
            t.selected -> "Works on the text you selected. English only."
            prefs.aiOnline && incognito -> "Private field: uses the on-device AI. English only."
            else -> "Works on all the text in this box. English only."
        }
    }

    /** Why [task] can't run on [t], or null when it can. */
    private fun writingProblem(task: AiTask, t: AiText?, online: Boolean): String? {
        val text = t?.text?.trim().orEmpty()
        if (online) return when {
            text.isEmpty() -> "Type or select some text first, then open the writing tools."
            task == AiTask.Summarise && text.length < 120 -> "That's already short. Summarise works on a few sentences or more."
            text.length > Gemini.MAX_CHARS -> "That's too long. Select up to ${Gemini.MAX_CHARS} characters and try again."
            else -> null
        }
        return when {
            text.isEmpty() -> "Type or select some English text first, then open the writing tools."
            text.any { it in '\u0D80'..'\u0DFF' } -> "The on-device AI works with English text only. For Sinhala and Singlish, turn on online mode in the සිhela app, under Writing tools."
            // The summariser itself refuses shorter texts, so say how far off this one is.
            // Counted in characters, as the summariser does (a word count can look long enough).
            task == AiTask.Summarise && text.length < MlKitWritingEngine.SUMMARY_MIN_CHARS ->
                "Summarise needs at least ${MlKitWritingEngine.SUMMARY_MIN_CHARS} characters. This has ${text.length}: add a sentence or two."
            task != AiTask.Summarise && text.length > 1000 -> "That's too long for ${task.title}. Select up to about 150 words and try again."
            else -> null
        }
    }

    /** The text the last tool ran on, so Replace never overwrites something newer. */
    private var aiSource: String? = null

    /** A job running in [AiRunActivity] for the app being typed in; answered when we're back. */
    private var relayJob: AiRelay.Job? = null
    /** When [relayJob]'s answer was first shown (0 = not yet); see [RELAY_RESHOW_MS]. */
    private var relayShownAt = 0L

    /** The user moved on from the answer (or started again): never put it back. */
    private fun dropRelay() {
        relayJob = null
        relayShownAt = 0L
    }

    private fun runWritingTool(task: AiTask) {
        val panel = aiPanel ?: return
        val t = captureAiText()
        val online = aiOnline()
        panel.online = online
        writingProblem(task, t, online)?.let { panel.showMessage(task, it); return }
        aiSource = t!!.text
        panel.showWorking(task)
        if (online) {
            val key = GeminiKey.get(this)
            if (key == null) {
                panel.showMessage(task, "Your Gemini key can't be read on this phone. Add it again in the සිhela app, under Writing tools.")
                return
            }
            onlineWriting?.cancel()
            onlineExecutorStarted = true
            val engine = GeminiWritingEngine(
                key, Gemini.candidates(prefs.geminiModel, prefs.geminiModels), background = onlineExecutor,
            )
            onlineWriting = engine
            engine.run(task, t.text.trim(), onProgress = {}, onDone = { r ->
                if (onlineWriting !== engine || aiPanel?.isWorking != true) return@run
                r.fold(
                    onSuccess = { panel.showResult(task, it.options) },
                    onFailure = { panel.showMessage(task, it.message ?: "The AI couldn't do that. Try again.") },
                )
            })
            return
        }
        if (currentPackage != packageName) {
            // Android's on-device AI only answers the app on screen, never a keyboard: a
            // see-through screen of ours asks it, then closes, and the answer shows here.
            val job = AiRelay.Job(task, t.text.trim(), currentPackage)
            AiRelay.job = job
            relayJob = job
            relayShownAt = 0L
            AiRelay.onFinished = { mainHandler.post { showRelayResult() } }
            runCatching {
                startActivity(
                    Intent(this, AiRunActivity::class.java).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_MULTIPLE_TASK,
                    ),
                )
            }.onFailure {
                relayJob = null
                panel.showMessage(task, "Couldn't start the writing tools. Try again.")
                return
            }
            // Android can refuse to open the screen without saying so (the call above doesn't
            // fail): don't leave the spinner turning for ever.
            mainHandler.postDelayed({
                if (relayJob === job && !job.started && !job.finished) {
                    job.cancelled = true
                    relayJob = null
                    if (AiRelay.job === job) AiRelay.job = null
                    if (aiPanel?.isWorking == true) aiPanel?.showMessage(task, "Android didn't let the writing tools open. Tap Try again.")
                }
            }, RELAY_START_MS)
            return
        }
        val engine = writing ?: MlKitWritingEngine(this).also { writing = it }
        engine.run(task, t.text.trim(),
            onProgress = { if (aiPanel?.isWorking == true) panel.showWorking(task, it) },
            onDone = { r ->
                r.fold(
                    onSuccess = { panel.showResult(task, it.options) },
                    onFailure = { panel.showMessage(task, it.message ?: "The AI couldn't do that. Try again.") },
                )
            })
    }

    /** Back in the app after [AiRunActivity]: show its answer in place of the keys. */
    private fun showRelayResult() {
        val job = relayJob ?: return
        val now = SystemClock.uptimeMillis()
        if (relayShownAt != 0L && now - relayShownAt > RELAY_RESHOW_MS) { dropRelay(); return }
        // viewActive rather than isInputViewShown: while onStartInputView runs Android still reports
        // the keyboard as hidden, and the answer that arrived meanwhile was then never shown.
        if (!job.finished || job.packageName != currentPackage || !viewActive || !::content.isInitialized) return
        // Kept for a moment rather than dropped: the answer often arrives while the writing tools'
        // screen is still closing, and Android then starts the input again, which shows the keys
        // (seen on a Galaxy S25 Ultra). onStartInputView calls this again and the answer comes back.
        if (relayShownAt == 0L) relayShownAt = now
        if (AiRelay.job === job) AiRelay.job = null
        if (job.cancelled) {
            dropRelay()
            if (openPanel === aiPanel) aiPanel?.showMenu(writingNote(captureAiText()))
            return
        }
        if (openPanel !== aiPanel || aiPanel == null) showPanel(Icon.SPARKLE)
        val panel = aiPanel ?: return
        job.result?.fold(
            onSuccess = { panel.showResult(job.task, it.options) },
            onFailure = { panel.showMessage(job.task, it.message ?: "The AI couldn't do that. Try again.") },
        )
    }

    /** Voice typing: [text] heard so far (or, when [final], the words to keep). */
    private fun voiceText(text: String, final: Boolean) {
        val ic = currentInputConnection ?: return
        if (text.isEmpty()) {
            if (voicePrefix != null) ic.setComposingText("", 1)
            voicePrefix = null
            return
        }
        val prefix = voicePrefix ?: run {
            val before = ic.getTextBeforeCursor(1, 0)
            (if (!before.isNullOrEmpty() && !before[0].isWhitespace()) " " else "").also { voicePrefix = it }
        }
        if (final) {
            ic.commitText(prefix + text, 1)
            voicePrefix = null
            if (!incognito && prefs.learnWords) text.split(' ').forEach { if (it.isNotBlank()) learn(it) }
        } else {
            ic.setComposingText(prefix + text, 1)
        }
    }

    /** Keeps whatever was heard so far (the panel is closing or the user deletes). */
    private fun finishVoiceText() {
        if (voicePrefix != null) currentInputConnection?.finishComposingText()
        voicePrefix = null
    }

    private fun copyText(text: String) {
        clipManager.setPrimaryClip(ClipData.newPlainText("Writing tools", text))
        // Android 13 and newer confirm copies themselves.
        if (Build.VERSION.SDK_INT < 33) android.widget.Toast.makeText(this, "Copied", android.widget.Toast.LENGTH_SHORT).show()
    }

    /** Puts [result] in place of the text the tool worked on, if that text is still there. */
    private fun replaceWithAi(result: String) =
        replaceCaptured(result, aiSource) {
            aiPanel?.showMessage(null, "The text in the box changed after the tool ran. Open the writing tools again to use the new text.")
        }

    /** The text "Convert" worked on, so Replace never overwrites something newer. */
    private var convertSource: String? = null

    private fun convertNote(t: AiText?): String = when {
        t == null || t.text.isBlank() -> "Type or select some text first."
        t.selected -> "Converts the text you selected."
        else -> "Converts all the text in this box."
    }

    private fun convertText(toSinhala: Boolean) {
        val panel = convertPanel ?: return
        val t = captureAiText()
        if (t == null || t.text.isBlank()) { panel.showMessage("Type or select some text first, then convert it."); return }
        val si = siWords
        val en = enWords
        if (toSinhala && (si == null || en == null)) { panel.showMessage("The dictionary is still loading. Try again in a moment."); return }
        val out = if (toSinhala) Converter(si!!, en!!).toSinhala(t.text) else Converter.toSinglish(t.text)
        if (out == t.text) { panel.showMessage(if (toSinhala) "There's no Singlish to convert here." else "There's no Sinhala to convert here."); return }
        convertSource = t.text
        panel.showResult(out)
    }

    /** Puts [result] in place of the text a tool worked on ([source]), if that text is still there. */
    private fun replaceCaptured(result: String, source: String?, changed: (String) -> Unit) {
        val ic = currentInputConnection ?: return
        val t = captureAiText()
        if (t == null || t.text != source) {
            changed("The text in the box changed. Open the tool again to use the new text.")
            return
        }
        ic.beginBatchEdit()
        ic.finishComposingText()
        when {
            t.start >= 0 -> { ic.setSelection(t.start, t.end); ic.commitText(result, 1) }
            t.selected -> ic.commitText(result, 1)
            else -> { ic.deleteSurroundingText(t.before, t.after); ic.commitText(result, 1) }
        }
        ic.endBatchEdit()
        showKeys()
        updateAutoShift()
    }

    // ---------------------------------------------------------------- clipboard

    private fun onClipChanged() {
        val clip = runCatching { clipManager.primaryClip }.getOrNull() ?: return
        if (clip.itemCount == 0) return
        val extras = clip.description.extras
        // Password managers mark copies as sensitive; never store or show those.
        val sensitive = extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true ||
            (Build.VERSION.SDK_INT >= 33 && extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true)
        if (sensitive) return
        val text = clip.getItemAt(0).coerceToText(this)?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return
        onCopiedText(text)
        // Old clips go on every copy, not only when the panel opens. Copied codes are offered
        // once as a chip but never kept in the history.
        clipHistory.prune(prefs.clipRetentionHours * 3_600_000L)
        if (prefs.clipboardHistory && OtpExtractor.bareCode(text) == null) clipHistory.add(text)
        recentClip = text
        recentClipAt = SystemClock.uptimeMillis()
        clipboardPanel?.takeIf { it === openPanel }?.refresh()
        refreshLeading()
    }

    /** Hook for other features that look at copied text (OTP detection). */
    private fun onCopiedText(text: String) {
        if (prefs.otpFromClipboard) OtpIntake.processClipboard(this, text)
    }

    /** Chips in front of the toolbar / suggestions. */
    private fun leadingChips(): List<HeaderBar.Chip> {
        val chips = ArrayList<HeaderBar.Chip>()
        if (locked) {
            locked = phoneLocked()
            if (locked) return chips
            header.setTools(toolbarTools())
        }
        emojiQuery?.let { q ->
            val text = q.toString()
            chips += HeaderBar.Chip(
                text = if (text.isEmpty()) "Search emoji" else text,
                icon = Icon.SEARCH,
                accent = true,
                description = if (text.isEmpty()) "Search emoji: type a word" else "Searching emoji for $text",
                onClick = {},
                onClose = { endEmojiSearch(backToPanel = true) },
            )
            return chips
        }
        var refreshIn = Long.MAX_VALUE // when a chip expires, refresh the header
        val otp = OtpStore.current()
        if (otp != null) {
            chips += HeaderBar.Chip(
                text = "${otp.code} · ${otp.source}",
                icon = Icon.KEY,
                accent = true,
                description = "Insert code ${otp.code.toCharArray().joinToString(" ")} from ${otp.source}",
                onClick = { insertOtp(otp) },
                onClose = { OtpStore.clear() },
                shortText = otp.code,
            )
            refreshIn = otp.time + OtpStore.VALID_MS - System.currentTimeMillis()
        }
        val clip = recentClip
        val clipIsTheOtp = otp != null && clip != null && OtpExtractor.bareCode(clip) == otp.code
        if (clip != null && prefs.pasteChip && !clipIsTheOtp && buffer.isEmpty() && SystemClock.uptimeMillis() - recentClipAt < PASTE_CHIP_MS) {
            chips += HeaderBar.Chip(
                text = clip.replace('\n', ' ').take(28),
                icon = Icon.CLIPBOARD,
                accent = false,
                description = "Paste copied text",
                onClick = { recentClip = null; pasteChip(clip); refreshLeading() },
            )
            refreshIn = minOf(refreshIn, PASTE_CHIP_MS - (SystemClock.uptimeMillis() - recentClipAt))
        }
        mainHandler.removeCallbacks(refreshLeadingRunnable)
        if (refreshIn != Long.MAX_VALUE) mainHandler.postDelayed(refreshLeadingRunnable, refreshIn.coerceAtLeast(500L) + 300)
        return chips
    }

    private fun insertOtp(otp: OtpStore.Otp) {
        typeCode(otp.code)
        OtpStore.clear()
        if (prefs.otpCleanup) otp.notificationKey?.let { OtpNotificationListener.dismiss(it) }
    }

    /** A copied code is typed like one from an SMS, so it also fills one-digit code boxes. */
    private fun pasteChip(clip: String) {
        val t = clip.trim()
        if (t.length in 4..8 && t.all { it in '0'..'9' }) typeCode(t) else commitText(clip)
    }

    /**
     * Types [code] as a person would, a digit at a time ([OtpTyper]). Pasting it whole filled only
     * one box of the one-digit code boxes many banking apps use, and left the others empty.
     */
    private fun typeCode(code: String) {
        commitBuffer()
        lastCorrection = null
        spaceJustAdded = false
        otpTyper.start(code, currentInputEditorInfo?.packageName ?: "")
        updateAutoShift()
    }

    /** One character into the field that has the focus now. Digits go as key presses, as Android's [sendKeyChar] does, so apps that watch keys see them too. */
    private fun typeCodeChar(c: Char) {
        if (c in '0'..'9') sendDownUpKeyEvents(KeyEvent.KEYCODE_0 + (c - '0'))
        else currentInputConnection?.commitText(c.toString(), 1)
    }

    private fun refreshLeading() {
        if (!::header.isInitialized) return
        // A copy or a code while the keyboard is hidden: nothing to redraw and no expiry timer
        // to keep; onStartInputView shows the chips when the keyboard opens.
        if (!viewActive) { mainHandler.removeCallbacks(refreshLeadingRunnable); return }
        header.setLeading(leadingChips())
    }

    /**
     * Android sometimes drops the notification listener (after the app is updated, or when the
     * phone is low on memory) and only reconnects it later, so codes from notifications stop
     * arriving. Opening the keyboard asks for it back; once connected it reads the notifications
     * already showing, so a code that came in meanwhile appears too. At most once a minute.
     */
    private fun reconnectOtpListener() {
        if (!prefs.otpFromNotifications || OtpNotificationListener.isConnected) return
        val now = SystemClock.uptimeMillis()
        if (listenerRebindAt != 0L && now - listenerRebindAt < 60_000L) return
        listenerRebindAt = now
        OtpNotificationListener.sync(this)
    }

    private fun updateSuggestions() {
        if (!::header.isInitialized) return
        refreshLeading()
        val generation = ++suggestGeneration
        emojiQuery?.let { q ->
            val found = emojiResults(q.toString())
            if (found.isEmpty()) header.showToolbar() else header.showSuggestions(found)
            return
        }
        if (buffer.isEmpty()) {
            val s = lastSwipe
            if (s != null && currentInputConnection?.getTextBeforeCursor(s.word.length + 1, 0)?.toString() == "${s.word} ") {
                header.showSuggestions(listOf(s.word) + s.options.filter { it != s.word })
                return
            }
            lastSwipe = null
            showPredictions(generation)
            return
        }
        val s = suggester
        val typed = buffer.toString()
        val literal = rendered()
        val now: List<String>? = when {
            password -> emptyList()
            s == null -> listOf(literal)
            sinhala && !prefs.suggestions -> listOf(literal)
            !sinhala && !englishSuggestions -> emptyList()
            else -> null
        }
        if (now != null) {
            if (now.isEmpty()) header.showToolbar() else header.showSuggestions(now)
            return
        }
        val inSinhala = sinhala
        val script = wijesekara
        val prev = composePrev
        val ac = if (wantCorrection() && literal !in keptWords) autoCorrect else null
        val emojiOn = prefs.emojiSuggestions
        // A text shortcut: the characters just before the word (the @ of @addr) count too.
        val shortcut = if (password || shortcutList.isEmpty()) null else {
            val before = currentInputConnection?.getTextBeforeCursor(40, 0)?.toString().orEmpty().dropLast(literal.length)
            Shortcuts.match(shortcutList, before, typed)
        }
        if (suggestExecutor.isShutdown) return
        suggestExecutor.execute {
            val boost = if (prev != null && prefs.prediction) predictionsFor(prev, 8) else emptyList()
            var list = runCatching {
                when {
                    script -> s!!.sinhalaScript(literal, boost = boost)
                    inSinhala -> s!!.sinhala(typed, boost = boost)
                    else -> s!!.english(typed, boost = boost)
                }
            }.getOrElse { listOf(literal) }
            // What space will type goes first (in bold); what was typed stays next to it.
            val fix = ac?.let { runCatching { if (inSinhala) it.sinhala(typed) else it.english(typed) }.getOrNull() }
            if (fix != null && fix != literal) list = listOf(fix) + list.filter { it != fix }
            // Chat shorthand (mn, ekk, dn): the Sinhala word right after what space types.
            if (!script) Shorthand.lookup(typed)?.let { word ->
                if (word !in list) list = list.take(1) + word + list.drop(1)
            }
            // An English word typed in Sinhala mode (phone): keep it in English with one tap, so it
            // sits third at most instead of at the end, where the strip scrolled it out of sight.
            if (inSinhala && !script) {
                val at = list.indexOf(typed)
                if (at > 2) list = list.take(2) + typed + list.drop(2).filter { it != typed }
            }
            // An emoji for the word (love → ❤️, ආදරෙයි / adarei → ❤️, sparkles → ✨), fourth at most.
            val emoji = if (!emojiOn) emptyList() else
                listOf(typed, literal, list.firstOrNull().orEmpty()).firstNotNullOfOrNull { w -> emojiWords.forWord(w, 1).takeIf { it.isNotEmpty() } }.orEmpty()
            if (emoji.isNotEmpty()) list = list.take(3) + emoji + list.drop(3).filter { it !in emoji }
            // The shortcut's text right after what space types (one line, shortened, in the strip).
            val shortcutLabel = shortcut?.first?.text?.replace('\n', ' ')?.let { if (it.length > 40) it.take(39) + "…" else it }
            if (shortcutLabel != null) list = list.take(1) + shortcutLabel + list.drop(1).filter { it != shortcutLabel }
            mainHandler.post {
                // Only the newest lookup may change the strip.
                if (generation != suggestGeneration || buffer.isEmpty()) return@post
                emojiSuggested = emoji.toSet()
                shortcutShown = if (shortcut != null && shortcutLabel != null) shortcutLabel to shortcut else null
                if (list.isEmpty()) header.showToolbar() else header.showSuggestions(list)
            }
        }
    }

    private fun predictionsFor(prev: String, limit: Int): List<String> =
        if (prev.any { it in '\u0D80'..'\u0DFF' }) nextSi.after(prev, pairsSi, limit)
        else nextEn.after(prev, pairsEn, limit)

    /** With nothing being typed: the words likely to come next, or the toolbar. */
    private fun showPredictions(generation: Int) {
        val prev = if (prefs.prediction && !password && layoutKind == LayoutKind.ALPHA && openPanel == null &&
            (if (sinhala) prefs.suggestions else englishSuggestions)
        ) previousWord() else null
        if (prev == null || suggestExecutor.isShutdown) { header.showToolbar(); return }
        val capital = shift != ShiftState.OFF
        suggestExecutor.execute {
            val list = runCatching { predictionsFor(prev, 3) }.getOrDefault(emptyList())
                .map { w -> if (capital && w.first().isLowerCase()) w.replaceFirstChar { it.uppercaseChar() } else w }
            mainHandler.post {
                if (generation != suggestGeneration || buffer.isNotEmpty()) return@post
                header.showPredictions(list)
            }
        }
    }
}
