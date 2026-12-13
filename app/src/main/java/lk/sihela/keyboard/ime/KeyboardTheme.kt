package lk.sihela.keyboard.ime

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import lk.sihela.keyboard.Prefs
import java.io.File

/** A soft coloured light behind the keys: centre as a fraction of the keyboard size. */
class Glow(val x: Float, val y: Float, val radius: Float, val color: Int)

/**
 * Colours for one keyboard theme. Keys are solid colour-filled shapes with no outline; the
 * background (gradient and glows) shows in the gaps between them. [popup] is for previews.
 */
data class KeyboardTheme(
    val id: String,
    val name: String,
    val dark: Boolean,
    val bgTop: Int,
    val bgBottom: Int,
    val glows: List<Glow>,
    val key: Int,
    val keyFunction: Int,
    val keyPressed: Int,
    val label: Int,
    val labelHint: Int,
    val accent: Int,
    val accentEnd: Int,
    val onAccent: Int,
    val chip: Int,
    val popup: Int,
    val divider: Int,
    val shadow: Int,
) {
    /** Solid colour close to the background, for places that need one. */
    val background: Int get() = bgTop

    fun withAccent(color: Int): KeyboardTheme {
        val lum = (0.299 * ((color shr 16) and 0xFF) + 0.587 * ((color shr 8) and 0xFF) + 0.114 * (color and 0xFF)) / 255
        return copy(accent = color, accentEnd = color, onAccent = if (lum > 0.62) 0xFF15151A.toInt() else 0xFFFFFFFF.toInt())
    }

    /**
     * The keys in the user's own colour (0 = the theme's). Special keys are a shade darker,
     * and labels switch between dark and light so they stay readable on any colour.
     */
    fun withKeyColor(color: Int): KeyboardTheme {
        if (color == 0) return this
        val k = color or 0xFF000000.toInt()
        val light = lum(k) > 0.55
        val text = if (light) c(0xFF17171C) else c(0xFFF5F5F8)
        return copy(
            key = k,
            keyFunction = mix(k, c(0xFF000000), if (light) 0.13f else 0.28f),
            keyPressed = mix(k, text, 0.22f),
            label = text,
            labelHint = mix(text, k, 0.42f),
            popup = k,
        )
    }

    companion object {
        private fun c(hex: Long) = hex.toInt()

        private fun lum(color: Int): Double =
            (0.299 * ((color shr 16) and 0xFF) + 0.587 * ((color shr 8) and 0xFF) + 0.114 * (color and 0xFF)) / 255

        /** [a] moved [t] of the way toward [b], fully opaque. */
        fun mix(a: Int, b: Int, t: Float): Int {
            fun ch(shift: Int) = ((((a shr shift) and 0xFF) * (1 - t)) + (((b shr shift) and 0xFF) * t)).toInt().coerceIn(0, 255)
            return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }

        /** The Dribbble-style light look: pale lavender glass with pastel glows and a black action key. */
        val FROST = KeyboardTheme(
            id = "frost", name = "Frost", dark = false,
            bgTop = c(0xFFEEEBF7), bgBottom = c(0xFFEAEEF7),
            glows = listOf(
                Glow(0.08f, 0.0f, 0.75f, c(0xB0C7B3F2)),
                Glow(0.95f, 0.15f, 0.7f, c(0xA0B7CDF6)),
                Glow(0.55f, 1.15f, 0.8f, c(0x90F2C2DE)),
            ),
            key = c(0xFFFFFFFF), keyFunction = c(0xFFDDD8EE), keyPressed = c(0xFFCFC8E8),
            label = c(0xFF1A1A22), labelHint = c(0xFF6E6A80),
            accent = c(0xFF141418), accentEnd = c(0xFF2A2A33), onAccent = c(0xFFFFFFFF),
            chip = c(0xC8FFFFFF), popup = c(0xFFFFFFFF), divider = c(0x1F000000), shadow = c(0x14301A60),
        )

        /** The same glass look at night: near-black with dimmed violet, blue and pink light. */
        val MIDNIGHT = KeyboardTheme(
            id = "midnight", name = "Midnight", dark = true,
            bgTop = c(0xFF13121B), bgBottom = c(0xFF0B0B10),
            glows = listOf(
                Glow(0.08f, 0.0f, 0.75f, c(0x735B3FD0)),
                Glow(0.95f, 0.15f, 0.7f, c(0x592D5BD6)),
                Glow(0.55f, 1.15f, 0.8f, c(0x4DB0408A)),
            ),
            key = c(0xFF2C2A38), keyFunction = c(0xFF1F1E29), keyPressed = c(0xFF45434F),
            label = c(0xFFF4F3FA), labelHint = c(0xFF9D99B2),
            accent = c(0xFFFFFFFF), accentEnd = c(0xFFE6E3F5), onAccent = c(0xFF121216),
            chip = c(0x24FFFFFF), popup = c(0xFF2A2833), divider = c(0x26FFFFFF), shadow = c(0x40000000),
        )

        /** Flat slate keys on near-black, like the phone's own dark keyboard: calm and clean. */
        val SLATE = KeyboardTheme(
            id = "slate", name = "Slate", dark = true,
            bgTop = c(0xFF0F1418), bgBottom = c(0xFF0F1418), glows = emptyList(),
            key = c(0xFF2A3640), keyFunction = c(0xFF1D262E), keyPressed = c(0xFF3D4C58),
            label = c(0xFFF1F4F7), labelHint = c(0xFF8E9CA8),
            accent = c(0xFF4D8FD6), accentEnd = c(0xFF4D8FD6), onAccent = c(0xFFFFFFFF),
            chip = c(0xFF222C35), popup = c(0xFF34424E), divider = c(0x26FFFFFF), shadow = 0,
        )

        /** The logo's colours: navy glass, blue and violet glow, yellow action key. */
        val NEON = KeyboardTheme(
            id = "neon", name = "සිhela Neon", dark = true,
            bgTop = c(0xFF0E1342), bgBottom = c(0xFF070A24),
            glows = listOf(
                Glow(0.05f, 0.0f, 0.8f, c(0x732E6BFF)),
                Glow(0.98f, 0.25f, 0.75f, c(0x669B3DFF)),
                Glow(0.5f, 1.2f, 0.7f, c(0x403A2AA8)),
            ),
            key = c(0xFF1E2468), keyFunction = c(0xFF141A4F), keyPressed = c(0xFF34408F),
            label = c(0xFFFFFFFF), labelHint = c(0xFFA9B6FF),
            accent = c(0xFFFFC531), accentEnd = c(0xFFFF9F1C), onAccent = c(0xFF1C1300),
            chip = c(0xCC1E2468), popup = c(0xFF232B78), divider = c(0x33FFFFFF), shadow = c(0x66000000),
        )

        val OCEAN = KeyboardTheme(
            id = "ocean", name = "Ocean", dark = false,
            bgTop = c(0xFFE8F4F6), bgBottom = c(0xFFE6EEF8),
            glows = listOf(
                Glow(0.1f, 0.0f, 0.75f, c(0xA08FE3E0)),
                Glow(0.95f, 0.2f, 0.7f, c(0x909CC8FA)),
                Glow(0.5f, 1.15f, 0.8f, c(0x80B6F0D2)),
            ),
            key = c(0xFFFFFFFF), keyFunction = c(0xFFD3E6EA), keyPressed = c(0xFFBFDDE3),
            label = c(0xFF10252B), labelHint = c(0xFF6E8A91),
            accent = c(0xFF0F8A8A), accentEnd = c(0xFF2F6BD8), onAccent = c(0xFFFFFFFF),
            chip = c(0xC8FFFFFF), popup = c(0xFFFFFFFF), divider = c(0x1F000000), shadow = c(0x140A3A40),
        )

        val ROSE = KeyboardTheme(
            id = "rose", name = "Rose", dark = false,
            bgTop = c(0xFFF8EDF1), bgBottom = c(0xFFF4ECF5),
            glows = listOf(
                Glow(0.1f, 0.0f, 0.75f, c(0xA0F5B5CB)),
                Glow(0.95f, 0.15f, 0.7f, c(0x90E2C0F5)),
                Glow(0.5f, 1.15f, 0.8f, c(0x80FFD6B8)),
            ),
            key = c(0xFFFFFFFF), keyFunction = c(0xFFEFD9E2), keyPressed = c(0xFFE6C6D3),
            label = c(0xFF2A1520), labelHint = c(0xFF9A7A88),
            accent = c(0xFFE0457B), accentEnd = c(0xFFB04FE0), onAccent = c(0xFFFFFFFF),
            chip = c(0xC8FFFFFF), popup = c(0xFFFFFFFF), divider = c(0x1F000000), shadow = c(0x14501030),
        )

        val SUNSET = KeyboardTheme(
            id = "sunset", name = "Sunset", dark = true,
            bgTop = c(0xFF1C1218), bgBottom = c(0xFF100B10),
            glows = listOf(
                Glow(0.05f, 0.0f, 0.8f, c(0x73FF6A3D)),
                Glow(0.98f, 0.2f, 0.75f, c(0x66E0457B)),
                Glow(0.5f, 1.2f, 0.7f, c(0x40FFB238)),
            ),
            key = c(0xFF3A2C33), keyFunction = c(0xFF2A1F25), keyPressed = c(0xFF4F3D46),
            label = c(0xFFFFF4EE), labelHint = c(0xFFC7A79A),
            accent = c(0xFFFF7A45), accentEnd = c(0xFFE0457B), onAccent = c(0xFFFFFFFF),
            chip = c(0x26FFFFFF), popup = c(0xFF3A2630), divider = c(0x26FFFFFF), shadow = c(0x40000000),
        )

        val AMOLED = KeyboardTheme(
            id = "amoled", name = "Pure black", dark = true,
            bgTop = c(0xFF000000), bgBottom = c(0xFF000000), glows = emptyList(),
            key = c(0xFF1C1C1F), keyFunction = c(0xFF131315), keyPressed = c(0xFF333338),
            label = c(0xFFF2F2F5), labelHint = c(0xFF8A8A92),
            accent = c(0xFF7C5CFF), accentEnd = c(0xFF3D6BFF), onAccent = c(0xFFFFFFFF),
            chip = c(0xFF161618), popup = c(0xFF242428), divider = c(0x26FFFFFF), shadow = 0,
        )

        val CLASSIC_LIGHT = KeyboardTheme(
            id = "classic_light", name = "Classic light", dark = false,
            bgTop = c(0xFFE9EBEF), bgBottom = c(0xFFE9EBEF), glows = emptyList(),
            key = c(0xFFFFFFFF), keyFunction = c(0xFFD5D8DE), keyPressed = c(0xFFBFC4CC),
            label = c(0xFF1B1C1F), labelHint = c(0xFF62666E),
            accent = c(0xFF2A6AF5), accentEnd = c(0xFF2A6AF5), onAccent = c(0xFFFFFFFF),
            chip = c(0xFFFFFFFF), popup = c(0xFFFFFFFF), divider = c(0x22000000), shadow = c(0x33000000),
        )

        val CLASSIC_DARK = KeyboardTheme(
            id = "classic_dark", name = "Classic dark", dark = true,
            bgTop = c(0xFF141416), bgBottom = c(0xFF141416), glows = emptyList(),
            key = c(0xFF3A3A3E), keyFunction = c(0xFF29292D), keyPressed = c(0xFF55555B),
            label = c(0xFFF2F2F5), labelHint = c(0xFF9A9AA2),
            accent = c(0xFF4C8DFF), accentEnd = c(0xFF4C8DFF), onAccent = c(0xFFFFFFFF),
            chip = c(0xFF2C2C30), popup = c(0xFF46464B), divider = c(0x33FFFFFF), shadow = c(0x66000000),
        )

        val ALL = listOf(FROST, MIDNIGHT, SLATE, NEON, OCEAN, ROSE, SUNSET, AMOLED, CLASSIC_LIGHT, CLASSIC_DARK)

        fun byId(id: String?, fallback: KeyboardTheme): KeyboardTheme = ALL.firstOrNull { it.id == id } ?: fallback

        /** Accent swatches offered in the customiser (0 = use the theme's own). */
        val ACCENTS = listOf(
            0, c(0xFF141418), c(0xFF7C5CFF), c(0xFF3D6BFF), c(0xFF0F8A8A), c(0xFF2E9E5B),
            c(0xFFFFC531), c(0xFFFF7A45), c(0xFFE0457B), c(0xFFFFFFFF),
        )

        /** Key colour swatches offered in the customiser (0 = use the theme's own). */
        val KEY_COLORS = listOf(
            0, c(0xFFFFFFFF), c(0xFFE4E6EB), c(0xFFCFC4F5), c(0xFFF7C6D9), c(0xFFFFD45C), c(0xFFFF8A50),
            c(0xFFD64545), c(0xFF2E9E5B), c(0xFF0F8A8A), c(0xFF3D6BFF), c(0xFF1F2A55), c(0xFF2B2D33), c(0xFF141416),
        )
    }
}

/** A theme plus the user's customisations: everything the keyboard needs to draw itself. */
class KeyboardStyle(
    val theme: KeyboardTheme,
    val gapScale: Float = 1f,
    val labelScale: Float = 1f,
    val shadows: Boolean = true,
    val boldLabels: Boolean = false,
    /** Multiplies key opacity; lower it to let a photo show through. */
    val keyOpacity: Float = 1f,
    val photo: Bitmap? = null,
    val photoDim: Float = 0.35f,
    /** 0 = off, 1 = keys on the left, 2 = keys on the right. */
    val oneHanded: Int = 0,
    /** Split the letter keys in two halves (only on screens at least 600dp wide on their short side). */
    val split: Boolean = false,
    val bottomPaddingDp: Float = 0f,
    /** The user's key colour, 0 = the theme's. */
    val keyColor: Int = 0,
    /** Key width inside its slot, 0.8 – 1.1 × the default (the slot itself is fixed by the screen). */
    val keyWidthScale: Float = 1f,
    /** Space between the top bar and the first row of keys, in dp. */
    val topGapDp: Float = KeyboardView.PAD_TOP_DP,
    /** Key corner radius in dp. */
    val keyRadiusDp: Float = KEY_RADIUS_DP,
    /** A thin edge around each key. */
    val keyOutline: Boolean = false,
    /**
     * Frosted glass keys, 0 (off) – 1: the keys let a blurred copy of the background through
     * and catch a soft light at the top.
     */
    val glass: Float = 0f,
    /** The EN | සිං switch at the right of the top bar instead of the left. */
    val switchOnRight: Boolean = false,
    /** The font for Sinhala labels, null for the phone's own. */
    val sinhalaFont: SinhalaFont.Faces? = null,
) {
    companion object {
        /**
         * Default key corner, rounded like the Samsung keyboard. It is a setting
         * ([KEY_RADIUS_MIN_DP] – [KEY_RADIUS_MAX_DP]); the hint letter in the top corner moves
         * in as the corner grows so the curve never cuts it.
         */
        const val KEY_RADIUS_DP = 7f
        const val KEY_RADIUS_MIN_DP = 2f
        const val KEY_RADIUS_MAX_DP = 14f
        const val PHOTO_FILE = "keyboard_photo.jpg"

        private var photoCache: Pair<Long, Bitmap>? = null

        fun isNight(context: Context): Boolean =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        /** The theme for the current light/dark state, from the user's choices. */
        fun themeFor(context: Context, prefs: Prefs): KeyboardTheme {
            val dark = when (prefs.theme) {
                "light" -> false
                "dark" -> true
                else -> isNight(context)
            }
            val base = if (dark) KeyboardTheme.byId(prefs.darkThemeId, KeyboardTheme.MIDNIGHT)
            else KeyboardTheme.byId(prefs.lightThemeId, KeyboardTheme.FROST)
            return if (prefs.accentColor != 0) base.withAccent(prefs.accentColor) else base
        }

        fun load(context: Context, prefs: Prefs, themeOverride: KeyboardTheme? = null): KeyboardStyle {
            val photo = if (prefs.photoBackground) loadPhoto(context) else null
            return KeyboardStyle(
                theme = themeOverride ?: themeFor(context, prefs),
                gapScale = prefs.keyGap,
                labelScale = prefs.labelScale,
                shadows = prefs.keyShadows,
                boldLabels = prefs.boldLabels,
                keyOpacity = prefs.keyOpacity,
                photo = photo,
                photoDim = prefs.photoDim,
                oneHanded = prefs.oneHanded,
                split = prefs.splitLayout && context.resources.configuration.smallestScreenWidthDp >= 600,
                bottomPaddingDp = prefs.bottomPadding,
                keyColor = prefs.keyColor,
                keyWidthScale = prefs.keyWidth,
                topGapDp = prefs.topGap,
                keyRadiusDp = prefs.keyRadius,
                keyOutline = prefs.keyOutline,
                glass = prefs.keyGlass,
                switchOnRight = prefs.switchRight,
                sinhalaFont = SinhalaFont.faces(context, prefs.sinhalaFont),
            )
        }

        @Synchronized
        fun loadPhoto(context: Context): Bitmap? {
            val f = File(context.filesDir, PHOTO_FILE)
            if (!f.exists()) return null
            photoCache?.let { (stamp, bmp) -> if (stamp == f.lastModified()) return bmp }
            val bmp = runCatching { BitmapFactory.decodeFile(f.path) }.getOrNull() ?: return null
            photoCache = f.lastModified() to bmp
            return bmp
        }

        /** Copies a picked image, scaled down to at most [maxSide] px, into app storage. */
        fun savePhoto(context: Context, source: java.io.InputStream, maxSide: Int = 1440): Boolean {
            // Read at most 30 MB: a photo bigger than that isn't worth holding in memory.
            val bytes = source.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > 30 * 1024 * 1024) return false
                }
                out.toByteArray()
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return false
            // Camera photos keep their rotation in EXIF, which decoding ignores: turn them upright.
            val bmp = upright(decoded, bytes)
            // Written next to the photo first, so a failed save never leaves half a picture.
            val target = File(context.filesDir, PHOTO_FILE)
            val tmp = File(context.filesDir, "$PHOTO_FILE.tmp")
            tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            if (!tmp.renameTo(target)) { target.delete(); if (!tmp.renameTo(target)) return false }
            return true
        }

        /** [bmp] turned and mirrored as the EXIF orientation in [bytes] says. */
        internal fun upright(bmp: Bitmap, bytes: ByteArray): Bitmap {
            val orientation = runCatching {
                android.media.ExifInterface(java.io.ByteArrayInputStream(bytes))
                    .getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)
            }.getOrDefault(android.media.ExifInterface.ORIENTATION_NORMAL)
            val m = android.graphics.Matrix()
            when (orientation) {
                android.media.ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                android.media.ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                android.media.ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
                android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
                android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
                android.media.ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
                android.media.ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
                else -> return bmp
            }
            return runCatching { Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true) }.getOrDefault(bmp)
        }
    }
}

/**
 * The blurred background that glass keys show through. It is made once (when the keyboard
 * opens with a new look or size), small and then stretched, so typing costs nothing extra.
 */
object GlassBackdrop {
    /** The backdrop is drawn at 1/[SCALE] of the keyboard size: blurring it is then cheap. */
    const val SCALE = 8

    /** [style]'s background for a [width] × [height] keyboard, blurred by [glass] (0 – 1). */
    fun make(style: KeyboardStyle, width: Int, height: Int, glass: Float): Bitmap? {
        if (width <= 0 || height <= 0) return null
        val w = maxOf(1, (width + SCALE - 1) / SCALE)
        val h = maxOf(1, (height + SCALE - 1) / SCALE)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(w.toFloat() / width, h.toFloat() / height)
        KeyboardBackground(style).apply { setBounds(0, 0, width, height) }.draw(canvas)
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        // Three box blurs look like a gaussian one. 1 – 4 small pixels = 8 – 32 real ones.
        val r = (1 + glass.coerceIn(0f, 1f) * 3).toInt()
        repeat(3) { blur(px, w, h, r) }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
        return bmp
    }

    /** One horizontal and one vertical box-blur pass of radius [r], edges clamped. */
    internal fun blur(px: IntArray, w: Int, h: Int, r: Int) {
        val tmp = IntArray(px.size)
        pass(px, tmp, w, h, r, 1, w)
        pass(tmp, px, h, w, r, w, 1)
    }

    /** Blurs [lines] lines of [len] pixels: [step] apart along a line, [lineStep] between lines. */
    private fun pass(src: IntArray, dst: IntArray, len: Int, lines: Int, r: Int, step: Int, lineStep: Int) {
        val n = 2 * r + 1
        for (line in 0 until lines) {
            val base = line * lineStep
            var a = 0; var red = 0; var g = 0; var b = 0
            for (i in -r..r) {
                val c = src[base + i.coerceIn(0, len - 1) * step]
                a += c ushr 24; red += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; b += c and 0xFF
            }
            for (i in 0 until len) {
                dst[base + i * step] = ((a / n) shl 24) or ((red / n) shl 16) or ((g / n) shl 8) or (b / n)
                val out = src[base + (i - r).coerceIn(0, len - 1) * step]
                val inc = src[base + (i + r + 1).coerceIn(0, len - 1) * step]
                a += (inc ushr 24) - (out ushr 24)
                red += ((inc shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                g += ((inc shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                b += (inc and 0xFF) - (out and 0xFF)
            }
        }
    }
}

/** Paints the keyboard background: the theme's gradient and glows, or the user's photo with a dim layer. */
class KeyboardBackground(private val style: KeyboardStyle) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val src = Rect()
    private val dst = RectF()

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val t = style.theme
        val photo = style.photo
        if (photo != null) {
            // centre-crop
            val scale = maxOf(b.width().toFloat() / photo.width, b.height().toFloat() / photo.height)
            val w = (b.width() / scale).toInt()
            val h = (b.height() / scale).toInt()
            src.set((photo.width - w) / 2, (photo.height - h) / 2, (photo.width + w) / 2, (photo.height + h) / 2)
            dst.set(b)
            paint.shader = null
            canvas.drawBitmap(photo, src, dst, paint)
            paint.color = if (t.dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            paint.alpha = (style.photoDim * 255).toInt().coerceIn(0, 255)
            canvas.drawRect(b, paint)
            paint.alpha = 255
            return
        }
        paint.shader = LinearGradient(0f, b.top.toFloat(), 0f, b.bottom.toFloat(), t.bgTop, t.bgBottom, Shader.TileMode.CLAMP)
        canvas.drawRect(b, paint)
        for (g in t.glows) {
            val cx = b.left + g.x * b.width()
            val cy = b.top + g.y * b.height()
            val r = g.radius * b.width()
            paint.shader = RadialGradient(cx, cy, r, g.color, g.color and 0x00FFFFFF, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, r, paint)
        }
        paint.shader = null
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
