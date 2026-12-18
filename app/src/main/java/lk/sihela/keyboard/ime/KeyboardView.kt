package lk.sihela.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper
import lk.sihela.keyboard.swipe.SwipeDecoder
import lk.sihela.keyboard.translit.Singlish
import kotlin.math.abs
import kotlin.math.hypot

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
        /** The finger moved to another long-press option or one cursor step: a light tick. */
        fun onSlide() {}
        /** One-handed side strip: 1 = move keys to the other side, 2 = back to full width. */
        fun onOneHanded(action: Int) {}
        /** Sliding left from delete: select this many words before the cursor (0 = none). */
        fun onDeleteSwipe(words: Int) {}
        /** The finger lifted after [onDeleteSwipe]: delete the selected words, or put the cursor back. */
        fun onDeleteSwipeEnd(delete: Boolean) {}
        /** A finger slid across the letters (swipe typing): the path it took. */
        fun onSwipe(xs: FloatArray, ys: FloatArray) {}
    }

    var listener: Listener? = null
    var style: KeyboardStyle = KeyboardStyle(KeyboardTheme.FROST)
        set(v) { field = v; keyTheme = v.theme.withKeyColor(v.keyColor); applyMetrics(); computeRects(); invalidate() }
    /** The theme with the user's key colour, used for everything drawn on the keys. */
    private var keyTheme: KeyboardTheme = KeyboardTheme.FROST
    val theme: KeyboardTheme get() = keyTheme
    var layout: KeyboardLayout = Layouts.alpha(false)
        set(v) {
            // Letters <-> symbols <-> numbers: the new labels fade in instead of snapping.
            if (field.kind != v.kind && isShown) { layoutAt = now(); settleLater(SWAP_MS.toLong()) }
            swapDir = if (field.kind != v.kind && isShown) nextSwapDir else 0
            nextSwapDir = 0
            field = v; cancelAll(); computeRects(); invalidate()
        }
    /** When the layout last changed kind, for the label fade-in. */
    private var layoutAt = 0L
    /** Which way the new page's keys slide in: 1 from the right (on to symbols), -1 from the left (back). */
    private var swapDir = 0
    private var nextSwapDir = 0
    /** When the keyboard last came up, for the keys rising into place ([playReveal]). */
    private var revealAt = 0L

    /** Shows [v], its keys sliding in from the right ([direction] 1) or the left (-1). */
    fun showLayout(v: KeyboardLayout, direction: Int) {
        nextSwapDir = direction
        layout = v
    }

    /** The keyboard came up: the rows rise into place, the bottom row first. */
    fun playReveal() {
        if (!motion()) return
        revealAt = now()
        layoutAt = revealAt
        invalidate()
        settleLater((REVEAL_MS + REVEAL_STAGGER_MS).toLong())
    }

    private val settle = Runnable { swapDir = 0; revealAt = 0L; layoutAt = 0L; invalidate() }

    /**
     * After [ms], draw the keys at rest. Frames can be skipped while the keyboard's window is
     * hidden or still sliding in; without this a key could stay half-way through its motion.
     */
    private fun settleLater(ms: Long) {
        removeCallbacks(settle)
        postDelayed(settle, ms + 60)
    }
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
    /** Slide left from delete to delete whole words. */
    var deleteSwipe = true
    /** Slide across the letters to type a word. */
    var swipeTyping = false
    /** How long a key is held before its long-press options open (delete repeats a little sooner). */
    var longPressMs = 420L
    /** Higher: a shorter slide starts a swipe (typing, delete, cursor). */
    var swipeSensitivity = 1f
    /**
     * Long-press options decided by the keyboard at the time (Sinhala vowel forms), in place of
     * the key's own [Key.popup]; null keeps the key's own.
     */
    var popupFor: ((Key) -> List<String>?)? = null

    private fun popupOf(key: Key): List<String> = popupFor?.invoke(key) ?: key.popup

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)
    /** Text follows the phone's font size, but only up to 115%: the keys themselves don't grow. */
    private fun sp(v: Float) = minOf(
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics),
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v * 1.15f, resources.displayMetrics),
    )

    // Spacing follows the clean One UI look: compact, nearly square keys with clear air
    // between them, more between rows than between keys.
    private val padH = dp(5.6f)
    private var padTop = dp(PAD_TOP_DP)
    private val padBottom = dp(PAD_BOTTOM_DP)
    private var gapH = dp(GAP_H_DP)
    private var gapV = dp(GAP_V_DP)
    private var radius = dp(KeyboardStyle.KEY_RADIUS_DP)
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val clipPath = android.graphics.Path()

    // ---- glass keys: a blurred copy of the background, made once and reused every frame ----
    private var glassShader: android.graphics.BitmapShader? = null
    private var glassStyle: KeyboardStyle? = null
    private var glassW = 0
    private var glassH = 0
    private val glassMatrix = android.graphics.Matrix()
    private val sheenMatrix = android.graphics.Matrix()
    private val sheenShader = android.graphics.LinearGradient(
        0f, 0f, 0f, 1f, 0xFFFFFFFF.toInt(), 0x00FFFFFF, android.graphics.Shader.TileMode.CLAMP,
    )
    /** One-handed mode: the strip beside the keys with "switch side" and "full width" buttons. */
    private val sideRect = RectF()
    private val sideSwap = RectF()
    private val sideExpand = RectF()
    private var enterShader: android.graphics.Shader? = null
    private var enterShaderKey: Long = 0

    private fun applyMetrics() {
        gapH = dp(GAP_H_DP * style.gapScale)
        gapV = dp(GAP_V_DP * style.gapScale)
        padTop = dp(style.topGapDp)
        radius = dp(style.keyRadiusDp)
    }

    // ---- accessibility: each drawn key is a virtual view TalkBack can find and press ----
    private inner class KeyAccess : ExploreByTouchHelper(this) {
        override fun getVirtualViewAt(x: Float, y: Float): Int {
            if (!sideRect.isEmpty && sideRect.contains(x, y)) return if (sideSwap.contains(x, y)) SIDE_SWAP_ID else SIDE_EXPAND_ID
            val b = boxAt(x, y) ?: return INVALID_ID
            return boxes.indexOf(b).takeIf { it >= 0 } ?: INVALID_ID
        }

        override fun getVisibleVirtualViews(ids: MutableList<Int>) {
            boxes.indices.forEach { ids += it }
            if (!sideRect.isEmpty) { ids += SIDE_SWAP_ID; ids += SIDE_EXPAND_ID }
        }

        override fun onPopulateNodeForVirtualView(id: Int, node: AccessibilityNodeInfoCompat) {
            val r = when (id) {
                SIDE_SWAP_ID -> sideSwap
                SIDE_EXPAND_ID -> sideExpand
                else -> boxes.getOrNull(id)?.face
            }
            node.contentDescription = when (id) {
                SIDE_SWAP_ID -> "Move keys to the other side"
                SIDE_EXPAND_ID -> "Full-width keyboard"
                else -> boxes.getOrNull(id)?.let { describe(it.key) } ?: ""
            }
            val bounds = Rect()
            (r ?: RectF(0f, 0f, 1f, 1f)).roundOut(bounds)
            @Suppress("DEPRECATION") node.setBoundsInParent(bounds)
            node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
        }

        override fun onPerformActionForVirtualView(id: Int, action: Int, args: android.os.Bundle?): Boolean {
            if (action != AccessibilityNodeInfoCompat.ACTION_CLICK) return false
            when (id) {
                SIDE_SWAP_ID -> listener?.onOneHanded(1)
                SIDE_EXPAND_ID -> listener?.onOneHanded(2)
                else -> {
                    val key = boxes.getOrNull(id)?.key ?: return false
                    listener?.onPress(key)
                    listener?.onKey(key)
                }
            }
            return true
        }
    }

    private val access = KeyAccess()

    /** What TalkBack says for a key. */
    private fun describe(key: Key): String = when (key.code) {
        Code.SHIFT -> when (shift) { ShiftState.OFF -> "Shift"; ShiftState.ON -> "Shift, on"; ShiftState.LOCKED -> "Caps lock, on" }
        Code.DELETE -> "Delete"
        Code.ENTER -> enterLabel ?: when (enterIcon) { Icon.SEARCH -> "Search"; Icon.SEND -> "Send"; else -> "Enter" }
        Code.SPACE -> "Space"
        Code.SYMBOLS -> if (layout.kind == LayoutKind.ALPHA) "Symbols" else "Symbols, page 3 of 3"
        Code.SYMBOLS2 -> "Symbols, page 1 of 3"
        Code.SYMBOLS3 -> "Symbols, page 2 of 3"
        Code.ALPHA -> "Letters"
        Code.LANG -> "Switch language"
        Code.EMOJI -> "Emoji"
        else -> {
            val isLetter = key.code in 'a'.code..'z'.code
            val label = when {
                key.isSinhalaLetter -> if (shift != ShiftState.OFF) key.shiftText!! else key.label
                else -> key.text ?: if (isLetter && shift != ShiftState.OFF) key.label.uppercase() else key.label
            }
            val hint = if (isLetter && sinhala && layout.kind == LayoutKind.ALPHA) Singlish.hintFor(if (shift != ShiftState.OFF) label else key.label) else null
            when {
                hint != null -> "$label, $hint"
                label == "," -> "Comma"
                label == "." -> "Full stop"
                else -> label
            }
        }
    }

    override fun dispatchHoverEvent(event: MotionEvent): Boolean =
        access.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)

    init {
        applyMetrics()
        ViewCompat.setAccessibilityDelegate(this, access)
    }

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
        var popupAt = 0L             // when the long-press popup opened, for its grow-in
        var popupIndex = 0
        var popupRect = RectF()
        var popupCols = 1            // long lists (Sinhala vowel forms) wrap into rows
        var dragging = false         // space-bar cursor drag, or delete-key word swipe
        var dragAnchorX = downX
        var swipeWords = 0           // words selected by a delete-key swipe
        var gesture = false          // swipe typing: the finger is sliding across the letters
        val xs = ArrayList<Float>().apply { add(downX) }
        val ys = ArrayList<Float>().apply { add(downY) }
    }

    private val pointers = LinkedHashMap<Int, Pointer>()

    /** The swipe-typing trail being drawn (and faded out after the finger lifts). */
    private var trail: Pointer? = null
    private var trailUpAt = 0L
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val trailPath = android.graphics.Path()

    /** Where the letter keys are, for the swipe decoder. */
    fun swipeKeys(): SwipeDecoder.Keys {
        val x = FloatArray(26) { Float.NaN }
        val y = FloatArray(26) { Float.NaN }
        var w = 0f
        for (b in boxes) {
            val c = b.key.code
            if (c in 'a'.code..'z'.code) {
                x[c - 'a'.code] = b.face.centerX()
                y[c - 'a'.code] = b.face.centerY()
                w = maxOf(w, b.cell.width())
            }
        }
        return SwipeDecoder.Keys(x, y, if (w > 0f) w else dp(36f))
    }

    private fun endGesture(p: Pointer) {
        trailUpAt = now()
        listener?.onSwipe(p.xs.toFloatArray(), p.ys.toFloatArray())
    }

    // ---- press animation ----
    /**
     * One touch on one key: drives the ripple from the finger and the fade back after release.
     * Keys answer on the very first frame (no fade in), then ease out over [RELEASE_MS].
     */
    private class Fx(val box: KeyBox, val x: Float, val y: Float, val downAt: Long) {
        var upAt = 0L
    }
    private val effects = ArrayList<Fx>()
    private var previewBox: KeyBox? = null
    private var previewAt = 0L
    /** When the finger left the previewed key: the preview then fades out over [PREVIEW_OUT_MS]. */
    private var previewUpAt = 0L
    /** Label opacity while a new layout fades in (1 = settled). */
    private var labelFade = 1f

    /** False when the phone's "Remove animations" is on: everything then settles at once. */
    private fun motion() = android.animation.ValueAnimator.areAnimatorsEnabled()

    private fun pressFx(box: KeyBox, x: Float, y: Float) {
        effects.removeAll { it.box === box && it.upAt != 0L }
        effects += Fx(box, x, y, now())
    }

    private fun releaseFx(box: KeyBox?) {
        if (box == null) return
        val t = now()
        effects.forEach { if (it.box === box && it.upAt == 0L) it.upAt = t }
    }

    private fun now() = android.os.SystemClock.uptimeMillis()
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

    /** Natural height for [rows] row units (see [Row.height]) at [rowHeightDp] each. */
    fun heightFor(rows: Float, rowHeightDp: Float): Int =
        (padTop + padBottom + rows * dp(rowHeightDp)).toInt()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = computeRects()

    private fun computeRects() {
        boxes.clear()
        if (width == 0 || height == 0) return
        val rows = layout.rows
        val rowUnit = (height - padTop - padBottom) / layout.heightUnits
        val side = if (style.oneHanded != 0) width * 0.15f else 0f
        val keysLeft = if (style.oneHanded == 2) side else 0f
        // Split (tablets, foldables): a gap down the middle, letters left and right of it.
        val splitGap = if (splitNow()) width * SPLIT_GAP else 0f
        val unitW = (width - side - splitGap - 2 * padH) / layout.units
        sideRect.setEmpty()
        if (side > 0f) {
            if (style.oneHanded == 1) sideRect.set(width - side, padTop, width.toFloat(), height - padBottom)
            else sideRect.set(0f, padTop, side, height - padBottom)
            val mid = sideRect.centerY()
            sideSwap.set(sideRect.left, sideRect.top, sideRect.right, mid)
            sideExpand.set(sideRect.left, mid, sideRect.right, sideRect.bottom)
        }
        var top = padTop
        rows.forEach { row ->
            val rowH = rowUnit * row.height
            val rowUnits = row.keys.sumOf { it.width.toDouble() }.toFloat()
            var x = keysLeft + padH + (layout.units - rowUnits) * unitW / 2
            val (cut, wide) = if (splitGap > 0f) splitPoint(row, rowUnits) else (-1 to null)
            for ((i, key) in row.keys.withIndex()) {
                if (i == cut) x += splitGap
                val w = key.width * unitW + if (key === wide) splitGap else 0f
                if (key.code != Code.SPACER) {
                    val cell = RectF(x, top, x + w, top + rowH)
                    // Key width: every key gives up (or gains) the same amount on each side.
                    val inset = (gapH / 2 + (unitW - gapH) * (1f - style.keyWidthScale) / 2).coerceIn(dp(0.5f), w / 2 - dp(4f))
                    val face = RectF(x + inset, top + gapV / 2, x + w - inset, top + rowH - gapV / 2)
                    boxes += KeyBox(key, cell, face)
                }
                x += w
            }
            top += rowH
        }
        access.invalidateRoot()
        // Keys keep their identity across a re-measure (theme change, input restart): point any
        // finger still down, and its animation, at the key's new box so the press isn't lost.
        if (pointers.isNotEmpty() || effects.isNotEmpty()) {
            val byKey = boxes.associateBy { it.key }
            for (p in pointers.values) p.box = p.box?.let { byKey[it.key] }
            effects.replaceAll { fx -> byKey[fx.box.key]?.let { nb -> Fx(nb, fx.x, fx.y, fx.downAt).also { it.upAt = fx.upAt } } ?: fx }
        }
    }

    private fun splitNow() = style.split && style.oneHanded == 0 &&
        (layout.kind == LayoutKind.ALPHA || layout.kind.isSymbols)

    /**
     * Where [row] splits: the index of the first key on the right half, or a wide key (the
     * space bar) that crosses the middle and stretches over the gap instead.
     */
    private fun splitPoint(row: Row, rowUnits: Float): Pair<Int, Key?> {
        val mid = rowUnits / 2
        var start = 0f
        var best = 0
        var bestDist = Float.MAX_VALUE
        for ((i, key) in row.keys.withIndex()) {
            val end = start + key.width
            if (start < mid && end > mid && key.width >= 2.5f) return -1 to key
            val d = abs(start - mid)
            if (d <= bestDist) { bestDist = d; best = i }
            start = end
        }
        return best to null
    }

    private fun boxAt(x: Float, y: Float): KeyBox? {
        boxes.firstOrNull { it.cell.contains(x, y) }?.let { return it }
        if (boxes.isEmpty()) return null
        // In a spacer, the side margins or above/below the rows: nearest key in the nearest row.
        val top = boxes.minOf { it.cell.top }
        val bottom = boxes.maxOf { it.cell.bottom }
        val cy = y.coerceIn(top, bottom - 0.5f)
        val rowBoxes = boxes.filter { cy >= it.cell.top && cy < it.cell.bottom }
        return rowBoxes.minByOrNull { abs(it.cell.centerX() - x) }
    }

    // ---- drawing ----

    override fun onDraw(canvas: Canvas) {
        // The background (gradient, glows or photo) is drawn by the keyboard's root view.
        if (!sideRect.isEmpty) drawSideStrip(canvas)
        val t = now()
        val pressed = pointers.values.mapNotNull { if (it.dragging || it.gesture) null else it.box }.toSet()
        if (!motion()) effects.removeAll { it.upAt != 0L }
        effects.removeAll { it.upAt != 0L && t - it.upAt > RELEASE_MS }
        var animating = false
        val sinceLayout = t - layoutAt
        labelFade = if (sinceLayout >= LAYOUT_FADE_MS || !motion()) 1f
        else 0.2f + 0.8f * easeOut(sinceLayout.toFloat() / LAYOUT_FADE_MS)
        if (labelFade < 1f) animating = true
        val backdrop = glassBackdrop()
        val sinceReveal = t - revealAt
        val revealing = motion() && sinceReveal < REVEAL_MS + REVEAL_STAGGER_MS
        val swap = if (motion() && swapDir != 0 && sinceLayout < SWAP_MS) 1f - easeOut(sinceLayout.toFloat() / SWAP_MS) else 0f
        if (revealing || swap > 0f) animating = true
        for (b in boxes) {
            val amount = if (b in pressed) 1f else {
                val fx = effects.lastOrNull { it.box === b }
                if (fx == null) 0f else 1f - easeOut(((t - fx.upAt).toFloat() / RELEASE_MS).coerceIn(0f, 1f))
            }
            if (amount > 0f && b !in pressed) animating = true
            var dy = 0f
            if (revealing) {
                // Lower rows start first, so the keys seem to rise up with the keyboard.
                val delay = (1f - b.cell.top / height.coerceAtLeast(1)) * REVEAL_STAGGER_MS
                dy = (1f - easeOut(((sinceReveal - delay) / REVEAL_MS).coerceIn(0f, 1f))) * dp(16f)
            }
            val dx = swap * swapDir * dp(22f)
            if (dx != 0f || dy != 0f) {
                canvas.save()
                canvas.translate(dx, dy)
                drawKey(canvas, b, amount, t, backdrop)
                canvas.restore()
            } else {
                drawKey(canvas, b, amount, t, backdrop)
            }
        }
        if (motion()) for (fx in effects) if (t - fx.downAt < RIPPLE_MS) animating = true
        val active = pointers.values.lastOrNull()
        if (active != null) {
            val popup = active.popup
            if (popup != null) drawPopup(canvas, active, popup)
            else if (showPreview && !active.dragging && !active.gesture) active.box?.let {
                if (it.key.isChar && it.key.code != Code.SPACE) {
                    if (previewBox !== it) { previewBox = it; previewAt = t }
                    previewUpAt = 0L
                    val grow = if (motion()) easeOut(((t - previewAt).toFloat() / PREVIEW_MS).coerceIn(0f, 1f)) else 1f
                    if (grow < 1f) animating = true
                    drawPreview(canvas, it, grow)
                }
            }
        } else {
            // The finger lifted: the preview sinks back into its key and fades, instead of vanishing.
            val last = previewBox
            if (last != null && showPreview && motion() && last in boxes) {
                if (previewUpAt == 0L) previewUpAt = t
                val out = (t - previewUpAt).toFloat() / PREVIEW_OUT_MS
                if (out < 1f) {
                    val e = easeOut(out)
                    drawPreview(canvas, last, 1f - 0.35f * e, alpha = 1f - e)
                    animating = true
                } else previewBox = null
            } else previewBox = null
        }
        trail?.let { tp ->
            val age = if (trailUpAt == 0L) 0L else t - trailUpAt
            if (age >= TRAIL_FADE_MS) { trail = null; return@let }
            val fade = 1f - age.toFloat() / TRAIL_FADE_MS
            trailPath.reset()
            // The newest part of the line is drawn; the oldest points drop off as it grows.
            val from = maxOf(0, tp.xs.size - 120)
            trailPath.moveTo(tp.xs[from], tp.ys[from])
            for (i in from + 1 until tp.xs.size) trailPath.lineTo(tp.xs[i], tp.ys[i])
            trailPaint.strokeWidth = dp(5f)
            trailPaint.color = withAlpha(theme.accent, 0.75f * fade)
            canvas.drawPath(trailPath, trailPaint)
            if (trailUpAt != 0L) animating = true
        }
        if (animating) {
            postInvalidateOnAnimation()
            // Previews and popups reach above this view: the window repaints them.
            if (active != null || previewBox != null) (rootView ?: this).postInvalidateOnAnimation()
        }
    }

    private fun easeOut(x: Float): Float = 1f - (1f - x) * (1f - x) * (1f - x)

    private fun drawSideStrip(canvas: Canvas) {
        val size = minOf(sideRect.width() * 0.62f, dp(40f))
        for ((r, icon) in listOf(sideSwap to (if (style.oneHanded == 1) Icon.FORWARD else Icon.BACK), sideExpand to Icon.EXPAND)) {
            tmp.set(r.centerX() - size / 2, r.centerY() - size / 2, r.centerX() + size / 2, r.centerY() + size / 2)
            fill.shader = null
            fill.color = withAlpha(theme.keyFunction, style.keyOpacity)
            canvas.drawOval(tmp, fill)
            val ib = RectF(tmp).apply { inset(size * 0.22f, size * 0.22f) }
            Icons.draw(canvas, icon, ib, theme.label, iconPaint)
        }
    }

    private fun withAlpha(color: Int, factor: Float): Int {
        if (factor >= 0.999f) return color
        val a = (((color ushr 24) and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (color and 0x00FFFFFF) or (a shl 24)
    }

    private fun enterShaderFor(face: RectF): android.graphics.Shader? {
        if (theme.accent == theme.accentEnd) return null
        val key = (face.left.toLong() shl 32) or (face.right.toLong() shl 16) or theme.accent.toLong().and(0xFFFF)
        if (enterShader == null || enterShaderKey != key) {
            enterShader = android.graphics.LinearGradient(
                face.left, face.top, face.right, face.bottom, theme.accent, theme.accentEnd, android.graphics.Shader.TileMode.CLAMP,
            )
            enterShaderKey = key
        }
        return enterShader
    }

    /**
     * The blurred background behind this view, for glass keys: built when the look or the
     * keyboard size changes, then only moved into place.
     */
    private fun glassBackdrop(): android.graphics.Shader? {
        if (style.glass <= 0f) return null
        // The view that paints the background (the keyboard root), and where we sit inside it.
        var v: View = this
        var dx = 0f
        var dy = 0f
        while (v.background !is KeyboardBackground) {
            dx += v.left
            dy += v.top
            v = v.parent as? View ?: return null
        }
        val w = v.width
        val h = v.height
        // Checked every frame, so without allocating: same look (a new style object with the same
        // background and glass counts as the same) and same size means the backdrop still fits.
        val old = glassStyle
        val same = old != null && w == glassW && h == glassH && (old === style || (
            old.theme == style.theme && old.photo === style.photo && old.photoDim == style.photoDim && old.glass == style.glass))
        if (!same) {
            glassStyle = style
            glassW = w
            glassH = h
            glassShader = GlassBackdrop.make(style, w, h, style.glass)?.let {
                android.graphics.BitmapShader(it, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
            }
        }
        val shader = glassShader ?: return null
        glassMatrix.setScale(GlassBackdrop.SCALE.toFloat(), GlassBackdrop.SCALE.toFloat())
        glassMatrix.postTranslate(-dx, -dy)
        shader.setLocalMatrix(glassMatrix)
        return shader
    }

    private fun drawKey(canvas: Canvas, b: KeyBox, amount: Float, t: Long, backdrop: android.graphics.Shader?) {
        val key = b.key
        val isEnter = key.code == Code.ENTER
        val glassy = backdrop != null && !isEnter
        // Glass keys are tinted, not filled: the blurred background shows through the colour.
        val opacity = if (glassy) minOf(style.keyOpacity, 1f - 0.6f * style.glass) else style.keyOpacity
        val base = when {
            isEnter -> theme.accent
            // Shift on or locked is filled, so its state shows in every theme.
            key.code == Code.SHIFT && shift != ShiftState.OFF -> withAlpha(theme.keyPressed, opacity)
            key.isFunction -> withAlpha(theme.keyFunction, opacity)
            key.code == '.'.code || key.code == ','.code ->
                withAlpha(if (layout.kind == LayoutKind.ALPHA) theme.keyFunction else theme.key, opacity)
            else -> withAlpha(theme.key, opacity)
        }
        // A shadow under a see-through key would show through it as a dark smudge.
        if (style.shadows && theme.shadow != 0 && (opacity >= 0.95f || isEnter) && !glassy) {
            fill.shader = null
            fill.color = theme.shadow
            tmp.set(b.face); tmp.offset(0f, dp(1.2f))
            canvas.drawRoundRect(tmp, radius, radius, fill)
        }
        // A pressed key sinks onto its shadow, so it feels pushed in rather than just recoloured.
        val sink = if (style.shadows && theme.shadow != 0 && !glassy) dp(1.2f) * amount else 0f
        canvas.save()
        canvas.translate(0f, sink)
        if (glassy) {
            fill.color = 0xFF000000.toInt()
            fill.shader = backdrop
            fill.isFilterBitmap = true
            canvas.drawRoundRect(b.face, radius, radius, fill)
            fill.shader = null
        }
        fill.color = base
        fill.shader = if (isEnter) enterShaderFor(b.face) else null
        canvas.drawRoundRect(b.face, radius, radius, fill)
        fill.shader = null
        if (glassy) {
            // Light catching the top of the glass: a soft sheen fading down and a bright rim.
            sheenMatrix.setScale(1f, b.face.height() * 0.7f)
            sheenMatrix.postTranslate(0f, b.face.top)
            sheenShader.setLocalMatrix(sheenMatrix)
            fill.shader = sheenShader
            fill.color = 0xFF000000.toInt()
            fill.alpha = ((if (theme.dark) 0.16f else 0.4f) * style.glass * 255).toInt().coerceIn(0, 255)
            canvas.drawRoundRect(b.face, radius, radius, fill)
            fill.shader = null
            fill.alpha = 255
            outline.strokeWidth = dp(1f)
            outline.color = withAlpha(0xFFFFFFFF.toInt(), (if (theme.dark) 0.22f else 0.6f) * style.glass)
            val half = outline.strokeWidth / 2
            tmp.set(b.face); tmp.inset(half, half)
            canvas.drawRoundRect(tmp, radius - half, radius - half, outline)
        }
        if (style.keyOutline && !isEnter) {
            // A hairline edge in the label colour: soft enough to frame the key, not box it in.
            outline.strokeWidth = dp(1f)
            outline.color = withAlpha(theme.label, if (theme.dark) 0.2f else 0.16f)
            val half = outline.strokeWidth / 2
            tmp.set(b.face); tmp.inset(half, half)
            canvas.drawRoundRect(tmp, radius - half, radius - half, outline)
        }
        if (amount > 0f) {
            val over = if (isEnter) darken(theme.accent) else theme.keyPressed
            fill.color = withAlpha(over, amount)
            canvas.drawRoundRect(b.face, radius, radius, fill)
            drawRipple(canvas, b, isEnter, t)
        }

        val fg = withAlpha(if (isEnter) theme.onAccent else theme.label, labelFade)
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
                if (label != null) drawLabel(canvas, label, b.face, fitSize(label, sp(15f) * style.labelScale, b.face.width() - dp(8f), true), fg, bold = true)
                else Icons.draw(canvas, enterIcon, iconBox, fg, iconPaint)
            }
            Code.SPACE -> drawLabel(canvas, if (layout.kind == LayoutKind.PHONE) "␣" else spaceLabel, b.face, sp(13f) * style.labelScale, withAlpha(theme.labelHint, labelFade))
            Code.LANG -> drawLabel(canvas, langLabel, b.face, sp(if (langLabel.length > 2) 15f else 16f) * style.labelScale, fg, bold = true)
            Code.SYMBOLS, Code.ALPHA, Code.SYMBOLS2, Code.SYMBOLS3 ->
                drawLabel(canvas, key.label, b.face, fitSize(key.label, sp(15f) * style.labelScale, b.face.width() - dp(8f), true), fg, bold = true)
            else -> {
                val isLetter = key.code in 'a'.code..'z'.code
                val label = when {
                    key.isSinhalaLetter -> if (shift != ShiftState.OFF) key.shiftText!! else key.label
                    isLetter && shift != ShiftState.OFF -> key.label.uppercase()
                    else -> key.label
                }
                val size = when {
                    key.isSinhalaLetter -> sp(19f)
                    layout.kind == LayoutKind.NUMBER || layout.kind == LayoutKind.PHONE || layout.kind == LayoutKind.DATETIME -> sp(24f)
                    label.length > 1 -> sp(16f)
                    isLetter -> sp(20f)
                    else -> sp(19f)
                }
                drawLabel(canvas, label, b.face, size * style.labelScale, fg, bold = style.boldLabels)
                val hint = hintFor(key, isLetter)
                if (hint != null) {
                    text.textSize = sp(10f) * style.labelScale.coerceAtMost(1.15f)
                    text.color = withAlpha(theme.labelHint, labelFade)
                    text.typeface = faceFor(hint, false)
                    // Rounder corners: the hint moves in a little so the curve doesn't cut it.
                    val inward = ((radius - dp(8f)) * 0.4f).coerceAtLeast(0f)
                    canvas.drawText(hint, b.face.right - dp(7f) - inward, b.face.top + minOf(dp(12.5f), b.face.height() * 0.34f) + inward, text)
                }
            }
        }
        canvas.restore()
    }

    /** A soft circle that spreads from where the finger landed and fades with the key. */
    private fun drawRipple(canvas: Canvas, b: KeyBox, onAccent: Boolean, t: Long) {
        if (!motion()) return
        val fx = effects.lastOrNull { it.box === b } ?: return
        val grow = easeOut(((t - fx.downAt).toFloat() / RIPPLE_MS).coerceIn(0f, 1f))
        val fade = if (fx.upAt == 0L) 1f else 1f - ((t - fx.upAt).toFloat() / RELEASE_MS).coerceIn(0f, 1f)
        if (fade <= 0f) return
        val cx = fx.x.coerceIn(b.face.left, b.face.right)
        val cy = fx.y.coerceIn(b.face.top, b.face.bottom)
        val far = maxOf(
            kotlin.math.hypot(cx - b.face.left, cy - b.face.top), kotlin.math.hypot(b.face.right - cx, cy - b.face.top),
            kotlin.math.hypot(cx - b.face.left, b.face.bottom - cy), kotlin.math.hypot(b.face.right - cx, b.face.bottom - cy),
        )
        val r = far * (0.3f + 0.7f * grow)
        val color = if (onAccent) theme.onAccent else theme.accent
        fill.color = withAlpha(color, (if (onAccent) 0.22f else 0.26f) * fade)
        canvas.save()
        clipPath.rewind()
        clipPath.addRoundRect(b.face, radius, radius, android.graphics.Path.Direction.CW)
        canvas.clipPath(clipPath)
        canvas.drawCircle(cx, cy, r, fill)
        canvas.restore()
    }

    private fun hintFor(key: Key, isLetter: Boolean): String? {
        if (layout.kind != LayoutKind.ALPHA) return null
        if (key.longPressCode == Code.EMOJI) return "☺"
        // Wijesekara: the letter the key types with (or without) shift.
        if (key.isSinhalaLetter) return if (!showHints) null else if (shift != ShiftState.OFF) key.label else key.shiftText
        if (isLetter && sinhala && showHints) {
            val letter = if (shift != ShiftState.OFF) key.label.uppercase() else key.label
            return Singlish.hintFor(letter) ?: Singlish.hintFor(key.label)
        }
        val first = key.popup.firstOrNull() ?: return null
        return if (first.length == 1 && first[0].isDigit()) first else null
    }

    /** [size], or smaller so [label] fits in [maxWidth] ("Done", "Next" with large letters). */
    private fun fitSize(label: String, size: Float, maxWidth: Float, bold: Boolean): Float {
        text.textSize = size
        text.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        val w = text.measureText(label)
        return if (w <= maxWidth || w <= 0f) size else size * maxWidth / w
    }

    /** The user's Sinhala font for Sinhala text, the phone's font for everything else. */
    private fun faceFor(label: String, bold: Boolean): Typeface {
        val f = style.sinhalaFont
        if (f != null && SinhalaFont.isSinhala(label)) return if (bold) f.bold else f.regular
        return if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun drawLabel(canvas: Canvas, label: String, box: RectF, size: Float, color: Int, bold: Boolean = false) {
        text.textSize = size
        text.color = color
        text.typeface = faceFor(label, bold)
        val y = box.centerY() - (text.ascent() + text.descent()) / 2
        canvas.drawText(label, box.centerX(), y, text)
    }

    private fun drawPreview(canvas: Canvas, b: KeyBox, grow: Float, alpha: Float = 1f) {
        // Overlaps the top of the key so even top-row previews stay inside the keyboard window.
        // It rises out of the key: starts a little smaller and settles at full size.
        val scale = 0.82f + 0.18f * grow
        val w = b.face.width() * 1.25f * scale
        val h = b.face.height() * 1.05f * scale
        val bottom = b.face.top + b.face.height() * 0.35f
        tmp.set(b.face.centerX() - w / 2, bottom - h, b.face.centerX() + w / 2, bottom)
        if (tmp.left < 0) tmp.offset(-tmp.left, 0f)
        if (tmp.right > width) tmp.offset(width - tmp.right, 0f)
        // Fading out: one translucent layer the size of the preview (only for a few frames).
        val layer = if (alpha < 1f) canvas.saveLayerAlpha(tmp.left, tmp.top, tmp.right, tmp.bottom + dp(2f), (alpha * 255).toInt().coerceIn(0, 255)) else -1
        fill.color = theme.shadow
        canvas.drawRoundRect(tmp.left, tmp.top + dp(1.5f), tmp.right, tmp.bottom + dp(1.5f), radius, radius, fill)
        fill.color = theme.popup
        canvas.drawRoundRect(tmp, radius, radius, fill)
        val key = b.key
        val isLetter = key.code in 'a'.code..'z'.code
        val label = if (isLetter && shift != ShiftState.OFF) key.label.uppercase() else key.label
        drawLabel(canvas, label, tmp, sp(30f) * scale, theme.label)
        if (layer >= 0) canvas.restoreToCount(layer)
    }

    private fun drawPopup(canvas: Canvas, p: Pointer, options: List<String>) {
        val r = p.popupRect
        // It grows up out of the key (from 85%), easing out over [POPUP_MS].
        val grow = if (motion()) easeOut(((now() - p.popupAt).toFloat() / POPUP_MS).coerceIn(0f, 1f)) else 1f
        canvas.save()
        if (grow < 1f) {
            val s = 0.85f + 0.15f * grow
            canvas.scale(s, s, p.box?.face?.centerX()?.coerceIn(r.left, r.right) ?: r.centerX(), r.bottom)
            (rootView ?: this).postInvalidateOnAnimation()
        }
        fill.color = theme.shadow
        canvas.drawRoundRect(r.left, r.top + dp(2f), r.right, r.bottom + dp(2f), radius, radius, fill)
        fill.color = theme.popup
        canvas.drawRoundRect(r, radius, radius, fill)
        val cols = p.popupCols.coerceAtLeast(1)
        val rows = (options.size + cols - 1) / cols
        val cellW = r.width() / cols
        val cellH = r.height() / rows
        options.forEachIndexed { i, opt ->
            val cx = i % cols
            val cy = rows - 1 - i / cols
            tmp.set(r.left + cx * cellW, r.top + cy * cellH, r.left + (cx + 1) * cellW, r.top + (cy + 1) * cellH)
            val selected = i == p.popupIndex
            if (selected) {
                fill.color = theme.accent
                val inset = dp(3f)
                val inner = (radius - inset).coerceAtLeast(dp(2f))
                canvas.drawRoundRect(tmp.left + inset, tmp.top + inset, tmp.right - inset, tmp.bottom - inset, inner, inner, fill)
            }
            drawLabel(canvas, opt, tmp, if (rows > 1) sp(19f) else sp(22f), if (selected) theme.onAccent else theme.label)
        }
        canvas.restore()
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
                    if (p.gesture) {
                        endGesture(p)
                        pointers.remove(p.id)
                        continue
                    }
                    if (!p.handled && p.popup == null && !p.dragging && p.box?.key?.code != Code.SHIFT) {
                        p.box?.let { listener?.onKey(it.key) }
                        releaseFx(p.box)
                        pointers.remove(p.id)
                    }
                }
                cancelTimers()
                if (!sideRect.isEmpty && sideRect.contains(e.getX(i), e.getY(i))) {
                    listener?.onOneHanded(if (sideSwap.contains(e.getX(i), e.getY(i))) 1 else 2)
                    return true
                }
                val p = Pointer(e.getPointerId(i), boxAt(e.getX(i), e.getY(i)), e.getX(i), e.getY(i))
                pointers[p.id] = p
                p.box?.let {
                    pressFx(it, p.downX, p.downY)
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
                    releaseFx(p.box)
                    if (longPressPointer === p) cancelTimers()
                    val popup = p.popup
                    when {
                        popup != null -> popup.getOrNull(p.popupIndex)?.let { listener?.onPopupText(it) }
                        p.gesture -> endGesture(p)
                        p.dragging && p.box?.key?.code == Code.DELETE -> listener?.onDeleteSwipeEnd(p.swipeWords > 0)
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
            val cols = p.popupCols.coerceAtLeast(1)
            val rows = (popup.size + cols - 1) / cols
            val cellW = p.popupRect.width() / cols
            val cellH = p.popupRect.height() / rows
            val col = ((x - p.popupRect.left) / cellW).toInt().coerceIn(0, cols - 1)
            // The first options sit in the bottom row, nearest the finger (which starts below the
            // pop-up, on the key); sliding up reaches the rows above.
            val row = ((p.popupRect.bottom - y) / cellH).toInt().coerceIn(0, rows - 1)
            val idx = (row * cols + col).coerceIn(0, popup.size - 1)
            if (idx != p.popupIndex) { p.popupIndex = idx; listener?.onSlide(); redraw() }
            return
        }
        if (p.handled) return
        val key = p.box?.key ?: return
        if (key.code == Code.SPACE) {
            val step = dp(11f)
            if (!p.dragging && abs(x - p.downX) > dp(14f) / swipeSensitivity) {
                p.dragging = true
                p.dragAnchorX = x
                if (longPressPointer === p) cancelTimers()
                redraw()
            }
            if (p.dragging) {
                val steps = ((x - p.dragAnchorX) / step).toInt()
                if (steps != 0) {
                    listener?.onCursorMove(steps)
                    listener?.onSlide()
                    p.dragAnchorX += steps * step
                }
            }
            return
        }
        if (swipeTyping && (p.gesture || (key.code in 'a'.code..'z'.code && pointers.size == 1))) {
            p.xs += x
            p.ys += y
            if (!p.gesture) {
                val cell = p.box?.cell?.width() ?: dp(36f)
                if (hypot(x - p.downX, y - p.downY) > cell * 0.7f / swipeSensitivity) {
                    p.gesture = true
                    if (longPressPointer === p) cancelTimers()
                    releaseFx(p.box)
                    trail = p
                    trailUpAt = 0L
                }
            }
            if (p.gesture) { redraw(); return }
        }
        if (key.code == Code.DELETE && deleteSwipe) {
            val start = dp(22f) / swipeSensitivity
            if (!p.dragging && p.downX - x > start) {
                p.dragging = true
                if (longPressPointer === p) cancelTimers()
                redraw()
            }
            if (p.dragging) {
                // One more word for every ~3/4 of a key the finger slides.
                val words = ((p.downX - x - start) / (dp(26f) / swipeSensitivity) + 1).toInt().coerceAtLeast(0)
                if (words != p.swipeWords) {
                    p.swipeWords = words
                    listener?.onDeleteSwipe(words)
                    listener?.onSlide()
                }
            }
            return
        }
        // Sliding onto another key moves the press there (until a long press fires).
        val now = boxAt(x, y)
        if (now != null && now !== p.box && key.code != Code.DELETE && !now.cell.contains(p.downX, p.downY)) {
            if (abs(x - p.downX) > dp(8f) || abs(y - p.downY) > dp(8f)) {
                releaseFx(p.box)
                pressFx(now, x, y)
                p.box = now
                if (longPressPointer === p) cancelTimers()
                scheduleLongPress(p)
                redraw()
            }
        }
    }

    private fun scheduleLongPress(p: Pointer) {
        val key = p.box?.key ?: return
        val wants = key.code == Code.DELETE || popupOf(key).isNotEmpty() || key.longPressCode != null
        if (!wants) return
        longPressPointer = p
        // Popups wait a little longer than a slow tap, so a deliberate press on the top row
        // types its letter rather than opening the digit.
        handler.postDelayed(longPressRunnable, if (key.code == Code.DELETE) (longPressMs - 40L).coerceAtLeast(200L) else longPressMs)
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
            popupOf(key).isNotEmpty() -> {
                val own = popupFor?.invoke(key)
                val upper = own == null && shift != ShiftState.OFF && key.code in 'a'.code..'z'.code
                val options = own ?: if (upper) key.popup.map { it.uppercase() } else key.popup
                // Up to a row of keys wide; more options wrap into rows (cells at least 34dp wide).
                val avail = width - 2 * padH
                val cols = minOf(options.size, maxOf(1, (avail / dp(34f)).toInt()), if (options.size > 10) 8 else options.size)
                val rows = (options.size + cols - 1) / cols
                val cellW = minOf(b.face.width() * 1.05f, avail / cols)
                val total = cellW * cols
                val h = b.face.height() * (if (rows > 1) 0.85f else 0.95f)
                var left = b.face.centerX() - cellW / 2
                // coerceIn would throw when float rounding makes the range empty.
                left = left.coerceAtMost(width - padH - total).coerceAtLeast(padH)
                var bottom = b.face.top + b.face.height() * 0.2f
                // Never above the top bar, where the window ends: overlap the keys instead.
                val ceiling = -dp(HeaderBar.HEIGHT_DP) + dp(2f)
                if (bottom - h * rows < ceiling) bottom = ceiling + h * rows
                p.popupRect = RectF(left, bottom - h * rows, left + total, bottom)
                p.popupCols = cols
                p.popup = options
                p.popupAt = now()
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
        // A delete swipe cut short (rotation, keyboard hidden) puts the cursor back.
        if (pointers.values.any { it.dragging && it.swipeWords > 0 && it.box?.key?.code == Code.DELETE }) {
            listener?.onDeleteSwipeEnd(false)
        }
        pointers.clear()
        effects.clear()
        trail = null
        redraw()
    }

    /** Previews and popups draw outside our bounds, so the whole window must repaint. */
    private fun redraw() {
        invalidate()
        (parent as? View)?.invalidate()
        rootView?.invalidate()
    }

    companion object {
        /**
         * Height of one normal row, key plus the gap around it. Rows and side margins match
         * the Samsung keyboard measured on a Galaxy S25 Ultra; the gaps are a little wider
         * than its 6.6dp / 11.3dp for a lighter look (38dp tall keys, 7.4dp apart, 12dp
         * between rows). "Space between keys" scales both gaps.
         */
        const val ROW_HEIGHT_DP = 50.4f
        /** Space between the top bar and the first row (a setting; this is the default). */
        const val PAD_TOP_DP = 12f
        /** The split gap, as a share of the keyboard width. */
        const val SPLIT_GAP = 0.2f
        const val PAD_BOTTOM_DP = 6f
        private const val GAP_H_DP = 7.4f
        private const val GAP_V_DP = 12f
        private const val RELEASE_MS = 140L
        private const val SIDE_SWAP_ID = 10_000
        private const val SIDE_EXPAND_ID = 10_001
        private const val RIPPLE_MS = 260L
        private const val PREVIEW_MS = 70L
        private const val PREVIEW_OUT_MS = 110L
        private const val POPUP_MS = 140L
        private const val LAYOUT_FADE_MS = 160L
        /** Keys rising into place when the keyboard opens: each row's time, and the delay up to the top row. */
        private const val REVEAL_MS = 240f
        private const val REVEAL_STAGGER_MS = 110f
        /** The new page's keys sliding in on letters <-> symbols. */
        private const val SWAP_MS = 200f
        private const val TRAIL_FADE_MS = 220L
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cancelAll()
    }
}
