package lk.sihela.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import lk.sihela.keyboard.ai.AiTask

/**
 * The writing tools, shown where the keys are: Rewrite (every tone at once, pick the one you
 * want), Proofread and Summarise, then the result with Try again, Copy and Replace. The back
 * arrow steps back one screen; the keyboard button goes straight back to the keys.
 */
@SuppressLint("ViewConstructor")
class AiPanel(context: Context) : LinearLayout(context) {

    /** Back to the keys. */
    var onBack: (() -> Unit)? = null
    var onRun: ((AiTask) -> Unit)? = null
    var onCancel: (() -> Unit)? = null
    var onReplace: ((String) -> Unit)? = null
    var onCopy: ((String) -> Unit)? = null

    private enum class Screen { MENU, WORKING, RESULT, MESSAGE }

    /** The tools run online (Gemini) rather than on this phone: says so wherever it matters. */
    var online = false

    private var screen = Screen.MENU
    private var theme = KeyboardTheme.FROST
    private var note = ""
    private var task: AiTask? = null
    private var text = ""
    private var working = ""
    /** The results to choose from, as (label, text); [selected] is the one Copy and Replace use. */
    private var options: List<Pair<String, String>> = emptyList()
    private var selected = 0
    private val cards = ArrayList<View>()

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    private val topBar = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val body = FrameLayout(context)
    private val bottom = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

    init {
        orientation = VERTICAL
        addView(topBar, LayoutParams(LayoutParams.MATCH_PARENT, dp(44f)))
        addView(body, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        addView(bottom, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    fun applyTheme(t: KeyboardTheme) {
        theme = t
        background = null
        rebuild()
    }

    /** The three tools. [note] says which text they will use (or why there's none). */
    fun showMenu(note: String) {
        this.note = note
        screen = Screen.MENU
        rebuild()
    }

    fun showWorking(task: AiTask, message: String = task.working) {
        this.task = task
        working = message
        screen = Screen.WORKING
        rebuild()
    }

    /** The results, as (label, text); the first is selected. */
    fun showResult(task: AiTask, results: List<Pair<String, String>>) {
        this.task = task
        options = results
        selected = 0
        screen = Screen.RESULT
        rebuild()
    }

    private val chosen: String get() = options.getOrNull(selected)?.second.orEmpty()

    fun showMessage(task: AiTask?, message: String) {
        this.task = task
        text = message
        screen = Screen.MESSAGE
        rebuild()
    }

    val isWorking: Boolean get() = screen == Screen.WORKING

    private fun back() {
        when (screen) {
            Screen.MENU -> onBack?.invoke()
            Screen.WORKING, Screen.RESULT, Screen.MESSAGE -> {
                if (screen == Screen.WORKING) onCancel?.invoke()
                showMenu(note)
            }
        }
    }

    private fun rebuild() {
        topBar.removeAllViews()
        body.removeAllViews()
        bottom.removeAllViews()
        val title = when (screen) {
            Screen.MENU -> "Writing tools"
            Screen.RESULT -> if (options.size > 1) "${task?.title ?: "Rewrite"} · pick one" else task?.title ?: "Writing tools"
            else -> task?.title ?: "Writing tools"
        }
        topBar.addView(iconButton(Icon.BACK, if (screen == Screen.MENU) "Back to keyboard" else "Back") { back() })
        topBar.addView(TextView(context).apply {
            text = title
            setTextColor(theme.label)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        topBar.addView(TextView(context).apply {
            text = if (online) "Online · Gemini" else "On-device AI"
            setTextColor(theme.labelHint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, 0, dp(4f), 0)
        })
        topBar.addView(iconButton(Icon.KEYBOARD, "Back to keyboard") { onBack?.invoke() })
        when (screen) {
            Screen.MENU -> buildMenu()
            Screen.WORKING -> buildWorking()
            Screen.RESULT -> buildResult()
            Screen.MESSAGE -> buildMessage()
        }
    }

    private fun buildMenu() {
        val col = LinearLayout(context).apply { orientation = VERTICAL }
        val row = LinearLayout(context).apply { orientation = HORIZONTAL }
        row.addView(tile(Icon.SPARKLE, "Rewrite", "Every tone, pick one") { onRun?.invoke(AiTask.RewriteAll) }, tileParams())
        row.addView(tile(Icon.CHECK, "Proofread", "Fix spelling and grammar") { onRun?.invoke(AiTask.Proofread) }, tileParams())
        row.addView(tile(Icon.SUMMARY, "Summarise", "Shorten to the key points") { onRun?.invoke(AiTask.Summarise) }, tileParams())
        col.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply { setMargins(dp(6f), dp(2f), dp(6f), 0) })
        // On a card like the tiles: over a background photo, bare text was hard to read.
        col.addView(TextView(context).apply {
            text = note
            setTextColor(theme.label)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            maxLines = 2
            background = rounded(theme.key, 12f)
            setPadding(dp(12f), dp(5f), dp(12f), dp(5f))
        }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { setMargins(dp(10f), dp(4f), dp(10f), dp(6f)) })
        body.addView(col, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    private fun tileParams() = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { setMargins(dp(4f), dp(4f), dp(4f), dp(4f)) }

    private fun tile(icon: Icon, label: String, caption: String, onClick: () -> Unit): View =
        LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            background = rounded(theme.key, 14f)
            setPadding(dp(6f), dp(6f), dp(6f), dp(6f))
            contentDescription = "$label. $caption"
            setOnClickListener { onClick() }
            addView(ImageView(context).apply { setImageDrawable(IconDrawable(icon, theme.label)) }, LayoutParams(dp(26f), dp(26f)))
            addView(TextView(context).apply {
                text = label
                setTextColor(theme.label)
                setTypeface(typeface, Typeface.BOLD)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                gravity = Gravity.CENTER
                setPadding(0, dp(6f), 0, 0)
            })
            addView(TextView(context).apply {
                text = caption
                setTextColor(theme.labelHint)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                gravity = Gravity.CENTER
                maxLines = 2
            })
        }

    private fun buildWorking() {
        val col = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            background = rounded(theme.key, 14f)
            setPadding(0, dp(12f), 0, dp(12f))
        }
        col.addView(ProgressBar(context).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(theme.label)
        }, LayoutParams(dp(36f), dp(36f)))
        col.addView(TextView(context).apply {
            text = working
            setTextColor(theme.label)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(dp(16f), dp(10f), dp(16f), 0)
        })
        col.addView(TextView(context).apply {
            text = if (online) "Online · sent to Google's Gemini" else "On-device AI · your text stays on this phone"
            setTextColor(theme.labelHint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            setPadding(dp(16f), dp(4f), dp(16f), 0)
        })
        body.addView(col, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
            setMargins(dp(10f), dp(2f), dp(10f), dp(4f))
        })
        // A job that never answers must never leave the user stuck on the spinner.
        bottom.setPadding(dp(6f), dp(2f), dp(6f), dp(6f))
        bottom.addView(pill("Cancel", theme.keyFunction, theme.label) { back() }, pillParams())
    }

    private fun buildResult() {
        val list = LinearLayout(context).apply { orientation = VERTICAL }
        cards.clear()
        val labelled = options.size > 1
        options.forEachIndexed { i, (label, result) ->
            val card = LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(dp(14f), dp(if (labelled) 8f else 10f), dp(14f), dp(10f))
                isClickable = true
                contentDescription = if (labelled) "$label: $result" else result
                setOnClickListener { select(i) }
                if (labelled) addView(TextView(context).apply {
                    text = label
                    setTypeface(typeface, Typeface.BOLD)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    tag = LABEL
                })
                addView(TextView(context).apply {
                    text = result
                    setTextColor(theme.label)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    setLineSpacing(0f, 1.15f)
                    setPadding(0, if (labelled) dp(2f) else 0, 0, 0)
                })
            }
            cards += card
            list.addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                if (i > 0) topMargin = dp(8f)
            })
        }
        styleCards()
        val scroll = ScrollView(context).apply { isVerticalScrollBarEnabled = true; addView(list) }
        body.addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply {
            setMargins(dp(10f), dp(2f), dp(10f), dp(4f))
        })
        val t = task
        bottom.setPadding(dp(6f), dp(2f), dp(6f), dp(6f))
        if (t != null) bottom.addView(pill("Try again", theme.keyFunction, theme.label) { onRun?.invoke(t) }, pillParams())
        bottom.addView(pill("Copy", theme.keyFunction, theme.label) { onCopy?.invoke(chosen) }, pillParams())
        bottom.addView(pill("Replace", theme.accent, theme.onAccent) { onReplace?.invoke(chosen) }, pillParams())
    }

    /** Picks result [i] for Copy and Replace, in place (the list keeps its scroll position). */
    private fun select(i: Int) {
        if (i == selected) return
        selected = i
        styleCards()
    }

    private fun styleCards() {
        val multiple = cards.size > 1
        cards.forEachIndexed { i, card ->
            val on = i == selected && multiple
            card.background = GradientDrawable().apply {
                setColor(theme.key)
                cornerRadius = dp(14f).toFloat()
                if (on) setStroke(dp(2f), theme.accent)
            }
            card.isSelected = on
            (card.findViewWithTag<TextView>(LABEL))?.setTextColor(if (on) theme.accent else theme.labelHint)
        }
    }

    private fun buildMessage() {
        // On a card: over a background photo, bare hint-coloured text was hard to read.
        body.addView(TextView(context).apply {
            text = this@AiPanel.text
            setTextColor(theme.label)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.15f)
            background = rounded(theme.key, 14f)
            setPadding(dp(18f), dp(14f), dp(18f), dp(14f))
        }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
            setMargins(dp(10f), dp(2f), dp(10f), dp(4f))
        })
        val t = task ?: return
        bottom.setPadding(dp(6f), dp(2f), dp(6f), dp(6f))
        bottom.addView(pill("Try again", theme.accent, theme.onAccent) { onRun?.invoke(t) }, pillParams())
    }

    private companion object { const val LABEL = "label" }

    private fun pillParams() = LayoutParams(0, dp(42f), 1f).apply { setMargins(dp(4f), 0, dp(4f), 0) }

    private fun pill(label: String, bg: Int, fg: Int, onClick: () -> Unit): View = TextView(context).apply {
        text = label
        setTextColor(fg)
        setTypeface(typeface, Typeface.BOLD)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        gravity = Gravity.CENTER
        background = rounded(bg, 21f)
        setOnClickListener { onClick() }
    }

    private fun iconButton(icon: Icon, description: String, onClick: () -> Unit): View = ImageView(context).apply {
        setImageDrawable(IconDrawable(icon, theme.label))
        setPadding(dp(11f), dp(11f), dp(11f), dp(11f))
        contentDescription = description
        setOnClickListener { onClick() }
        layoutParams = LayoutParams(dp(44f), dp(44f))
    }

    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
}
