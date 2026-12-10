package lk.sihela.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The strip above the keys. The සිං | EN language switch always sits on the left; after it come
 * optional "leading" chips (OTP code, recent clip) and then either the toolbar (emoji,
 * clipboard, settings ...) or the word suggestions.
 */
@SuppressLint("ViewConstructor")
class HeaderBar(context: Context) : LinearLayout(context) {

    class Tool(val icon: Icon, val description: String, val onClick: () -> Unit)

    /** A highlighted chip shown before the toolbar or suggestions. */
    class Chip(
        val text: String,
        val icon: Icon?,
        val accent: Boolean,
        val description: String,
        val onClick: () -> Unit,
        val onClose: (() -> Unit)? = null,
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
    private val hideButton = ImageView(context)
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
    /** Toolbar icons highlighted as "open" (e.g. emoji panel showing). */
    private var activeTool: Icon? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        scroll.addView(row, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        langSwitch.addView(langSi, LayoutParams(dp(42f), LayoutParams.MATCH_PARENT))
        langSwitch.addView(langEn, LayoutParams(dp(42f), LayoutParams.MATCH_PARENT))
        langSwitch.setPadding(dp(3f), dp(3f), dp(3f), dp(3f))
        langSwitch.setOnClickListener { onLanguage?.invoke() }
        langSwitch.setOnLongClickListener { onLanguageLongPress?.invoke(); onLanguageLongPress != null }
        addView(langSwitch, LayoutParams(LayoutParams.WRAP_CONTENT, dp(34f)).apply { marginStart = dp(8f); marginEnd = dp(2f) })
        addView(scroll, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        hideButton.setPadding(dp(11f), dp(11f), dp(11f), dp(11f))
        hideButton.contentDescription = "Hide keyboard"
        hideButton.setOnClickListener { onHide?.invoke() }
        addView(hideButton, LayoutParams(dp(46f), LayoutParams.MATCH_PARENT))
        applyTheme()
    }

    val heightPx: Int get() = dp(46f)

    fun setTools(list: List<Tool>) { tools = list; if (words.isEmpty()) rebuild() }

    fun setActiveTool(icon: Icon?) { activeTool = icon; if (words.isEmpty()) rebuild() }

    fun setLeading(chips: List<Chip>) { leading = chips; rebuild() }

    fun showSuggestions(list: List<String>) { words = list; rebuild() }

    fun showToolbar() { if (words.isNotEmpty()) { words = emptyList(); rebuild() } }

    /** Shows which language the keyboard types. */
    fun setLanguage(sinhala: Boolean) {
        this.sinhala = sinhala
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
        for ((view, on) in listOf(langSi to sinhala, langEn to !sinhala)) {
            view.background = if (on) GradientDrawable().apply {
                cornerRadius = dp(14f).toFloat()
                colors = intArrayOf(theme.accent, theme.accentEnd)
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
            } else null
            view.setTextColor(if (on) theme.onAccent else theme.labelHint)
        }
        langSwitch.contentDescription =
            (if (sinhala) "Typing Sinhala. Double-tap for English." else "Typing English. Double-tap for Sinhala.") +
                " Press and hold to switch keyboards."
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
        leading.forEach { row.addView(chipView(it)) }
        if (words.isEmpty()) {
            tools.forEach { row.addView(toolView(it)) }
        } else {
            words.forEachIndexed { i, w ->
                if (i > 0 || leading.isNotEmpty()) row.addView(divider())
                row.addView(wordView(i, w))
            }
        }
        hideButton.visibility = if (words.isEmpty()) View.VISIBLE else View.GONE
        scroll.scrollTo(0, 0)
    }

    private fun toolView(t: Tool): View = ImageView(context).apply {
        val active = t.icon == activeTool
        setImageDrawable(IconDrawable(t.icon, if (active) theme.accent else theme.label))
        setPadding(dp(11f), dp(11f), dp(11f), dp(11f))
        contentDescription = t.description
        setOnClickListener { t.onClick() }
        layoutParams = LayoutParams(dp(48f), LayoutParams.MATCH_PARENT)
    }

    private fun wordView(index: Int, w: String): View = TextView(context).apply {
        text = w
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setTextColor(theme.label)
        if (index == 0) setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        maxLines = 1
        setPadding(dp(14f), 0, dp(14f), 0)
        minWidth = dp(64f)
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
        if (c.icon != null) {
            box.addView(ImageView(context).apply { setImageDrawable(IconDrawable(c.icon, fg)) }, LayoutParams(dp(18f), dp(18f)).apply { marginEnd = dp(6f) })
        }
        box.addView(TextView(context).apply {
            text = c.text
            setTextColor(fg)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = dp(150f)
        })
        val close = c.onClose
        if (close != null) {
            box.addView(ImageView(context).apply {
                setImageDrawable(IconDrawable(Icon.CLOSE, fg))
                setPadding(dp(7f), dp(7f), dp(7f), dp(7f))
                contentDescription = "Dismiss"
                setOnClickListener { close() }
            }, LayoutParams(dp(30f), dp(30f)))
        }
        box.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, dp(34f)).apply {
            marginStart = dp(6f); marginEnd = dp(4f)
        }
        return box
    }
}
