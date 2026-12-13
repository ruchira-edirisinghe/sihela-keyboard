package lk.sihela.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Converts the whole message (or the selection) where the keys are: Singlish → සිංහල or
 * සිංහල → Singlish, then shows the result with Copy and Replace.
 */
@SuppressLint("ViewConstructor")
class ConvertPanel(context: Context) : LinearLayout(context) {

    /** Back to the keys. */
    var onBack: (() -> Unit)? = null
    /** true: to Sinhala; false: to Singlish. */
    var onConvert: ((toSinhala: Boolean) -> Unit)? = null
    var onReplace: ((String) -> Unit)? = null
    var onCopy: ((String) -> Unit)? = null

    private var theme = KeyboardTheme.FROST
    private var note = ""
    private var result: String? = null
    private var message: String? = null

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

    fun applyTheme(t: KeyboardTheme) { theme = t; rebuild() }

    /** The two directions. [note] says which text they use. */
    fun showMenu(note: String) { this.note = note; result = null; message = null; rebuild() }

    fun showResult(text: String) { result = text; message = null; rebuild() }

    fun showMessage(text: String) { message = text; result = null; rebuild() }

    private fun rebuild() {
        topBar.removeAllViews()
        body.removeAllViews()
        bottom.removeAllViews()
        val inResult = result != null || message != null
        topBar.addView(iconButton(Icon.BACK, if (inResult) "Back" else "Back to keyboard") { if (inResult) showMenu(note) else onBack?.invoke() })
        topBar.addView(TextView(context).apply {
            text = "Convert"
            setTextColor(theme.label)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        topBar.addView(iconButton(Icon.KEYBOARD, "Back to keyboard") { onBack?.invoke() })
        val r = result
        val m = message
        when {
            r != null -> buildResult(r)
            m != null -> body.addView(TextView(context).apply {
                text = m
                setTextColor(theme.labelHint)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                gravity = Gravity.CENTER
                setPadding(dp(24f), dp(8f), dp(24f), dp(8f))
            }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            else -> buildMenu()
        }
    }

    private fun buildMenu() {
        val col = LinearLayout(context).apply { orientation = VERTICAL }
        val row = LinearLayout(context).apply { orientation = HORIZONTAL }
        row.addView(tile("Singlish → සිංහල", "mn hari → මං හරි") { onConvert?.invoke(true) }, tileParams())
        row.addView(tile("සිංහල → Singlish", "මං හරි → man hari") { onConvert?.invoke(false) }, tileParams())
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

    private fun buildResult(text: String) {
        val scroll = ScrollView(context).apply { background = rounded(theme.key, 14f) }
        scroll.addView(TextView(context).apply {
            this.text = text
            setTextColor(theme.label)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setLineSpacing(0f, 1.15f)
            setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
        })
        body.addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply {
            setMargins(dp(10f), dp(2f), dp(10f), dp(4f))
        })
        bottom.setPadding(dp(6f), dp(2f), dp(6f), dp(6f))
        bottom.addView(pill("Copy", theme.keyFunction, theme.label) { onCopy?.invoke(text) }, pillParams())
        bottom.addView(pill("Replace", theme.accent, theme.onAccent) { onReplace?.invoke(text) }, pillParams())
    }

    private fun tileParams() = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { setMargins(dp(4f), dp(4f), dp(4f), dp(4f)) }

    private fun tile(label: String, caption: String, onClick: () -> Unit): View = LinearLayout(context).apply {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        background = rounded(theme.key, 16f)
        setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
        addView(TextView(context).apply {
            text = label
            setTextColor(theme.label)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
        })
        addView(TextView(context).apply {
            text = caption
            setTextColor(theme.labelHint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            setPadding(0, dp(4f), 0, 0)
        })
        contentDescription = label
        setOnClickListener { onClick() }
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
