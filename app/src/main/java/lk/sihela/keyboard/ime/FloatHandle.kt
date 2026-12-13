package lk.sihela.keyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo

/**
 * The strip on top of the floating keyboard: drag the grip to move the keyboard, tap the
 * button at the right to dock it back at the bottom of the screen.
 */
@SuppressLint("ViewConstructor")
class FloatHandle(context: Context) : View(context) {
    /** The finger moved by (dx, dy) pixels since the last call. */
    var onDrag: ((Float, Float) -> Unit)? = null
    var onDragEnd: (() -> Unit)? = null
    var onDock: (() -> Unit)? = null

    var theme: KeyboardTheme = KeyboardTheme.FROST
        set(v) { field = v; invalidate() }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false
    private var onDockButton = false

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    init {
        contentDescription = "Floating keyboard: drag to move"
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    private fun dockRect(): RectF = RectF(width - dp(44f), 0f, width.toFloat(), height.toFloat())

    override fun onDraw(canvas: Canvas) {
        // The grip: a short rounded bar in the middle.
        paint.color = theme.labelHint
        val w = dp(36f)
        val h = dp(4f)
        box.set(width / 2f - w / 2, height / 2f - h / 2, width / 2f + w / 2, height / 2f + h / 2)
        canvas.drawRoundRect(box, h / 2, h / 2, paint)
        // Dock: back to a full keyboard at the bottom.
        val d = dockRect()
        val s = minOf(d.height(), dp(18f))
        box.set(d.centerX() - s / 2, d.centerY() - s / 2, d.centerX() + s / 2, d.centerY() + s / 2)
        Icons.draw(canvas, Icon.EXPAND, box, theme.labelHint, paint)
    }

    @SuppressLint("ClickableViewAccessibility") // docking is also offered as an accessibility action below
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = e.rawX; lastY = e.rawY
                onDockButton = dockRect().contains(e.x, e.y)
                dragging = !onDockButton
            }
            MotionEvent.ACTION_MOVE -> if (dragging) {
                onDrag?.invoke(e.rawX - lastX, e.rawY - lastY)
                lastX = e.rawX; lastY = e.rawY
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) onDragEnd?.invoke()
                else if (onDockButton && dockRect().contains(e.x, e.y)) onDock?.invoke()
                dragging = false
            }
            MotionEvent.ACTION_CANCEL -> {
                if (dragging) onDragEnd?.invoke()
                dragging = false
            }
        }
        return true
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.addAction(AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, "Dock the keyboard"))
    }

    override fun performAccessibilityAction(action: Int, arguments: android.os.Bundle?): Boolean {
        if (action == AccessibilityNodeInfo.ACTION_CLICK) { onDock?.invoke(); return true }
        return super.performAccessibilityAction(action, arguments)
    }
}
