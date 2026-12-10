package lk.sihela.keyboard.ime

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Checks the emoji styles with real font rendering (needs an x64 JDK, like the other render tests). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class EmojiStyleRenderTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Test fun bundledStylesDrawColour() {
        assertTrue(EmojiStyle.works(ctx, EmojiStyle.TWEMOJI))
        assertTrue(EmojiStyle.works(ctx, EmojiStyle.NOTO))
        assertTrue(EmojiStyle.works(ctx, EmojiStyle.SYSTEM))
    }

    @Test fun acceptsAColourEmojiFont() {
        val error = EmojiStyle.saveCustom(ctx, ctx.assets.open("fonts/twemoji.ttf"))
        assertNull(error)
        assertTrue(EmojiStyle.hasCustom(ctx))
        assertTrue(EmojiStyle.works(ctx, EmojiStyle.CUSTOM))
        assertNotNull(EmojiStyle.typeface(ctx, EmojiStyle.CUSTOM))
        EmojiStyle.removeCustom(ctx)
        // Windows can't delete a font file the test JVM still has open; Android (Linux) can.
        if (!System.getProperty("os.name").orEmpty().startsWith("Windows")) assertTrue(!EmojiStyle.hasCustom(ctx))
    }

    @Test fun rejectsAFileThatIsNotAFont() {
        val error = EmojiStyle.saveCustom(ctx, ByteArray(5000) { (it * 31).toByte() }.inputStream())
        assertNotNull(error)
        assertTrue(!EmojiStyle.hasCustom(ctx))
    }

    @Test fun rejectsAFontWithoutColourEmoji() {
        val arial = File("C:/Windows/Fonts/arial.ttf")
        assumeTrue(arial.exists())
        val error = EmojiStyle.saveCustom(ctx, arial.inputStream())
        assertEquals("That font has no colour emoji Android can draw. Choose a colour emoji font (.ttf).", error)
        assertTrue(!EmojiStyle.hasCustom(ctx))
    }
}
