package lk.singlish.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import lk.singlish.keyboard.translit.Singlish
import kotlin.math.abs

enum class ShiftState { OFF, ON, LOCKED }

/**
 * Draws a [KeyboardLayout] and turns touches into key events. Everything is drawn on one
 * canvas (no child views) so it stays fast on low-end phones.
 *
 * Key previews and long-press popups are drawn above the pressed key, outside this view's
 * bounds; the parents have clipChildren=false for that.
 */
@SuppressLint("ViewConstructor")
class KeyboardView(context: Context) : View(context) {

    interface Listener {
        fun onKey(key: Key)
        fun onPopupText(text: String)
        fun onLongPressAction(code: Int)
        fun onCursorMove(steps: Int)
        fun onPress(key: Key)
    }

    var listener: Listener? = null
    var theme: KeyboardTheme = KeyboardTheme.LIGHT
        set(v) { field = v; invalidate() }
    var layout: KeyboardLayout = Layouts.alpha(false)
        set(v) { field = v; cancelAll(); computeRects(); invalidate() }
    var shift: ShiftState = ShiftState.OFF
        set(v) { if (field != v) { field = v; invalidate() } }
    var sinhala: Boolean = true
        set(v) { if (field != v) { field = v; invalidate() } }
    var showHints: Boolean = true
    var showPreview: Boolean = true
    var langLabel: String = "සිං"
    var spaceLabel: String = "සිංහල"
    /** Text on the enter key ("Go", "Next" ...) or null for the icon. */
    var enterLabel: String? = null
    var enterIcon: Icon = Icon.ENTER

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)
    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private val padH = dp(3f)
    private val padTop = dp(6f)
    private val padBottom = dp(4f)
    private val gapH = dp(2.6f)
    private val gapV = dp(4.5f)
    private val radius = dp(7f)

    private class KeyBox(val key: Key, val cell: RectF, val face: RectF)
    private val boxes = ArrayList<KeyBox>()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tmp = RectF()

    // ---- touch state ----
    private class Pointer(val id: Int, var box: KeyBox?, val downX: Float, val downY: Float) {
        var handled = false          // long-press action / repeat already fired
        var popup: List<String>? = null
        var popupIndex = 0
        var popupRect = RectF()
        var dragging = false         // space-bar cursor drag
        var dragAnchorX = downX
    }

    private val pointers = LinkedHashMap<Int, Pointer>()
    private val handler = Handler(Looper.getMainLooper())
    private var longPressPointer: Pointer? = null
    private var repeatCount = 0

    private val longPressRunnable = Runnable { longPressPointer?.let { onLongPress(it) } }
    private val repeatRunnable = object : Runnable {
        override fun run() {
            val p = longPressPointer ?: return
            val box = p.box ?: return
            listener?.onKey(box.key)
            repeatCount++
            handler.postDelayed(this, if (repeatCount > 15) 35L else 60L)
        }
    }

    /** Natural height for [rowCount] rows at [rowHeightDp] each. */
    fun heightFor(rowCount: Int, rowHeightDp: Float): Int =
        (padTop + padBottom + rowCount * dp(rowHeightDp)).toInt()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = computeRects()

    private fun computeRects() {
        boxes.clear()
        if (width == 0 || height == 0) return
        val rows = layout.rows
        val rowH = (height - padTop - padBottom) / rows.size
        val unitW = (width - 2 * padH) / layout.units
        rows.forEachIndexed { r, row ->
            val rowUnits = row.keys.sumOf { it.width.toDouble() }.toFloat()
            var x = padH + (layout.units - rowUnits) * unitW / 2
            val top = padTop + r * rowH
            for (key in row.keys) {
                val w = key.width * unitW
                if (key.code != Code.SPACER) {
                    val cell = RectF(x, top, x + w, top + rowH)
                    val face = RectF(x + gapH / 2, top + gapV / 2, x + w - gapH / 2, top + rowH - gapV / 2)
                    boxes += KeyBox(key, cell, face)
                }
                x += w
            }
        }
    }

    private fun boxAt(x: Float, y: Float): KeyBox? {
        boxes.firstOrNull { it.cell.contains(x, y) }?.let { return it }
        // In a spacer or slightly outside: nearest key in the same row.
        val rowBoxes = boxes.filter { y >= it.cell.top && y < it.cell.bottom }
            .ifEmpty { boxes.filter { abs(it.cell.centerY() - y) < it.cell.height() } }
        return rowBoxes.minByOrNull { abs(it.cell.centerX() - x) }
    }

    // ---- drawing ----

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(theme.background)
        val pressed = pointers.values.mapNotNull { if (it.dragging) null else it.box }.toSet()
        for (b in boxes) drawKey(canvas, b, b in pressed)
        val active = pointers.values.lastOrNull()
        if (active != null) {
            val popup = active.popup
            if (popup != null) drawPopup(canvas, active, popup)
            else if (showPreview && !active.dragging) active.box?.let { if (it.key.isChar && it.key.code != Code.SPACE) drawPreview(canvas, it) }
        }
    }

    private fun drawKey(canvas: Canvas, b: KeyBox, pressed: Boolean) {
        val key = b.key
        val isEnter = key.code == Code.ENTER
        val base = when {
            isEnter -> theme.accent
            key.isFunction -> theme.keyFunction
            key.code == '.'.code || key.code == ','.code -> if (layout.kind == LayoutKind.ALPHA) theme.keyFunction else theme.key
            else -> theme.key
        }
        if (!theme.dark) {
            fill.color = theme.shadow
            tmp.set(b.face); tmp.offset(0f, dp(1f))
            canvas.drawRoundRect(tmp, radius, radius, fill)
        }
        fill.color = if (pressed) (if (isEnter) darken(theme.accent) else theme.keyPressed) else base
        canvas.drawRoundRect(b.face, radius, radius, fill)

        val fg = if (isEnter) theme.onAccent else theme.label
        val iconBox = RectF(b.face).apply { inset((width() - dp(24f)) / 2, (height() - dp(24f)) / 2) }
        when (key.code) {
            Code.SHIFT -> Icons.draw(
                canvas,
                when (shift) { ShiftState.OFF -> Icon.SHIFT; ShiftState.ON -> Icon.SHIFT_ON; ShiftState.LOCKED -> Icon.CAPS_LOCK },
                iconBox, if (shift == ShiftState.OFF) fg else theme.accent, iconPaint,
            )
            Code.DELETE -> Icons.draw(canvas, Icon.BACKSPACE, iconBox, fg, iconPaint)
            Code.ENTER -> {
                val label = enterLabel
                if (label != null) drawLabel(canvas, label, b.face, sp(15f), fg, bold = true)
                else Icons.draw(canvas, enterIcon, iconBox, fg, iconPaint)
            }
            Code.SPACE -> drawLabel(canvas, if (layout.kind == LayoutKind.PHONE) "␣" else spaceLabel, b.face, sp(13f), theme.labelHint)
            Code.LANG -> drawLabel(canvas, langLabel, b.face, sp(if (langLabel.length > 2) 15f else 16f), fg, bold = true)
            Code.SYMBOLS, Code.ALPHA, Code.SYMBOLS2 -> drawLabel(canvas, key.label, b.face, sp(15f), fg, bold = true)
            else -> {
                val isLetter = key.code in 'a'.code..'z'.code
                val label = if (isLetter && shift != ShiftState.OFF) key.label.uppercase() else key.label
                val size = when {
                    layout.kind == LayoutKind.NUMBER || layout.kind == LayoutKind.PHONE -> sp(24f)
                    label.length > 1 -> sp(17f)
                    isLetter -> sp(23f)
                    else -> sp(21f)
                }
                drawLabel(canvas, label, b.face, size, fg)
                val hint = hintFor(key, isLetter)
                if (hint != null) {
                    text.textSize = sp(11f)
                    text.color = theme.labelHint
                    text.typeface = Typeface.DEFAULT
                    canvas.drawText(hint, b.face.right - dp(8f), b.face.top + dp(13f), text)
                }
            }
        }
    }

    private fun hintFor(key: Key, isLetter: Boolean): String? {
        if (layout.kind != LayoutKind.ALPHA) return null
        if (key.longPressCode == Code.EMOJI) return "☺"
        if (isLetter && sinhala && showHints) {
            val letter = if (shift != ShiftState.OFF) key.label.uppercase() else key.label
            return Singlish.hintFor(letter) ?: Singlish.hintFor(key.label)
        }
        val first = key.popup.firstOrNull() ?: return null
        return if (first.length == 1 && first[0].isDigit()) first else null
    }

    private fun drawLabel(canvas: Canvas, label: String, box: RectF, size: Float, color: Int, bold: Boolean = false) {
        text.textSize = size
        text.color = color
        text.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        val y = box.centerY() - (text.ascent() + text.descent()) / 2
        canvas.drawText(label, box.centerX(), y, text)
    }

    private fun drawPreview(canvas: Canvas, b: KeyBox) {
        // Overlaps the top of the key so even top-row previews stay inside the keyboard window.
        val w = b.face.width() * 1.25f
        val h = b.face.height() * 1.05f
        val bottom = b.face.top + b.face.height() * 0.35f
        tmp.set(b.face.centerX() - w / 2, bottom - h, b.face.centerX() + w / 2, bottom)
        if (tmp.left < 0) tmp.offset(-tmp.left, 0f)
        if (tmp.right > width) tmp.offset(width - tmp.right, 0f)
        fill.color = theme.shadow
        canvas.drawRoundRect(tmp.left, tmp.top + dp(1.5f), tmp.right, tmp.bottom + dp(1.5f), radius, radius, fill)
        fill.color = theme.key
        canvas.drawRoundRect(tmp, radius, radius, fill)
        val key = b.key
        val isLetter = key.code in 'a'.code..'z'.code
        val label = if (isLetter && shift != ShiftState.OFF) key.label.uppercase() else key.label
        drawLabel(canvas, label, tmp, sp(30f), theme.label)
    }

    private fun drawPopup(canvas: Canvas, p: Pointer, options: List<String>) {
        val r = p.popupRect
        fill.color = theme.shadow
        canvas.drawRoundRect(r.left, r.top + dp(2f), r.right, r.bottom + dp(2f), radius, radius, fill)
        fill.color = theme.key
        canvas.drawRoundRect(r, radius, radius, fill)
        val cellW = r.width() / options.size
        options.forEachIndexed { i, opt ->
            tmp.set(r.left + i * cellW, r.top, r.left + (i + 1) * cellW, r.bottom)
            val selected = i == p.popupIndex
            if (selected) {
                fill.color = theme.accent
                val inset = dp(3f)
                canvas.drawRoundRect(tmp.left + inset, tmp.top + inset, tmp.right - inset, tmp.bottom - inset, radius, radius, fill)
            }
            drawLabel(canvas, opt, tmp, sp(22f), if (selected) theme.onAccent else theme.label)
        }
    }

    private fun darken(c: Int): Int {
        val f = 0.82f
        return (c and 0xFF000000.toInt()) or
            ((((c shr 16) and 0xFF) * f).toInt() shl 16) or
            ((((c shr 8) and 0xFF) * f).toInt() shl 8) or
            (((c and 0xFF) * f).toInt())
    }

    // ---- touch ----

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                // A new finger commits keys still held by other fingers (fast two-thumb typing).
                for (p in pointers.values.toList()) {
                    if (!p.handled && p.popup == null && !p.dragging && p.box?.key?.code != Code.SHIFT) {
                        p.box?.let { listener?.onKey(it.key) }
                        pointers.remove(p.id)
                    }
                }
                cancelTimers()
                val p = Pointer(e.getPointerId(i), boxAt(e.getX(i), e.getY(i)), e.getX(i), e.getY(i))
                pointers[p.id] = p
                p.box?.let {
                    listener?.onPress(it.key)
                    if (it.key.code == Code.SHIFT) {
                        // Shift acts on press so it can be held while typing a capital.
                        p.handled = true
                        listener?.onKey(it.key)
                    } else {
                        scheduleLongPress(p)
                    }
                }
                redraw()
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    val p = pointers[e.getPointerId(i)] ?: continue
                    onMove(p, e.getX(i), e.getY(i))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val p = pointers.remove(e.getPointerId(e.actionIndex))
                if (p != null) {
                    if (longPressPointer === p) cancelTimers()
                    val popup = p.popup
                    when {
                        popup != null -> popup.getOrNull(p.popupIndex)?.let { listener?.onPopupText(it) }
                        p.dragging || p.handled -> Unit
                        else -> p.box?.let { listener?.onKey(it.key) }
                    }
                }
                redraw()
            }
            MotionEvent.ACTION_CANCEL -> cancelAll()
        }
        return true
    }

    private fun onMove(p: Pointer, x: Float, y: Float) {
        val popup = p.popup
        if (popup != null) {
            val cellW = p.popupRect.width() / popup.size
            val idx = ((x - p.popupRect.left) / cellW).toInt().coerceIn(0, popup.size - 1)
            if (idx != p.popupIndex) { p.popupIndex = idx; redraw() }
            return
        }
        if (p.handled) return
        val key = p.box?.key ?: return
        if (key.code == Code.SPACE) {
            val step = dp(11f)
            if (!p.dragging && abs(x - p.downX) > dp(14f)) {
                p.dragging = true
                p.dragAnchorX = x
                if (longPressPointer === p) cancelTimers()
                redraw()
            }
            if (p.dragging) {
                val steps = ((x - p.dragAnchorX) / step).toInt()
                if (steps != 0) {
                    listener?.onCursorMove(steps)
                    p.dragAnchorX += steps * step
                }
            }
            return
        }
        // Sliding onto another key moves the press there (until a long press fires).
        val now = boxAt(x, y)
        if (now != null && now !== p.box && key.code != Code.DELETE && !now.cell.contains(p.downX, p.downY)) {
            if (abs(x - p.downX) > dp(8f) || abs(y - p.downY) > dp(8f)) {
                p.box = now
                if (longPressPointer === p) cancelTimers()
                scheduleLongPress(p)
                redraw()
            }
        }
    }

    private fun scheduleLongPress(p: Pointer) {
        val key = p.box?.key ?: return
        val wants = key.code == Code.DELETE || key.popup.isNotEmpty() || key.longPressCode != null
        if (!wants) return
        longPressPointer = p
        handler.postDelayed(longPressRunnable, if (key.code == Code.DELETE) 380L else 330L)
    }

    private fun onLongPress(p: Pointer) {
        val b = p.box ?: return
        val key = b.key
        when {
            key.code == Code.DELETE -> {
                p.handled = true
                repeatCount = 0
                repeatRunnable.run()
            }
            key.popup.isNotEmpty() -> {
                val upper = shift != ShiftState.OFF && key.code in 'a'.code..'z'.code
                val options = if (upper) key.popup.map { it.uppercase() } else key.popup
                val maxW = (width - 2 * padH) / options.size
                val cellW = minOf(b.face.width() * 1.05f, maxW)
                val total = cellW * options.size
                val h = b.face.height() * 0.95f
                var left = b.face.centerX() - cellW / 2
                left = left.coerceIn(padH, width - padH - total)
                val bottom = b.face.top + b.face.height() * 0.2f
                p.popupRect = RectF(left, bottom - h, left + total, bottom)
                p.popup = options
                p.popupIndex = 0
                listener?.onPress(key)
                redraw()
            }
            key.longPressCode != null -> {
                p.handled = true
                listener?.onLongPressAction(key.longPressCode)
                redraw()
            }
        }
    }

    private fun cancelTimers() {
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(repeatRunnable)
        longPressPointer = null
    }

    fun cancelAll() {
        cancelTimers()
        pointers.clear()
        redraw()
    }

    /** Previews and popups draw outside our bounds, so the whole window must repaint. */
    private fun redraw() {
        invalidate()
        (parent as? View)?.invalidate()
        rootView?.invalidate()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cancelAll()
    }
}
