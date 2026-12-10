package lk.sihela.keyboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import lk.sihela.keyboard.Prefs
import java.io.File
import java.io.InputStream

/**
 * How emoji look in the emoji panel. This only changes the keyboard's own drawing: the text
 * sent is the same Unicode, and the other person sees their own phone's emoji.
 *
 * Bundled sets are open-licensed (see assets/licenses). "Your font" is a file the user picks
 * on their phone; it is copied into private app storage and never leaves the phone.
 */
object EmojiStyle {
    const val SYSTEM = "system"
    const val TWEMOJI = "twemoji"
    const val NOTO = "noto"
    const val CUSTOM = "custom"

    private const val CUSTOM_FILE = "emoji_custom.ttf"

    class Option(val id: String, val name: String, val description: String)

    val OPTIONS = listOf(
        Option(SYSTEM, "Phone default", "Your phone's own emoji, like Samsung's on a Galaxy."),
        Option(TWEMOJI, "Twemoji", "Flat and rounded, the Twitter/X style."),
        Option(NOTO, "Noto", "Google's emoji, as on Pixel phones."),
        Option(CUSTOM, "Your font", "An emoji font file you choose from your phone."),
    )

    private val cache = HashMap<String, Typeface?>()
    private var customStamp = 0L
    private val colorCache = HashMap<String, Boolean>()

    /** The typeface for [id], or null for the phone's own emoji (or if it can't be loaded). */
    @Synchronized
    fun typeface(ctx: Context, id: String): Typeface? {
        if (id == SYSTEM) return null
        if (id == CUSTOM) {
            if (!hasCustom(ctx)) return null
            val f = customFile(ctx)
            if (f.lastModified() != customStamp) {
                cache.remove(CUSTOM); colorCache.remove(CUSTOM)
                customStamp = f.lastModified()
            }
        }
        return cache.getOrPut(id) {
            runCatching {
                when (id) {
                    TWEMOJI -> Typeface.createFromAsset(ctx.assets, "fonts/twemoji.ttf")
                    NOTO -> Typeface.createFromAsset(ctx.assets, "fonts/noto-emoji.ttf")
                    CUSTOM -> Typeface.createFromFile(customFile(ctx))
                    else -> null
                }
            }.getOrNull()
        }
    }

    /** The typeface for the user's chosen style, or null for the phone's own emoji. */
    fun current(ctx: Context, prefs: Prefs): Typeface? {
        val id = prefs.emojiStyle
        val tf = typeface(ctx, id) ?: return null
        return if (works(ctx, id)) tf else null
    }

    /** True when [id] draws colour emoji on this phone (some older Android versions can't draw every font format). */
    @Synchronized
    fun works(ctx: Context, id: String): Boolean {
        if (id == SYSTEM) return true
        colorCache[id]?.let { return it }
        val tf = typeface(ctx, id) ?: return false
        return rendersColor(tf, ownGlyphCheck = id == CUSTOM).also { colorCache[id] = it }
    }

    fun hasCustom(ctx: Context): Boolean = customFile(ctx).let { it.exists() && it.length() >= 1024 }

    fun removeCustom(ctx: Context) {
        synchronized(this) { cache.remove(CUSTOM); colorCache.remove(CUSTOM) }
        customFile(ctx).delete()
    }

    /**
     * Copies a font the user picked into private storage. Returns null on success, or a
     * message explaining why the font can't be used (it is then deleted again).
     */
    fun saveCustom(ctx: Context, input: InputStream): String? {
        val tmp = File(ctx.filesDir, "$CUSTOM_FILE.tmp")
        try {
            var tooBig = false
            input.use { src ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = src.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_FONT_BYTES) { tooBig = true; break }
                        out.write(buf, 0, n)
                    }
                }
            }
            if (tooBig) return "That file is too big for an emoji font (over 40 MB)."
            if (tmp.length() < 1024) return "That file is too small to be an emoji font."
            // Only hand real font files to the font loader, which runs in the keyboard.
            if (!looksLikeFont(tmp)) return "That file isn't a font. Choose a .ttf or .otf emoji font."
            val tf = runCatching { Typeface.createFromFile(tmp) }.getOrNull()
                ?: return "Android couldn't open that file as a font."
            if (!rendersColor(tf, ownGlyphCheck = true)) {
                return "That font has no colour emoji Android can draw. Choose a colour emoji font (.ttf)."
            }
            // Copy rather than rename: the checked file may still be held open by the font loader.
            runCatching { tmp.copyTo(customFile(ctx), overwrite = true) }.getOrElse { return "Couldn't save the font. Try again." }
            synchronized(this) { cache.remove(CUSTOM); colorCache.remove(CUSTOM) }
            return null
        } catch (e: Exception) {
            return "Couldn't read that file."
        } finally {
            tmp.delete()
        }
    }

    private fun customFile(ctx: Context) = File(ctx.filesDir, CUSTOM_FILE)

    private const val MAX_FONT_BYTES = 40L * 1024 * 1024

    /** TrueType, OpenType or a font collection, by the first four bytes. */
    private fun looksLikeFont(f: File): Boolean {
        val head = ByteArray(4)
        val n = f.inputStream().use { it.read(head) }
        if (n < 4) return false
        val tag = String(head, Charsets.ISO_8859_1)
        return tag == "OTTO" || tag == "true" || tag == "ttcf" ||
            (head[0] == 0.toByte() && head[1] == 1.toByte() && head[2] == 0.toByte() && head[3] == 0.toByte())
    }

    /**
     * Draws a smiley with [tf] and checks it is coloured. A font with only black outlines or
     * in a format this Android can't draw comes out grey. With [ownGlyphCheck] the drawing
     * must also differ from the phone's own emoji, which catches a picked font that has no
     * emoji at all (Android then falls back to the phone's emoji). Bundled fonts skip that
     * check, because Noto can be the phone's own emoji.
     */
    fun rendersColor(tf: Typeface, ownGlyphCheck: Boolean): Boolean {
        val mine = draw(tf)
        val phone = draw(null)
        var colored = 0
        var different = 0
        for (i in mine.indices) {
            val p = mine[i]
            if (p != phone[i]) different++
            if (Color.alpha(p) < 128) continue
            val r = Color.red(p); val g = Color.green(p); val b = Color.blue(p)
            if (maxOf(r, g, b) - minOf(r, g, b) > 60) colored++
        }
        return colored > 20 && (!ownGlyphCheck || different > 40)
    }

    private fun draw(tf: Typeface?): IntArray {
        val size = 48
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            if (tf != null) typeface = tf
            textSize = size * 0.8f
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
        }
        Canvas(bmp).drawText("\uD83D\uDE00", size / 2f, size * 0.8f, paint)
        val px = IntArray(size * size)
        bmp.getPixels(px, 0, size, 0, 0, size, size)
        bmp.recycle()
        return px
    }
}
