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
 * The writing tools, shown where the keys are: Rewrite (with a choice of tone), Proofread and
 * Summarise, then the result with Copy and Replace. The back arrow steps back one screen; the
 * keyboard button goes straight back to the keys.
 */
@SuppressLint("ViewConstructor")
class AiPanel(context: Context) : LinearLayout(context) {

    /** Back to the keys. */
    var onBack: (() -> Unit)? = null
    var onRun: ((AiTask) -> Unit)? = null
    var onCancel: (() -> Unit)? = null
    var onReplace: ((String) -> Unit)? = null
    var onCopy: ((String) -> Unit)? = null

    private enum class Screen { MENU, TONES, WORKING, RESULT, MESSAGE }

    private var screen = Screen.MENU
    private var theme = KeyboardTheme.FROST
    private var note = ""
    private var task: AiTask? = null
    private var text = ""
    private var working = ""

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

    fun showTones() { screen = Screen.TONES; rebuild() }

    fun showWorking(task: AiTask, message: String = task.working) {
        this.task = task
        working = message
        screen = Screen.WORKING
        rebuild()
    }

    fun showResult(task: AiTask, result: String) {
        this.task = task
        text = result
        screen = Screen.RESULT
        rebuild()
    }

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
            Screen.TONES -> showMenu(note)
            Screen.WORKING, Screen.RESULT, Screen.MESSAGE -> {
                if (screen == Screen.WORKING) onCancel?.invoke()
                if (task is AiTask.Rewrite) showTones() else showMenu(note)
            }
        }
    }

    private fun rebuild() {
        topBar.removeAllViews()
        body.removeAllViews()
        bottom.removeAllViews()
        val title = when (screen) {
            Screen.MENU -> "Writing tools"
            Screen.TONES -> "Rewrite"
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
            text = "On-device AI"
            setTextColor(theme.labelHint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, 0, dp(4f), 0)
        })
        topBar.addView(iconButton(Icon.KEYBOARD, "Back to keyboard") { onBack?.invoke() })
        when (screen) {
            Screen.MENU -> buildMenu()
            Screen.TONES -> buildTones()
            Screen.WORKING -> buildWorking()
            Screen.RESULT -> buildResult()
            Screen.MESSAGE -> buildMessage()
        }
    }

    private fun buildMenu() {
        val col = LinearLayout(context).apply { orientation = VERTICAL }
        val row = LinearLayout(context).apply { orientation = HORIZONTAL }
        row.addView(tile(Icon.SPARKLE, "Rewrite", "Change the tone") { showTones() }, tileParams())
        row.addView(tile(Icon.CHECK, "Proofread", "Fix spelling and grammar") { onRun?.invoke(AiTask.Proofread) }, tileParams())
        row.addView(tile(Icon.SUMMARY, "Summarise", "Shorten to the key points") { onRun?.invoke(AiTask.Summarise) }, tileParams())
        col.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply { setMargins(dp(6f), dp(2f), dp(6f), 0) })
        col.addView(TextView(context).apply {
            text = note
            setTextColor(theme.labelHint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            maxLines = 2
            setPadding(dp(12f), dp(6f), dp(12f), dp(8f))
        }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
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

    private fun buildTones() {
        val grid = LinearLayout(context).apply { orientation = VERTICAL; setPadding(dp(6f), dp(2f), dp(6f), dp(6f)) }
        AiTask.Tone.entries.chunked(3).forEach { tones ->
            val row = LinearLayout(context).apply { orientation = HORIZONTAL }
            tones.forEach { tone ->
                row.addView(TextView(context).apply {
                    text = tone.label
                    setTextColor(theme.label)
                    setTypeface(typeface, Typeface.BOLD)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    gravity = Gravity.CENTER
                    background = rounded(theme.key, 12f)
                    contentDescription = "Rewrite: ${tone.label}"
                    setOnClickListener { onRun?.invoke(AiTask.Rewrite(tone)) }
                }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { setMargins(dp(4f), dp(4f), dp(4f), dp(4f)) })
            }
            grid.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        }
        body.addView(grid, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    private fun buildWorking() {
        val col = LinearLayout(context).apply { orientation = VERTICAL; gravity = Gravity.CENTER }
        col.addView(ProgressBar(context).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(theme.label)
        }, LayoutParams(dp(36f), dp(36f)))
        col.addView(TextView(context).apply {
            text = working
            setTextColor(theme.labelHint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(dp(16f), dp(10f), dp(16f), 0)
        })
        col.addView(TextView(context).apply {
            text = "On-device AI · your text stays on this phone"
            setTextColor(theme.labelHint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            setPadding(dp(16f), dp(4f), dp(16f), 0)
        })
        body.addView(col, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        // A job that never answers must never leave the user stuck on the spinner.
        bottom.setPadding(dp(6f), dp(2f), dp(6f), dp(6f))
        bottom.addView(pill("Cancel", theme.keyFunction, theme.label) { back() }, pillParams())
    }

    private fun buildResult() {
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = true
            background = rounded(theme.key, 14f)
        }
        scroll.addView(TextView(context).apply {
            text = this@AiPanel.text
            setTextColor(theme.label)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setLineSpacing(0f, 1.15f)
            setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
            setTextIsSelectable(false)
        })
        body.addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply {
            setMargins(dp(10f), dp(2f), dp(10f), dp(4f))
        })
        val t = task
        bottom.setPadding(dp(6f), dp(2f), dp(6f), dp(6f))
        if (t != null) bottom.addView(pill("Try again", theme.keyFunction, theme.label) { onRun?.invoke(t) }, pillParams())
        bottom.addView(pill("Copy", theme.keyFunction, theme.label) { onCopy?.invoke(text) }, pillParams())
        bottom.addView(pill("Replace", theme.accent, theme.onAccent) { onReplace?.invoke(text) }, pillParams())
    }

    private fun buildMessage() {
        body.addView(TextView(context).apply {
            text = this@AiPanel.text
            setTextColor(theme.labelHint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.15f)
            setPadding(dp(24f), dp(8f), dp(24f), dp(8f))
        }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val t = task ?: return
        bottom.setPadding(dp(6f), dp(2f), dp(6f), dp(6f))
        bottom.addView(pill("Try again", theme.accent, theme.onAccent) { onRun?.invoke(t) }, pillParams())
    }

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
