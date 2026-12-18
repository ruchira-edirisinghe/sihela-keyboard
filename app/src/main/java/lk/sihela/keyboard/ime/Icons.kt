package lk.sihela.keyboard.ime

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable

enum class Icon { SHIFT, SHIFT_ON, CAPS_LOCK, BACKSPACE, ENTER, EMOJI, CLIPBOARD, SETTINGS, HIDE, PIN, PIN_ON, TRASH, KEY, CLOSE, SEARCH, SEND, BACK, FORWARD, EXPAND, PALETTE, KEYBOARD, CHECK, BOOK, TEXT, GLOBE, SPARKLE, SUMMARY, MIC, SAVE, APPS, UP, EDIT, SHIELD,
    // Emoji category tabs, as line art.
    RECENT, ANIMALS, FOOD, ACTIVITY, TRAVEL, OBJECTS, SYMBOLS, FLAGS }

/** Draws simple line icons on a 24×24 grid, scaled into any rect. No image assets needed. */
object Icons {
    private val path = Path()
    private val rect = RectF()

    fun draw(canvas: Canvas, icon: Icon, bounds: RectF, color: Int, paint: Paint) {
        val size = minOf(bounds.width(), bounds.height())
        val s = size / 24f
        canvas.save()
        canvas.translate(bounds.centerX() - 12 * s, bounds.centerY() - 12 * s)
        canvas.scale(s, s)
        paint.reset()
        paint.isAntiAlias = true
        paint.color = color
        paint.strokeWidth = 1.8f
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.style = Paint.Style.STROKE
        when (icon) {
            Icon.SHIFT, Icon.SHIFT_ON, Icon.CAPS_LOCK -> {
                path.reset()
                path.moveTo(12f, 4f); path.lineTo(20f, 12.5f); path.lineTo(15.5f, 12.5f); path.lineTo(15.5f, 18.5f)
                path.lineTo(8.5f, 18.5f); path.lineTo(8.5f, 12.5f); path.lineTo(4f, 12.5f); path.close()
                if (icon != Icon.SHIFT) paint.style = Paint.Style.FILL_AND_STROKE
                canvas.drawPath(path, paint)
                if (icon == Icon.CAPS_LOCK) {
                    paint.style = Paint.Style.STROKE
                    canvas.drawLine(8.5f, 21.5f, 15.5f, 21.5f, paint)
                }
            }
            Icon.BACKSPACE -> {
                path.reset()
                path.moveTo(9f, 5.5f); path.lineTo(20.5f, 5.5f); path.lineTo(20.5f, 18.5f); path.lineTo(9f, 18.5f)
                path.lineTo(3f, 12f); path.close()
                canvas.drawPath(path, paint)
                canvas.drawLine(11.5f, 9f, 17f, 15f, paint)
                canvas.drawLine(17f, 9f, 11.5f, 15f, paint)
            }
            Icon.ENTER -> {
                path.reset()
                path.moveTo(19f, 5.5f); path.lineTo(19f, 13f); path.lineTo(5.5f, 13f)
                canvas.drawPath(path, paint)
                path.reset()
                path.moveTo(9.5f, 9f); path.lineTo(5.5f, 13f); path.lineTo(9.5f, 17f)
                canvas.drawPath(path, paint)
            }
            Icon.EMOJI -> {
                canvas.drawCircle(12f, 12f, 8.5f, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(9f, 10f, 1.2f, paint)
                canvas.drawCircle(15f, 10f, 1.2f, paint)
                paint.style = Paint.Style.STROKE
                rect.set(8f, 9.5f, 16f, 16.5f)
                canvas.drawArc(rect, 25f, 130f, false, paint)
            }
            Icon.CLIPBOARD -> {
                rect.set(5.5f, 4.5f, 18.5f, 21f)
                canvas.drawRoundRect(rect, 2f, 2f, paint)
                rect.set(9f, 3f, 15f, 6.5f)
                paint.style = Paint.Style.FILL_AND_STROKE
                canvas.drawRoundRect(rect, 1f, 1f, paint)
                paint.style = Paint.Style.STROKE
                canvas.drawLine(9f, 11f, 15f, 11f, paint)
                canvas.drawLine(9f, 15f, 13.5f, 15f, paint)
            }
            Icon.SETTINGS -> {
                canvas.drawCircle(12f, 12f, 3f, paint)
                canvas.drawCircle(12f, 12f, 7f, paint)
                paint.style = Paint.Style.FILL
                for (k in 0 until 8) {
                    canvas.save()
                    canvas.rotate(k * 45f, 12f, 12f)
                    rect.set(10.6f, 2.2f, 13.4f, 5.6f)
                    canvas.drawRoundRect(rect, 0.6f, 0.6f, paint)
                    canvas.restore()
                }
            }
            Icon.HIDE -> {
                path.reset()
                path.moveTo(6f, 9.5f); path.lineTo(12f, 15.5f); path.lineTo(18f, 9.5f)
                canvas.drawPath(path, paint)
            }
            Icon.UP -> {
                path.reset()
                path.moveTo(6f, 14.5f); path.lineTo(12f, 8.5f); path.lineTo(18f, 14.5f)
                canvas.drawPath(path, paint)
            }
            Icon.EDIT -> {
                // A text cursor (I-beam) between two small arrows: moving and selecting text.
                path.reset()
                path.moveTo(12f, 5f); path.lineTo(12f, 19f)
                path.moveTo(9.5f, 5f); path.lineTo(14.5f, 5f)
                path.moveTo(9.5f, 19f); path.lineTo(14.5f, 19f)
                path.moveTo(6f, 9.5f); path.lineTo(3.5f, 12f); path.lineTo(6f, 14.5f)
                path.moveTo(18f, 9.5f); path.lineTo(20.5f, 12f); path.lineTo(18f, 14.5f)
                canvas.drawPath(path, paint)
            }
            Icon.SHIELD -> {
                // A shield with a tick: privacy.
                path.reset()
                path.moveTo(12f, 3.5f); path.lineTo(19f, 6.2f); path.lineTo(19f, 11.5f)
                path.cubicTo(19f, 15.8f, 16f, 19f, 12f, 20.5f)
                path.cubicTo(8f, 19f, 5f, 15.8f, 5f, 11.5f)
                path.lineTo(5f, 6.2f); path.close()
                path.moveTo(9f, 12f); path.lineTo(11.2f, 14.2f); path.lineTo(15.2f, 10f)
                canvas.drawPath(path, paint)
            }
            Icon.BACK -> {
                path.reset()
                path.moveTo(14.5f, 6f); path.lineTo(8.5f, 12f); path.lineTo(14.5f, 18f)
                canvas.drawPath(path, paint)
            }
            Icon.FORWARD -> {
                path.reset()
                path.moveTo(9.5f, 6f); path.lineTo(15.5f, 12f); path.lineTo(9.5f, 18f)
                canvas.drawPath(path, paint)
            }
            Icon.EXPAND -> {
                path.reset()
                path.moveTo(4f, 9f); path.lineTo(4f, 4f); path.lineTo(9f, 4f)
                path.moveTo(15f, 4f); path.lineTo(20f, 4f); path.lineTo(20f, 9f)
                path.moveTo(20f, 15f); path.lineTo(20f, 20f); path.lineTo(15f, 20f)
                path.moveTo(9f, 20f); path.lineTo(4f, 20f); path.lineTo(4f, 15f)
                canvas.drawPath(path, paint)
            }
            Icon.PALETTE -> {
                path.reset()
                path.moveTo(12f, 3.5f)
                path.cubicTo(6.5f, 3.5f, 3.5f, 7.5f, 3.5f, 12f)
                path.cubicTo(3.5f, 16.8f, 7.2f, 20.5f, 11.5f, 20.5f)
                path.cubicTo(13f, 20.5f, 13.2f, 19f, 12.4f, 18f)
                path.cubicTo(11.5f, 16.8f, 12.3f, 15.5f, 13.8f, 15.5f)
                path.lineTo(16f, 15.5f)
                path.cubicTo(18.8f, 15.5f, 20.5f, 13.6f, 20.5f, 11f)
                path.cubicTo(20.5f, 6.8f, 16.8f, 3.5f, 12f, 3.5f)
                path.close()
                canvas.drawPath(path, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(8f, 11.5f, 1.3f, paint)
                canvas.drawCircle(10.5f, 7.8f, 1.3f, paint)
                canvas.drawCircle(15f, 8.3f, 1.3f, paint)
            }
            Icon.PIN, Icon.PIN_ON -> {
                if (icon == Icon.PIN_ON) paint.style = Paint.Style.FILL_AND_STROKE
                path.reset()
                path.moveTo(9f, 3.5f); path.lineTo(15f, 3.5f); path.lineTo(14f, 9f); path.lineTo(17.5f, 13f)
                path.lineTo(6.5f, 13f); path.lineTo(10f, 9f); path.close()
                canvas.drawPath(path, paint)
                paint.style = Paint.Style.STROKE
                canvas.drawLine(12f, 13f, 12f, 20.5f, paint)
            }
            Icon.TRASH -> {
                canvas.drawLine(4.5f, 6.5f, 19.5f, 6.5f, paint)
                path.reset()
                path.moveTo(9.5f, 6.5f); path.lineTo(9.5f, 4f); path.lineTo(14.5f, 4f); path.lineTo(14.5f, 6.5f)
                canvas.drawPath(path, paint)
                path.reset()
                path.moveTo(6.5f, 6.5f); path.lineTo(7.5f, 20f); path.lineTo(16.5f, 20f); path.lineTo(17.5f, 6.5f)
                canvas.drawPath(path, paint)
            }
            Icon.KEY -> {
                canvas.drawCircle(7.5f, 12f, 4f, paint)
                canvas.drawLine(11.5f, 12f, 21f, 12f, paint)
                canvas.drawLine(17.5f, 12f, 17.5f, 15.5f, paint)
                canvas.drawLine(21f, 12f, 21f, 15f, paint)
            }
            Icon.CLOSE -> {
                canvas.drawLine(7f, 7f, 17f, 17f, paint)
                canvas.drawLine(17f, 7f, 7f, 17f, paint)
            }
            Icon.GLOBE -> {
                canvas.drawCircle(12f, 12f, 8.5f, paint)
                rect.set(8f, 3.5f, 16f, 20.5f)
                canvas.drawOval(rect, paint)
                canvas.drawLine(3.5f, 12f, 20.5f, 12f, paint)
            }
            Icon.SEARCH -> {
                canvas.drawCircle(10.5f, 10.5f, 6f, paint)
                canvas.drawLine(15f, 15f, 20f, 20f, paint)
            }
            Icon.KEYBOARD -> {
                rect.set(2.5f, 6f, 21.5f, 18f)
                canvas.drawRoundRect(rect, 2.5f, 2.5f, paint)
                paint.style = Paint.Style.FILL
                for (x in listOf(6f, 9.3f, 12.6f, 15.9f)) canvas.drawCircle(x + 0.8f, 9.6f, 0.95f, paint)
                for (x in listOf(7.6f, 10.9f, 14.2f)) canvas.drawCircle(x + 0.8f, 12.4f, 0.95f, paint)
                paint.style = Paint.Style.STROKE
                canvas.drawLine(8.5f, 15.2f, 15.5f, 15.2f, paint)
            }
            Icon.SPARKLE -> {
                // A four-pointed star with curved sides, and a small one beside it.
                fun star(cx: Float, cy: Float, r: Float) {
                    val k = r * 0.16f
                    path.reset()
                    path.moveTo(cx, cy - r)
                    path.quadTo(cx + k, cy - k, cx + r, cy)
                    path.quadTo(cx + k, cy + k, cx, cy + r)
                    path.quadTo(cx - k, cy + k, cx - r, cy)
                    path.quadTo(cx - k, cy - k, cx, cy - r)
                    path.close()
                    canvas.drawPath(path, paint)
                }
                star(10f, 13.5f, 7.5f)
                paint.style = Paint.Style.FILL_AND_STROKE
                star(18.5f, 5.5f, 3f)
            }
            Icon.APPS -> {
                // Four rounded squares: "the tools".
                for ((x, y) in listOf(4f to 4f, 13.5f to 4f, 4f to 13.5f, 13.5f to 13.5f)) {
                    rect.set(x, y, x + 6.5f, y + 6.5f)
                    canvas.drawRoundRect(rect, 1.8f, 1.8f, paint)
                }
            }
            Icon.SAVE -> {
                canvas.drawLine(12f, 3.5f, 12f, 14.5f, paint)
                path.reset()
                path.moveTo(7.5f, 10.5f); path.lineTo(12f, 15f); path.lineTo(16.5f, 10.5f)
                canvas.drawPath(path, paint)
                path.reset()
                path.moveTo(4f, 14.5f); path.lineTo(4f, 20f); path.lineTo(20f, 20f); path.lineTo(20f, 14.5f)
                canvas.drawPath(path, paint)
            }
            Icon.MIC -> {
                rect.set(9f, 3f, 15f, 14.5f)
                canvas.drawRoundRect(rect, 3f, 3f, paint)
                rect.set(5.5f, 5.5f, 18.5f, 17.5f)
                canvas.drawArc(rect, 0f, 180f, false, paint)
                canvas.drawLine(12f, 17.5f, 12f, 21f, paint)
                canvas.drawLine(8.5f, 21f, 15.5f, 21f, paint)
            }
            Icon.SUMMARY -> {
                canvas.drawLine(4.5f, 6.5f, 19.5f, 6.5f, paint)
                canvas.drawLine(4.5f, 11f, 19.5f, 11f, paint)
                canvas.drawLine(4.5f, 15.5f, 14f, 15.5f, paint)
                canvas.drawLine(4.5f, 20f, 10f, 20f, paint)
            }
            Icon.CHECK -> {
                path.reset()
                path.moveTo(5f, 12.5f); path.lineTo(10f, 17.5f); path.lineTo(19.5f, 7f)
                canvas.drawPath(path, paint)
            }
            Icon.BOOK -> {
                path.reset()
                path.moveTo(12f, 6.5f)
                path.cubicTo(10f, 5f, 6.5f, 4.5f, 3.5f, 5f); path.lineTo(3.5f, 18.5f)
                path.cubicTo(6.5f, 18f, 10f, 18.5f, 12f, 20f)
                path.cubicTo(14f, 18.5f, 17.5f, 18f, 20.5f, 18.5f); path.lineTo(20.5f, 5f)
                path.cubicTo(17.5f, 4.5f, 14f, 5f, 12f, 6.5f)
                path.close()
                canvas.drawPath(path, paint)
                canvas.drawLine(12f, 6.5f, 12f, 20f, paint)
            }
            Icon.TEXT -> {
                canvas.drawLine(5f, 6f, 15f, 6f, paint)
                canvas.drawLine(10f, 6f, 10f, 18f, paint)
                canvas.drawLine(14f, 12f, 20f, 12f, paint)
                canvas.drawLine(17f, 12f, 17f, 18f, paint)
            }
            Icon.RECENT -> {
                canvas.drawCircle(12f, 12f, 8.5f, paint)
                path.reset()
                path.moveTo(12f, 7f); path.lineTo(12f, 12f); path.lineTo(15.5f, 14f)
                canvas.drawPath(path, paint)
            }
            Icon.ANIMALS -> {
                // A bear's face: round ears, the head, eyes and a snout.
                canvas.drawCircle(6.3f, 6.8f, 2.6f, paint)
                canvas.drawCircle(17.7f, 6.8f, 2.6f, paint)
                canvas.drawCircle(12f, 13f, 7.8f, paint)
                rect.set(8.8f, 13.2f, 15.2f, 18.6f)
                canvas.drawOval(rect, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(9f, 10.8f, 1.1f, paint)
                canvas.drawCircle(15f, 10.8f, 1.1f, paint)
                canvas.drawCircle(12f, 14.9f, 1.1f, paint)
            }
            Icon.FOOD -> {
                // A cup of tea on a saucer, with steam.
                path.reset()
                path.moveTo(5f, 10f); path.lineTo(16f, 10f); path.lineTo(16f, 14f)
                path.cubicTo(16f, 17f, 14f, 19f, 10.5f, 19f)
                path.cubicTo(7f, 19f, 5f, 17f, 5f, 14f); path.close()
                canvas.drawPath(path, paint)
                rect.set(14.5f, 11f, 20f, 15.5f)
                canvas.drawArc(rect, -80f, 160f, false, paint)
                canvas.drawLine(3.5f, 21f, 17.5f, 21f, paint)
                path.reset()
                path.moveTo(8.5f, 7.5f); path.cubicTo(7.5f, 6.3f, 9.5f, 5f, 8.5f, 3.5f)
                path.moveTo(12.5f, 7.5f); path.cubicTo(11.5f, 6.3f, 13.5f, 5f, 12.5f, 3.5f)
                canvas.drawPath(path, paint)
            }
            Icon.ACTIVITY -> {
                // A football: a pentagon in the middle, seams out to the edge.
                canvas.drawCircle(12f, 12f, 8.5f, paint)
                path.reset()
                val px = FloatArray(5); val py = FloatArray(5)
                for (k in 0 until 5) {
                    val a = Math.toRadians(-90.0 + 72.0 * k)
                    px[k] = 12f + 3.4f * Math.cos(a).toFloat(); py[k] = 12f + 3.4f * Math.sin(a).toFloat()
                    if (k == 0) path.moveTo(px[k], py[k]) else path.lineTo(px[k], py[k])
                }
                path.close()
                paint.style = Paint.Style.FILL_AND_STROKE
                canvas.drawPath(path, paint)
                paint.style = Paint.Style.STROKE
                for (k in 0 until 5) {
                    val a = Math.toRadians(-90.0 + 72.0 * k)
                    canvas.drawLine(px[k], py[k], 12f + 8.5f * Math.cos(a).toFloat(), 12f + 8.5f * Math.sin(a).toFloat(), paint)
                }
            }
            Icon.TRAVEL -> {
                // A car from the side.
                path.reset()
                path.moveTo(4.2f, 17.5f); path.lineTo(2.5f, 17.5f); path.lineTo(2.5f, 12.5f); path.lineTo(6f, 11f)
                path.lineTo(8.2f, 5.5f); path.lineTo(15.8f, 5.5f); path.lineTo(18.3f, 11f); path.lineTo(21.5f, 12.5f)
                path.lineTo(21.5f, 17.5f); path.lineTo(19.8f, 17.5f)
                path.moveTo(9.8f, 17.5f); path.lineTo(14.2f, 17.5f)
                path.moveTo(6f, 11f); path.lineTo(18.3f, 11f)
                path.moveTo(12f, 5.5f); path.lineTo(12f, 11f)
                canvas.drawPath(path, paint)
                canvas.drawCircle(7f, 17.5f, 2.6f, paint)
                canvas.drawCircle(17f, 17.5f, 2.6f, paint)
            }
            Icon.OBJECTS -> {
                // A light bulb.
                path.reset()
                path.moveTo(9.5f, 17f); path.lineTo(9.5f, 15f)
                path.cubicTo(7.3f, 13.8f, 6f, 11.8f, 6f, 9.5f)
                path.cubicTo(6f, 6f, 8.7f, 3.5f, 12f, 3.5f)
                path.cubicTo(15.3f, 3.5f, 18f, 6f, 18f, 9.5f)
                path.cubicTo(18f, 11.8f, 16.7f, 13.8f, 14.5f, 15f)
                path.lineTo(14.5f, 17f); path.close()
                canvas.drawPath(path, paint)
                canvas.drawLine(10f, 20.5f, 14f, 20.5f, paint)
                canvas.drawLine(12f, 15f, 12f, 11f, paint)
            }
            Icon.SYMBOLS -> {
                // A heart, and a hash below it: hearts, signs and marks.
                path.reset()
                path.moveTo(9f, 11f)
                path.cubicTo(3.5f, 7.5f, 3.5f, 2.5f, 6.5f, 2.8f)
                path.cubicTo(7.8f, 2.9f, 8.6f, 3.8f, 9f, 4.8f)
                path.cubicTo(9.4f, 3.8f, 10.2f, 2.9f, 11.5f, 2.8f)
                path.cubicTo(14.5f, 2.5f, 14.5f, 7.5f, 9f, 11f)
                path.close()
                canvas.drawPath(path, paint)
                path.reset()
                path.moveTo(15f, 11.5f); path.lineTo(14f, 21f)
                path.moveTo(19f, 11.5f); path.lineTo(18f, 21f)
                path.moveTo(12f, 14.5f); path.lineTo(21f, 14.5f)
                path.moveTo(11.5f, 18f); path.lineTo(20.5f, 18f)
                canvas.drawPath(path, paint)
            }
            Icon.FLAGS -> {
                canvas.drawLine(5.5f, 3.5f, 5.5f, 21f, paint)
                path.reset()
                path.moveTo(5.5f, 4.5f)
                path.cubicTo(9f, 2.8f, 11f, 6.5f, 14.5f, 5f)
                path.cubicTo(16.5f, 4.2f, 17.5f, 4.2f, 19f, 4.5f)
                path.lineTo(19f, 13f)
                path.cubicTo(17.5f, 12.7f, 16.5f, 12.7f, 14.5f, 13.5f)
                path.cubicTo(11f, 15f, 9f, 11.3f, 5.5f, 13f)
                canvas.drawPath(path, paint)
            }
            Icon.SEND -> {
                path.reset()
                path.moveTo(4f, 5f); path.lineTo(20.5f, 12f); path.lineTo(4f, 19f); path.lineTo(6.5f, 12f); path.close()
                canvas.drawPath(path, paint)
                canvas.drawLine(6.5f, 12f, 12f, 12f, paint)
            }
        }
        canvas.restore()
    }
}

/** A Drawable wrapper so icons can be used in ImageViews. */
class IconDrawable(private val icon: Icon, private var color: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()

    fun setColor(c: Int) { color = c; invalidateSelf() }

    override fun draw(canvas: Canvas) {
        box.set(bounds)
        Icons.draw(canvas, icon, box, color, paint)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
