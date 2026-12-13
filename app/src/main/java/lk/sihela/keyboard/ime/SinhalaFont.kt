package lk.sihela.keyboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import java.io.File
import java.io.InputStream

/**
 * The font for Sinhala letters on the keys, in key previews and popups, and in the suggestion
 * bar. Latin letters keep the phone's font. It only changes how the keyboard draws: the text
 * sent is the same Unicode.
 *
 * Noto Sans Sinhala and Abhaya Libre are bundled (SIL Open Font License, see assets/licenses).
 * Iskoola Pota is Microsoft's and can't be shipped in the app, so "Your font" lets the user pick
 * a font file they have (such as iskpota.ttf from a Windows PC); it is copied into private
 * app storage and never leaves the phone.
 */
object SinhalaFont {
    const val SYSTEM = "system"
    const val NOTO = "noto"
    const val ABHAYA = "abhaya"
    const val CUSTOM = "custom"

    private const val CUSTOM_FILE = "sinhala_custom.ttf"
    private const val MAX_FONT_BYTES = 20L * 1024 * 1024

    class Option(val id: String, val name: String, val description: String)

    val OPTIONS = listOf(
        Option(SYSTEM, "Phone default", "Your phone's own Sinhala font."),
        Option(NOTO, "Noto Sans Sinhala", "Clean and modern, Google's Sinhala font."),
        Option(ABHAYA, "Abhaya Libre", "Classic, book-style letters."),
        Option(CUSTOM, "Your font", "A Sinhala font file you have, such as Iskoola Pota."),
    )

    /** A regular and a bold face. */
    class Faces(val regular: Typeface, val bold: Typeface)

    private val cache = HashMap<String, Faces?>()
    private var customStamp = 0L

    /** The faces for [id], or null for the phone's own font (or if it can't be loaded). */
    @Synchronized
    fun faces(ctx: Context, id: String): Faces? {
        if (id == SYSTEM) return null
        if (id == CUSTOM) {
            val f = customFile(ctx)
            if (!f.exists()) return null
            if (f.lastModified() != customStamp) { cache.remove(CUSTOM); customStamp = f.lastModified() }
        }
        return cache.getOrPut(id) {
            runCatching {
                when (id) {
                    NOTO -> Faces(asset(ctx, "NotoSansSinhala-Regular.ttf"), asset(ctx, "NotoSansSinhala-Bold.ttf"))
                    ABHAYA -> Faces(asset(ctx, "AbhayaLibre-Regular.ttf"), asset(ctx, "AbhayaLibre-Bold.ttf"))
                    CUSTOM -> Typeface.createFromFile(customFile(ctx)).let { Faces(it, Typeface.create(it, Typeface.BOLD)) }
                    else -> null
                }
            }.getOrNull()
        }
    }

    private fun asset(ctx: Context, name: String) = Typeface.createFromAsset(ctx.assets, "fonts/$name")

    fun hasCustom(ctx: Context): Boolean = customFile(ctx).let { it.exists() && it.length() >= 1024 }

    fun removeCustom(ctx: Context) {
        synchronized(this) { cache.remove(CUSTOM) }
        customFile(ctx).delete()
    }

    /** True if [s] has a Sinhala letter, so it should be drawn in the chosen face. */
    fun isSinhala(s: CharSequence): Boolean = s.any { it in '඀'..'෿' }

    /**
     * Copies a font the user picked into private storage. Returns null on success, or a
     * message explaining why the font can't be used.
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
            if (tooBig) return "That file is too big for a font (over 20 MB)."
            if (tmp.length() < 1024 || !looksLikeFont(tmp)) return "That file isn't a font. Choose a .ttf or .otf file."
            val tf = runCatching { Typeface.createFromFile(tmp) }.getOrNull()
                ?: return "Android couldn't open that file as a font."
            if (!hasOwnSinhala(tf)) return "That font has no Sinhala letters. Choose a Sinhala font."
            runCatching { tmp.copyTo(customFile(ctx), overwrite = true) }.getOrElse { return "Couldn't save the font. Try again." }
            synchronized(this) { cache.remove(CUSTOM) }
            return null
        } catch (e: Exception) {
            return "Couldn't read that file."
        } finally {
            tmp.delete()
        }
    }

    private fun customFile(ctx: Context) = File(ctx.filesDir, CUSTOM_FILE)

    private fun looksLikeFont(f: File): Boolean {
        val head = ByteArray(4)
        val n = f.inputStream().use { it.read(head) }
        if (n < 4) return false
        val tag = String(head, Charsets.ISO_8859_1)
        return tag == "OTTO" || tag == "true" ||
            (head[0] == 0.toByte() && head[1] == 1.toByte() && head[2] == 0.toByte() && head[3] == 0.toByte())
    }

    /**
     * Android falls back to the phone's font for letters a font lacks, so "can it draw ක" is
     * always yes. Instead: does it draw Sinhala differently from the phone's own font?
     */
    private fun hasOwnSinhala(tf: Typeface): Boolean {
        fun draw(face: Typeface): IntArray {
            val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = 40f; color = android.graphics.Color.BLACK }
            Canvas(bmp).drawText("කෙශ්‍රී", 2f, 48f, p)
            return IntArray(64 * 64).also { bmp.getPixels(it, 0, 64, 0, 0, 64, 64); bmp.recycle() }
        }
        return !draw(tf).contentEquals(draw(Typeface.DEFAULT))
    }
}
