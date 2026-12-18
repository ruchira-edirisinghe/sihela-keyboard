package lk.sihela.keyboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import lk.sihela.keyboard.Prefs
import lk.sihela.keyboard.Shared
import lk.sihela.keyboard.clip.ClipboardPanel
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Draws the real keyboard views into app/build/keyboard-shots/ so the layout can be checked
 * by eye without a phone. Not an assertion test.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class KeyboardRenderTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val out = File("build/keyboard-shots").apply { mkdirs() }

    private fun shot(
        name: String, style: KeyboardStyle, rows: Float = 4f,
        afterLayout: (KeyboardView) -> Unit = {},
        configure: (HeaderBar, FrameLayout, KeyboardView) -> Unit,
    ) {
        val theme = style.theme
        val root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; background = KeyboardBackground(style) }
        val header = HeaderBar(ctx).apply { this.theme = theme }
        val content = FrameLayout(ctx)
        val kv = KeyboardView(ctx).apply { this.style = style }
        content.addView(kv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, header.heightPx))
        root.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, kv.heightFor(rows, KeyboardView.ROW_HEIGHT_DP)))
        configure(header, content, kv)
        val w = ctx.resources.displayMetrics.widthPixels
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        afterLayout(kv)
        val bmp = Bitmap.createBitmap(root.measuredWidth, root.measuredHeight, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        FileOutputStream(File(out, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val tools = listOf(
        HeaderBar.Tool(Icon.EMOJI, "Emoji", pinned = true) {},
        HeaderBar.Tool(Icon.CLIPBOARD, "Clipboard") {},
        HeaderBar.Tool(Icon.SETTINGS, "Settings") {},
    )
    private val otpChip = HeaderBar.Chip("482913 · WhatsApp", Icon.KEY, true, "", {}, {}, shortText = "482913")

    @Test fun render() {
        shot("01-frost-sinhala-otp", KeyboardStyle(KeyboardTheme.FROST)) { h, _, kv ->
            h.setTools(tools); h.setLeading(listOf(otpChip))
            kv.layout = Layouts.alpha(false); kv.sinhala = true
        }
        shot("02-frost-suggestions", KeyboardStyle(KeyboardTheme.FROST)) { h, _, kv ->
            h.setTools(tools)
            h.showSuggestions(listOf("කොහොමද", "කොහොම", "කොහෙද", "කොහේද"))
            kv.layout = Layouts.alpha(false); kv.sinhala = true; kv.shift = ShiftState.ON
        }
        shot("03-midnight-english", KeyboardStyle(KeyboardTheme.MIDNIGHT)) { h, _, kv ->
            h.setTools(tools); h.setLeading(listOf(otpChip))
            kv.layout = Layouts.alpha(false); kv.sinhala = false; kv.langLabel = "EN"; kv.spaceLabel = "English"; h.setLanguage(false)
            kv.enterIcon = Icon.SEND
        }
        shot("04-neon", KeyboardStyle(KeyboardTheme.NEON)) { h, _, kv ->
            h.setTools(tools); kv.layout = Layouts.alpha(false); kv.sinhala = true
        }
        shot("05-sunset-big-keys", KeyboardStyle(KeyboardTheme.SUNSET, gapScale = 1.4f, labelScale = 1.1f, boldLabels = true)) { h, _, kv ->
            h.setTools(tools); kv.layout = Layouts.alpha(false); kv.sinhala = true
        }
        shot("06-ocean-one-handed", KeyboardStyle(KeyboardTheme.OCEAN, oneHanded = 1)) { h, _, kv ->
            h.setTools(tools); kv.layout = Layouts.alpha(false); kv.sinhala = true
        }
        shot("07-rose-symbols", KeyboardStyle(KeyboardTheme.ROSE)) { h, _, kv ->
            h.setTools(tools); kv.layout = Layouts.symbols()
        }
        shot("07b-midnight-symbols-2", KeyboardStyle(KeyboardTheme.MIDNIGHT)) { h, _, kv ->
            h.setTools(tools); kv.layout = Layouts.symbols2()
        }
        shot("07c-midnight-symbols-3", KeyboardStyle(KeyboardTheme.MIDNIGHT)) { h, _, kv ->
            h.setTools(tools); kv.layout = Layouts.symbols3()
        }
        shot("08-amoled-number", KeyboardStyle(KeyboardTheme.AMOLED)) { h, _, kv ->
            h.setTools(tools); h.setLeading(listOf(otpChip)); kv.layout = Layouts.number(); kv.enterLabel = "Done"
        }
        shot("09-frost-emoji", KeyboardStyle(KeyboardTheme.FROST)) { h, content, kv ->
            h.setTools(tools); h.setActiveTool(Icon.EMOJI)
            kv.visibility = View.INVISIBLE
            content.addView(EmojiPanel(ctx, Prefs(ctx)).apply { applyTheme(KeyboardTheme.FROST) })
        }
        for ((n, id) in listOf("11-midnight-emoji-twemoji" to EmojiStyle.TWEMOJI, "12-frost-emoji-noto" to EmojiStyle.NOTO)) {
            val theme = if (id == EmojiStyle.NOTO) KeyboardTheme.FROST else KeyboardTheme.MIDNIGHT
            println("emoji style $id draws colour: ${EmojiStyle.works(ctx, id)}")
            shot(n, KeyboardStyle(theme)) { h, content, kv ->
                h.setTools(tools); h.setActiveTool(Icon.EMOJI)
                kv.visibility = View.INVISIBLE
                content.addView(EmojiPanel(ctx, Prefs(ctx)).apply { applyTheme(theme); emojiTypeface = EmojiStyle.typeface(ctx, id) })
            }
        }
        shot("13-slate-number-row", KeyboardStyle(KeyboardTheme.SLATE), rows = 4 + Layouts.NUMBER_ROW_HEIGHT) { h, _, kv ->
            h.setTools(tools); kv.layout = Layouts.alpha(true); kv.sinhala = true
        }
        shot("10-midnight-clipboard", KeyboardStyle(KeyboardTheme.MIDNIGHT)) { h, content, kv ->
            h.setTools(tools); h.setActiveTool(Icon.CLIPBOARD)
            val history = Shared.clipboard(ctx)
            history.add("Meeting at 4.30 at the office")
            history.add("https://maps.app.goo.gl/example")
            history.add("ඔයා කොහෙද ඉන්නේ?")
            history.all().last().let { history.setPinned(it.id, true) }
            kv.visibility = View.INVISIBLE
            content.addView(ClipboardPanel(ctx, history, Prefs(ctx)).apply { applyTheme(KeyboardTheme.MIDNIGHT) })
        }
        val aiTools = listOf(
            HeaderBar.Tool(Icon.EMOJI, "Emoji", pinned = true) {},
            HeaderBar.Tool(Icon.SPARKLE, "Writing tools") {},
            HeaderBar.Tool(Icon.CLIPBOARD, "Clipboard") {},
            HeaderBar.Tool(Icon.SETTINGS, "Settings") {},
        )
        shot("14-frost-writing-tools", KeyboardStyle(KeyboardTheme.FROST)) { h, content, kv ->
            h.setTools(aiTools); h.setActiveTool(Icon.SPARKLE)
            kv.visibility = View.INVISIBLE
            content.addView(AiPanel(ctx).apply { applyTheme(KeyboardTheme.FROST); showMenu("Works on all the text in this box. English only.") })
        }
        shot("15-midnight-rewrite", KeyboardStyle(KeyboardTheme.MIDNIGHT)) { h, content, kv ->
            h.setTools(aiTools); h.setActiveTool(Icon.SPARKLE)
            kv.visibility = View.INVISIBLE
            content.addView(AiPanel(ctx).apply {
                applyTheme(KeyboardTheme.MIDNIGHT)
                showResult(
                    lk.sihela.keyboard.ai.AiTask.RewriteAll,
                    listOf(
                        "Rephrase" to "I'd like to go home now since it's getting late.",
                        "Friendly" to "Hey, I think I'll head home now, it's getting pretty late!",
                        "Professional" to "I would like to leave now, as it is getting late.",
                        "Shorten" to "It's late, I'm going home.",
                    ),
                )
            })
        }
        shot("16-frost-writing-result", KeyboardStyle(KeyboardTheme.FROST)) { h, content, kv ->
            h.setTools(aiTools); h.setActiveTool(Icon.SPARKLE)
            kv.visibility = View.INVISIBLE
            content.addView(AiPanel(ctx).apply {
                applyTheme(KeyboardTheme.FROST)
                showResult(
                    lk.sihela.keyboard.ai.AiTask.Rewrite(lk.sihela.keyboard.ai.AiTask.Tone.PROFESSIONAL),
                    listOf("Professional" to "Thank you for the update. I will review the document and send my comments by tomorrow afternoon."),
                )
            })
        }
        shot("17-midnight-blue-keys", KeyboardStyle(KeyboardTheme.MIDNIGHT, keyColor = 0xFF3D6BFF.toInt())) { h, _, kv ->
            h.setTools(aiTools); kv.layout = Layouts.alpha(false); kv.sinhala = true
        }
        shot("18-frost-narrow-keys", KeyboardStyle(KeyboardTheme.FROST, keyColor = 0xFFCFC4F5.toInt(), keyWidthScale = 0.85f)) { h, _, kv ->
            h.setTools(aiTools); kv.layout = Layouts.alpha(false); kv.sinhala = false
        }
        val voiceTools = listOf(
            HeaderBar.Tool(Icon.EMOJI, "Emoji", pinned = true) {},
            HeaderBar.Tool(Icon.MIC, "Voice typing") {},
            HeaderBar.Tool(Icon.CLIPBOARD, "Clipboard") {},
            HeaderBar.Tool(Icon.SETTINGS, "Settings") {},
        )
        shot("19-frost-predictions", KeyboardStyle(KeyboardTheme.FROST)) { h, _, kv ->
            h.setTools(tools); h.setLanguage(false); h.showPredictions(listOf("you", "to", "much"))
            kv.layout = Layouts.alpha(false); kv.sinhala = false; kv.langLabel = "EN"; kv.spaceLabel = "English"
        }
        shot("20-midnight-swipe", KeyboardStyle(KeyboardTheme.MIDNIGHT), afterLayout = { kv ->
            // A finger sliding k-o-h-o-m-a-d-a, still down, so the trail shows.
            val keys = kv.swipeKeys()
            val path = "kohomada"
            val t0 = android.os.SystemClock.uptimeMillis()
            fun ev(action: Int, x: Float, y: Float, t: Long) =
                android.view.MotionEvent.obtain(t0, t0 + t, action, x, y, 0).also { kv.dispatchTouchEvent(it); it.recycle() }
            ev(android.view.MotionEvent.ACTION_DOWN, keys.x['k' - 'a'], keys.y['k' - 'a'], 0)
            var t = 0L
            for (i in 1 until path.length) {
                val a = path[i - 1] - 'a'
                val b = path[i] - 'a'
                for (s in 1..6) {
                    t += 8
                    ev(android.view.MotionEvent.ACTION_MOVE, keys.x[a] + (keys.x[b] - keys.x[a]) * s / 6f, keys.y[a] + (keys.y[b] - keys.y[a]) * s / 6f, t)
                }
            }
        }) { h, _, kv ->
            h.setTools(tools); h.showSuggestions(listOf("කොහොමද", "කොහොම", "කොහෙද"))
            kv.layout = Layouts.alpha(false); kv.sinhala = true; kv.swipeTyping = true
        }
        shot("21-ocean-wijesekara", KeyboardStyle(KeyboardTheme.OCEAN)) { h, _, kv ->
            h.setTools(tools); h.showSuggestions(listOf("කොහොමද", "කොහොම", "කොහෙද"))
            kv.layout = Layouts.wijesekara(false); kv.sinhala = true
        }
        shot("22-frost-voice", KeyboardStyle(KeyboardTheme.FROST)) { h, content, kv ->
            h.setTools(voiceTools); h.setActiveTool(Icon.MIC)
            kv.visibility = View.INVISIBLE
            content.addView(VoicePanel(ctx).apply { applyTheme(KeyboardTheme.FROST); sinhala = true; showPreview("Listening… speak Sinhala") })
        }
        shot("23-neon-glass", KeyboardStyle(KeyboardTheme.NEON, glass = 1f)) { h, _, kv ->
            h.setTools(tools); kv.layout = Layouts.alpha(false); kv.sinhala = true
        }
        shot("24-frost-glass", KeyboardStyle(KeyboardTheme.FROST, glass = 0.7f)) { h, _, kv ->
            h.setTools(tools); kv.layout = Layouts.alpha(false); kv.sinhala = true
        }
        shot("25-slate-outlines-round", KeyboardStyle(KeyboardTheme.SLATE, keyOutline = true, keyRadiusDp = 12f)) { h, _, kv ->
            h.setTools(tools); h.setLanguage(false); kv.layout = Layouts.alpha(false); kv.sinhala = false
        }
        shot("26-photo-glass", KeyboardStyle(KeyboardTheme.MIDNIGHT, photo = samplePhoto(), photoDim = 0.2f, keyOpacity = 0.85f, glass = 0.8f)) { h, _, kv ->
            h.setTools(tools); kv.layout = Layouts.alpha(false); kv.sinhala = true
        }
        // The language switch on the right, next to the hide arrow: tools, then with a code.
        shot("27-midnight-switch-right", KeyboardStyle(KeyboardTheme.MIDNIGHT, switchOnRight = true)) { h, _, kv ->
            h.switchOnRight = true; h.setTools(tools); kv.layout = Layouts.alpha(false); kv.sinhala = true
        }
        shot("28-frost-switch-right-otp", KeyboardStyle(KeyboardTheme.FROST, switchOnRight = true)) { h, _, kv ->
            h.switchOnRight = true; h.setTools(tools); h.setLeading(listOf(otpChip)); kv.layout = Layouts.alpha(false); kv.sinhala = true
        }
    }

    /** A made-up colourful picture standing in for a background photo. */
    private fun samplePhoto(): Bitmap {
        val bmp = Bitmap.createBitmap(720, 480, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFF1B3A5C.toInt())
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val spots = listOf(Triple(120f, 140f, 0xFFFF8A50), Triple(420f, 90f, 0xFFFFD45C), Triple(620f, 330f, 0xFFE0457B), Triple(260f, 400f, 0xFF2E9E5B))
        for ((x, y, col) in spots) { p.color = col.toInt(); c.drawCircle(x, y, 120f, p) }
        return bmp
    }
}
