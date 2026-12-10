package lk.singlish.keyboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import lk.singlish.keyboard.Prefs
import lk.singlish.keyboard.Shared
import lk.singlish.keyboard.clip.ClipboardPanel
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

    private fun shot(name: String, theme: KeyboardTheme, configure: (HeaderBar, FrameLayout, KeyboardView) -> Unit) {
        val root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(theme.background) }
        val header = HeaderBar(ctx).apply { this.theme = theme }
        val content = FrameLayout(ctx)
        val kv = KeyboardView(ctx).apply { this.theme = theme }
        content.addView(kv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, header.heightPx))
        root.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, kv.heightFor(4, 54f)))
        configure(header, content, kv)
        val w = ctx.resources.displayMetrics.widthPixels
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        val bmp = Bitmap.createBitmap(root.measuredWidth, root.measuredHeight, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        FileOutputStream(File(out, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val tools = listOf(
        HeaderBar.Tool(Icon.EMOJI, "Emoji") {},
        HeaderBar.Tool(Icon.CLIPBOARD, "Clipboard") {},
        HeaderBar.Tool(Icon.SETTINGS, "Settings") {},
    )
    private val otpChip = HeaderBar.Chip("482913 · WhatsApp", Icon.KEY, true, "", {}, {})

    @Test fun render() {
        shot("1-sinhala-light-otp", KeyboardTheme.LIGHT) { h, _, kv ->
            h.setTools(tools); h.setLeading(listOf(otpChip))
            kv.layout = Layouts.alpha(false); kv.sinhala = true
        }
        shot("2-sinhala-suggestions-shift", KeyboardTheme.LIGHT) { h, _, kv ->
            h.showSuggestions(listOf("කොහොමඩ", "කොහොමද", "කොහොම", "කොහෙද"))
            kv.layout = Layouts.alpha(false); kv.sinhala = true; kv.shift = ShiftState.ON
        }
        shot("3-english-dark", KeyboardTheme.DARK) { h, _, kv ->
            h.setTools(tools)
            h.setLeading(listOf(HeaderBar.Chip("https://example.com/a-long-link", Icon.CLIPBOARD, false, "", {})))
            kv.layout = Layouts.alpha(false); kv.sinhala = false; kv.langLabel = "EN"; kv.spaceLabel = "English"
            kv.enterIcon = Icon.SEND
        }
        shot("4-symbols", KeyboardTheme.LIGHT) { h, _, kv -> h.setTools(tools); kv.layout = Layouts.symbols() }
        shot("5-symbols2-dark", KeyboardTheme.DARK) { h, _, kv -> h.setTools(tools); kv.layout = Layouts.symbols2() }
        shot("6-number-otp", KeyboardTheme.LIGHT) { h, _, kv ->
            h.setTools(tools); h.setLeading(listOf(otpChip)); kv.layout = Layouts.number(); kv.enterLabel = "Done"
        }
        shot("7-emoji", KeyboardTheme.LIGHT) { h, content, kv ->
            h.setTools(tools); h.setActiveTool(Icon.EMOJI)
            kv.visibility = View.INVISIBLE
            content.addView(EmojiPanel(ctx, Prefs(ctx)).apply { applyTheme(KeyboardTheme.LIGHT) })
        }
        shot("8-clipboard-dark", KeyboardTheme.DARK) { h, content, kv ->
            h.setTools(tools); h.setActiveTool(Icon.CLIPBOARD)
            val history = Shared.clipboard(ctx)
            history.add("Meeting at 4.30 at the office")
            history.add("https://maps.app.goo.gl/example")
            history.add("ඔයා කොහෙද ඉන්නේ?")
            history.all().last().let { history.setPinned(it.id, true) }
            kv.visibility = View.INVISIBLE
            content.addView(ClipboardPanel(ctx, history, Prefs(ctx)).apply { applyTheme(KeyboardTheme.DARK) })
        }
    }
}
