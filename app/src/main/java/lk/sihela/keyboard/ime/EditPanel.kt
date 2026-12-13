package lk.sihela.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** What a button of the editing panel does. */
enum class EditAction { LEFT, RIGHT, UP, DOWN, LINE_START, LINE_END, SELECT_ALL, COPY, CUT, PASTE, UNDO, REDO, DELETE }

/**
 * Text editing where the keys are: arrows to move the cursor, Select to make the arrows select,
 * Select all, Copy, Cut, Paste, Undo and Redo. Arrows and delete repeat while held.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class EditPanel(context: Context) : LinearLayout(context) {

    var onBack: (() -> Unit)? = null
    /** [select]: the arrows extend the selection. */
    var onAction: ((EditAction, select: Boolean) -> Unit)? = null

    /** Select mode: the arrows (and start / end) select text instead of moving the cursor. */
    var selecting = false
        private set

    private var theme = KeyboardTheme.FROST

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    init {
        orientation = VERTICAL
        setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
    }

    fun applyTheme(t: KeyboardTheme) { theme = t; rebuild() }

    /** Opening the panel starts with plain cursor moves. */
    fun reset() { selecting = false; rebuild() }

    private fun rebuild() {
        removeAllViews()
        fun row(vararg cells: Pair<View, Float>) = LinearLayout(context).apply {
            orientation = HORIZONTAL
            cells.forEach { (v, w) -> addView(v, LayoutParams(0, LayoutParams.MATCH_PARENT, w).apply { setMargins(dp(3f), dp(3f), dp(3f), dp(3f)) }) }
        }
        fun rowParams() = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
        addView(row(
            text("Start", "Line start") { act(EditAction.LINE_START) } to 1f,
            icon(Icon.UP, "Up", repeat = true) { act(EditAction.UP) } to 1f,
            text("End", "Line end") { act(EditAction.LINE_END) } to 1f,
            text("Copy") { act(EditAction.COPY) } to 1.2f,
        ), rowParams())
        addView(row(
            icon(Icon.BACK, "Left", repeat = true) { act(EditAction.LEFT) } to 1f,
            text(if (selecting) "Selecting" else "Select", if (selecting) "Stop selecting" else "Select with the arrows", accent = selecting) {
                selecting = !selecting
                rebuild()
            } to 1f,
            icon(Icon.FORWARD, "Right", repeat = true) { act(EditAction.RIGHT) } to 1f,
            text("Cut") { act(EditAction.CUT) } to 1.2f,
        ), rowParams())
        addView(row(
            text("Select all") { act(EditAction.SELECT_ALL) } to 1f,
            icon(Icon.HIDE, "Down", repeat = true) { act(EditAction.DOWN) } to 1f,
            text("Undo") { act(EditAction.UNDO) } to 1f,
            text("Paste") { act(EditAction.PASTE) } to 1.2f,
        ), rowParams())
        addView(row(
            text("ABC", "Back to keyboard", function = true) { onBack?.invoke() } to 1f,
            text("Redo") { act(EditAction.REDO) } to 1f,
            icon(Icon.BACKSPACE, "Delete", repeat = true, function = true) { act(EditAction.DELETE) } to 2.2f,
        ), rowParams())
    }

    private fun act(a: EditAction) {
        onAction?.invoke(a, selecting)
        // Copy, cut, select all and paste end a selection made with the arrows.
        if (selecting && a in setOf(EditAction.COPY, EditAction.CUT, EditAction.PASTE, EditAction.SELECT_ALL, EditAction.DELETE)) {
            selecting = false
            rebuild()
        }
    }

    private fun bg(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(9f).toFloat() }

    private fun text(label: String, description: String = label, accent: Boolean = false, function: Boolean = false, onClick: () -> Unit): View =
        TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(if (accent) theme.onAccent else theme.label)
            background = bg(if (accent) theme.accent else if (function) theme.keyFunction else theme.key)
            contentDescription = description
            setOnClickListener { onClick() }
        }

    private fun icon(icon: Icon, description: String, repeat: Boolean, function: Boolean = false, onClick: () -> Unit): View =
        ImageView(context).apply {
            setImageDrawable(IconDrawable(icon, theme.label))
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
            background = bg(if (function) theme.keyFunction else theme.key)
            contentDescription = description
            if (repeat) setOnTouchListener(RepeatTouch(onClick)) else setOnClickListener { onClick() }
        }
}
