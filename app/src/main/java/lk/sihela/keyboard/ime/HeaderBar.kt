package lk.sihela.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The strip above the keys. The EN | සිං language switch always sits on the left, followed by
 * any pinned tools (emoji), which stay put whatever else shows. After them come optional
 * "leading" chips (OTP code, recent clip) and then either the other tools (clipboard,
 * settings ...) or the word suggestions.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class HeaderBar(context: Context) : LinearLayout(context) {

    /** A toolbar button. A [pinned] one sits next to the language switch and never hides. */
    class Tool(val icon: Icon, val description: String, val pinned: Boolean = false, val onClick: () -> Unit)

    /** A highlighted chip shown before the toolbar or suggestions. */
    class Chip(
        val text: String,
        val icon: Icon?,
        val accent: Boolean,
        val description: String,
        val onClick: () -> Unit,
        val onClose: (() -> Unit)? = null,
        /** Shown instead of [text] when the tool buttons leave little room (e.g. just the code). */
        val shortText: String? = null,
    )

    var theme: KeyboardTheme = KeyboardTheme.FROST
        set(v) { field = v; applyTheme() }

    var onSuggestion: ((index: Int, word: String) -> Unit)? = null
    var onHide: (() -> Unit)? = null
    /** Tap on the language switch. */
    var onLanguage: (() -> Unit)? = null
    /** Long press on the language switch (opens Android's keyboard picker). */
    var onLanguageLongPress: (() -> Unit)? = null

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    private val scroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        isFillViewport = true
        overScrollMode = OVER_SCROLL_NEVER
    }
    private val row = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    /** Pinned tools, right after the language switch. */
    private val pinnedBox = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    /** The tool buttons sit outside the scrolling part, so chips can never push them away. */
    private val toolsBox = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val hideButton = ImageView(context)
    /** Where the last finger went down on the language switch, to tell which half was tapped. */
    private var langTouchX = -1f
    private var langEnabled = true
    private val langSwitch = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val langSi = langSegment("සිං")
    private val langEn = langSegment("EN")
    private var sinhala = true

    private var tools: List<Tool> = emptyList()
    private var leading: List<Chip> = emptyList()
    private var words: List<String> = emptyList()
    /** [words] are next-word predictions: none in bold; the hide button stays. */
    private var predictive = false
    /** Toolbar icons highlighted as "open" (e.g. emoji panel showing). */
    private var activeTool: Icon? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        scroll.addView(row, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        langSwitch.addView(langEn, LayoutParams(dp(42f), LayoutParams.MATCH_PARENT))
        langSwitch.addView(langSi, LayoutParams(dp(42f), LayoutParams.MATCH_PARENT))
        langSwitch.setPadding(dp(3f), dp(3f), dp(3f), dp(3f))
        // Each half picks its own language; tapping the side that is already on does nothing.
        // A click without a touch (TalkBack double-tap) toggles.
        langSwitch.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) langTouchX = e.x
            false
        }
        langSwitch.setOnClickListener {
            val x = langTouchX
            langTouchX = -1f
            if (!langEnabled) return@setOnClickListener
            val wantSinhala = when {
                x < 0f -> !sinhala
                else -> {
                    val enOnLeft = langSwitch.layoutDirection == View.LAYOUT_DIRECTION_LTR
                    (x < langSwitch.width / 2f) != enOnLeft
                }
            }
            if (wantSinhala != sinhala) onLanguage?.invoke()
        }
        langSwitch.setOnLongClickListener { onLanguageLongPress?.invoke(); onLanguageLongPress != null }
        addView(langSwitch, LayoutParams(LayoutParams.WRAP_CONTENT, dp(34f)).apply { marginStart = dp(8f); marginEnd = dp(2f) })
        addView(pinnedBox, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        addView(scroll, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        addView(toolsBox, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        hideButton.setPadding(dp(11f), dp(11f), dp(11f), dp(11f))
        hideButton.contentDescription = "Hide keyboard"
        hideButton.setOnClickListener { onHide?.invoke() }
        addView(hideButton, LayoutParams(dp(46f), LayoutParams.MATCH_PARENT))
        applyTheme()
    }

    val heightPx: Int get() = dp(46f)

    /**
     * On a narrow screen a chip may not fit beside the tools. Then the tools step aside, the
     * first ones first, so the settings button next to hide is the last to go.
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (words.isNotEmpty() || leading.isEmpty()) return
        var i = 0
        while (i < toolsBox.childCount && row.measuredWidth > scroll.measuredWidth) {
            toolsBox.getChildAt(i).visibility = View.GONE
            i++
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }

    fun setTools(list: List<Tool>) { tools = list; rebuild() }

    fun setActiveTool(icon: Icon?) { activeTool = icon; rebuild() }

    fun setLeading(chips: List<Chip>) { leading = chips; rebuild() }

    fun showSuggestions(list: List<String>) { words = list; predictive = false; rebuild() }

    /** Words that may come next, in place of the tools (the hide button stays). */
    fun showPredictions(list: List<String>) {
        if (list.isEmpty()) { showToolbar(); return }
        if (predictive && words == list) return
        words = list; predictive = true; rebuild()
    }

    fun showToolbar() { if (words.isNotEmpty()) { words = emptyList(); predictive = false; rebuild() } }

    /** Shows which language the keyboard types. */
    fun setLanguage(sinhala: Boolean) {
        this.sinhala = sinhala
        styleLanguageSwitch()
    }

    /** Off in fields that can only take English (passwords, email, numbers): shown dimmed. */
    fun setLanguageEnabled(enabled: Boolean) {
        langEnabled = enabled
        langSwitch.alpha = if (enabled) 1f else 0.4f
        styleLanguageSwitch()
    }

    private fun langSegment(label: String) = TextView(context).apply {
        text = label
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        isClickable = false
        isDuplicateParentStateEnabled = true
    }

    private fun styleLanguageSwitch() {
        langSwitch.background = GradientDrawable().apply {
            cornerRadius = dp(17f).toFloat()
            setColor(theme.chip)
        }
        for ((view, on) in listOf(langEn to !sinhala, langSi to sinhala)) {
            view.background = if (on) GradientDrawable().apply {
                cornerRadius = dp(14f).toFloat()
                colors = intArrayOf(theme.accent, theme.accentEnd)
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
            } else null
            view.setTextColor(if (on) theme.onAccent else theme.labelHint)
        }
        langSwitch.contentDescription = when {
            !langEnabled -> "Typing English. This field only takes English."
            sinhala -> "Typing Sinhala. Double-tap for English."
            else -> "Typing English. Double-tap for Sinhala."
        } + " Press and hold to switch keyboards."
    }

    private fun applyTheme() {
        // Transparent: the keyboard root draws the shared background behind header and keys.
        background = null
        hideButton.setImageDrawable(IconDrawable(Icon.HIDE, theme.label))
        styleLanguageSwitch()
        rebuild()
    }

    private fun rebuild() {
        row.removeAllViews()
        toolsBox.removeAllViews()
        pinnedBox.removeAllViews()
        tools.filter { it.pinned }.forEach { pinnedBox.addView(toolView(it)) }
        leading.forEach { row.addView(chipView(it)) }
        val toolbar = words.isEmpty()
        if (toolbar) tools.filterNot { it.pinned }.forEach { toolsBox.addView(toolView(it)) }
        words.forEachIndexed { i, w ->
            if (i > 0 || leading.isNotEmpty()) row.addView(divider())
            row.addView(wordView(i, w))
        }
        hideButton.visibility = if (toolbar || predictive) View.VISIBLE else View.GONE
        toolsBox.visibility = if (toolbar) View.VISIBLE else View.GONE
        scroll.scrollTo(0, 0)
    }

    private fun toolView(t: Tool): View = ImageView(context).apply {
        val active = t.icon == activeTool
        setImageDrawable(IconDrawable(t.icon, theme.label))
        // The open panel's button sits on a pill, which shows in every theme (accent colours can
        // be as dark or light as the labels).
        background = if (active) GradientDrawable().apply {
            cornerRadius = dp(16.5f).toFloat()
            setColor(theme.chip)
        } else null
        isSelected = active
        setPadding(dp(11f), dp(11f), dp(11f), dp(11f))
        contentDescription = t.description
        setOnClickListener { t.onClick() }
        layoutParams = LayoutParams(dp(48f), LayoutParams.MATCH_PARENT)
    }

    private fun wordView(index: Int, w: String): View = TextView(context).apply {
        text = w
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setTextColor(theme.label)
        if (index == 0 && !predictive) setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        maxLines = 1
        setPadding(dp(14f), 0, dp(14f), 0)
        minWidth = dp(if (predictive) 48f else 64f)
        setOnClickListener { onSuggestion?.invoke(index, w) }
        layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT)
    }

    private fun divider(): View = View(context).apply {
        setBackgroundColor(theme.divider)
        layoutParams = LayoutParams(dp(1f), dp(20f))
    }

    private fun chipView(c: Chip): View {
        val fg = if (c.accent) theme.onAccent else theme.label
        val box = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16f).toFloat()
                setColor(if (c.accent) theme.accent else theme.chip)
            }
            setPadding(dp(10f), 0, if (c.onClose != null) dp(2f) else dp(12f), 0)
            contentDescription = c.description
            setOnClickListener { c.onClick() }
        }
        val tight = words.isEmpty() && tools.any { !it.pinned }
        // Short on room next to the tools: drop the icon, the code itself says enough.
        if (c.icon != null && !(tight && c.shortText != null)) {
            box.addView(ImageView(context).apply { setImageDrawable(IconDrawable(c.icon, fg)) }, LayoutParams(dp(18f), dp(18f)).apply { marginEnd = dp(6f) })
        }
        box.addView(TextView(context).apply {
            text = if (tight) c.shortText ?: c.text else c.text
            setTextColor(fg)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = if (tight) dp(110f) else dp(150f)
        })
        val close = c.onClose
        if (close != null) {
            // A wide target, so dismissing doesn't type the code by mistake.
            box.addView(ImageView(context).apply {
                setImageDrawable(IconDrawable(Icon.CLOSE, fg))
                setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
                contentDescription = "Dismiss"
                setOnClickListener { close() }
            }, LayoutParams(dp(38f), LayoutParams.MATCH_PARENT))
        }
        box.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, dp(34f)).apply {
            marginStart = dp(4f); marginEnd = dp(4f)
        }
        return box
    }
}
