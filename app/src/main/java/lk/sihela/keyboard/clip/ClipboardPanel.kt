package lk.sihela.keyboard.clip

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.text.format.DateUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.ime.Icon
import lk.sihela.keyboard.ime.IconDrawable
import lk.sihela.keyboard.ime.KeyboardTheme
import lk.sihela.keyboard.ime.RepeatTouch

/** Clipboard history panel: tap a clip to paste it, pin to keep it, bin to remove it. */
@SuppressLint("ViewConstructor")
class ClipboardPanel(
    context: Context,
    private val history: ClipboardHistory,
    private val prefs: Prefs,
) : LinearLayout(context) {

    var onPaste: ((String) -> Unit)? = null
    var onBack: (() -> Unit)? = null
    var onDelete: (() -> Unit)? = null

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    private var theme = KeyboardTheme.FROST
    private val list = LinearLayout(context).apply { orientation = VERTICAL }
    private val scroll = ScrollView(context).apply { isVerticalScrollBarEnabled = false }
    private val topBar = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val bottom = LinearLayout(context).apply { orientation = HORIZONTAL }

    init {
        orientation = VERTICAL
        scroll.addView(list)
        addView(topBar, LayoutParams(LayoutParams.MATCH_PARENT, dp(40f)))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        addView(bottom, LayoutParams(LayoutParams.MATCH_PARENT, dp(48f)))
    }

    fun applyTheme(t: KeyboardTheme) {
        theme = t
        background = null
        refresh()
    }

    fun refresh() {
        history.prune(prefs.clipRetentionHours * 3_600_000L)
        buildTopBar()
        buildList()
        buildBottom()
    }

    /** "Clear" asks for a second tap within a few seconds, so one stray tap can't wipe the list. */
    private var clearArmedAt = 0L

    private fun buildTopBar() {
        topBar.removeAllViews()
        topBar.addView(TextView(context).apply {
            text = "Clipboard"
            setTextColor(theme.label)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(14f), 0, 0, 0)
        }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        if (history.all().any { !it.pinned }) {
            val armed = android.os.SystemClock.uptimeMillis() - clearArmedAt < 3000
            topBar.addView(TextView(context).apply {
                text = if (armed) "Tap again to clear" else "Clear"
                setTextColor(theme.label)
                setTypeface(typeface, Typeface.BOLD)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                gravity = Gravity.CENTER
                setPadding(dp(14f), 0, dp(14f), 0)
                contentDescription = if (armed) "Tap again to clear unpinned clips" else "Clear unpinned clips"
                setOnClickListener {
                    if (android.os.SystemClock.uptimeMillis() - clearArmedAt < 3000) {
                        clearArmedAt = 0L
                        history.clearUnpinned()
                    } else {
                        clearArmedAt = android.os.SystemClock.uptimeMillis()
                        postDelayed({ if (clearArmedAt != 0L) buildTopBar() }, 3100)
                    }
                    refresh()
                }
            }, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        }
    }

    private fun buildList() {
        list.removeAllViews()
        val clips = history.all()
        if (clips.isEmpty() || !prefs.clipboardHistory) {
            list.addView(TextView(context).apply {
                text = if (!prefs.clipboardHistory) "Clipboard history is off. Turn it on in සිhela settings."
                else "Text you copy will show here.\nPin a clip to keep it; others are removed after ${retentionText()}."
                setTextColor(theme.labelHint)
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(dp(24f), dp(28f), dp(24f), dp(28f))
            }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            return
        }
        clips.sortedByDescending { it.pinned }.forEach { c -> list.addView(clipRow(c)) }
    }

    private fun retentionText(): String = when (val h = prefs.clipRetentionHours) {
        1 -> "1 hour"
        24 -> "1 day"
        else -> if (h % 24 == 0) "${h / 24} days" else "$h hours"
    }

    private fun clipRow(c: ClipboardHistory.Clip): View {
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { setColor(theme.key); cornerRadius = dp(10f).toFloat() }
            setPadding(dp(12f), dp(6f), dp(4f), dp(6f))
        }
        val textCol = LinearLayout(context).apply {
            orientation = VERTICAL
            setOnClickListener { onPaste?.invoke(c.text) }
            contentDescription = "Paste ${c.text.take(40)}"
        }
        textCol.addView(TextView(context).apply {
            text = c.text.replace('\n', ' ')
            setTextColor(theme.label)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        })
        textCol.addView(TextView(context).apply {
            val now = System.currentTimeMillis()
            val age = if (now - c.time < 60_000) "Just now"
            else DateUtils.getRelativeTimeSpanString(c.time, now, DateUtils.MINUTE_IN_MILLIS)
            text = (if (c.pinned) "Pinned · " else "") + age
            setTextColor(theme.labelHint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        })
        row.addView(textCol, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        row.addView(iconButton(if (c.pinned) Icon.PIN_ON else Icon.PIN, if (c.pinned) "Unpin" else "Pin") {
            history.setPinned(c.id, !c.pinned); refresh()
        })
        row.addView(iconButton(Icon.TRASH, "Remove") { history.remove(c.id); refresh() })
        row.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            setMargins(dp(8f), dp(3f), dp(8f), dp(3f))
        }
        return row
    }

    private fun iconButton(icon: Icon, description: String, onClick: () -> Unit): View = ImageView(context).apply {
        setImageDrawable(IconDrawable(icon, if (icon == Icon.PIN_ON) theme.accent else theme.labelHint))
        setPadding(dp(9f), dp(9f), dp(9f), dp(9f))
        contentDescription = description
        setOnClickListener { onClick() }
        layoutParams = LayoutParams(dp(40f), dp(40f))
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildBottom() {
        bottom.removeAllViews()
        fun keyBg(c: Int) = GradientDrawable().apply { setColor(c); cornerRadius = dp(7f).toFloat() }
        val abc = TextView(context).apply {
            text = "ABC"
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(theme.label)
            background = keyBg(theme.keyFunction)
            setOnClickListener { onBack?.invoke() }
        }
        val del = ImageView(context).apply {
            setImageDrawable(IconDrawable(Icon.BACKSPACE, theme.label))
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            background = keyBg(theme.keyFunction)
            contentDescription = "Delete"
            setOnTouchListener(RepeatTouch { onDelete?.invoke() })
        }
        fun lp(w: Float) = LayoutParams(0, LayoutParams.MATCH_PARENT, w).apply { setMargins(dp(3f), dp(4f), dp(3f), dp(6f)) }
        bottom.addView(abc, lp(1.5f))
        bottom.addView(View(context), lp(5f))
        bottom.addView(del, lp(1.5f))
    }
}
