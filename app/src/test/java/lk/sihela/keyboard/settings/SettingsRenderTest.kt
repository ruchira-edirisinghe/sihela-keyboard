package lk.sihela.keyboard.settings

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import lk.sihela.keyboard.Prefs
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.Duration

/**
 * Draws each settings screen, light and dark, into app/build/settings-shots/ so the design
 * can be checked by eye without a phone. Not an assertion test.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsRenderTest {
    private val out = File("build/settings-shots").apply { mkdirs() }

    private fun shot(name: String, screen: String?, night: Boolean, tall: Boolean) {
        RuntimeEnvironment.setQualifiers(
            (if (tall) "w411dp-h2600dp" else "w411dp-h891dp") + (if (night) "-night" else "-notnight") + "-xxhdpi"
        )
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        Prefs(ctx).onboardingDone = screen != null
        Prefs(ctx).nameAsked = true
        // No network in tests: a check "just now" makes the automatic check wait.
        Prefs(ctx).lastUpdateCheck = System.currentTimeMillis()
        val intent = Intent(ctx, MainActivity::class.java)
        if (screen != null && screen != Screens.HOME) intent.putExtra("screen", screen)
        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).setup()
        repeat(6) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500)) }
        val view = controller.get().window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        FileOutputStream(File(out, "$name-${if (night) "dark" else "light"}.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        controller.pause().stop().destroy()
    }

    @Test fun render() {
        for (night in listOf(false, true)) {
            shot("01-onboarding", null, night, tall = false)
            shot("02-home", Screens.HOME, night, tall = false)
            shot("03-home-full", Screens.HOME, night, tall = true)
            shot("04-customize", Screens.CUSTOMIZE, night, tall = true)
            shot("05-setup", Screens.SETUP, night, tall = false)
            shot("06-otp", Screens.OTP, night, tall = true)
            shot("07-typing", Screens.TYPING, night, tall = true)
            shot("08-clipboard", Screens.CLIPBOARD, night, tall = false)
            shot("09-guide", Screens.GUIDE, night, tall = true)
            shot("10-help", Screens.HELP, night, tall = true)
            shot("11-updates", Screens.UPDATES, night, tall = false)
            shot("12-writing-tools", Screens.WRITING, night, tall = true)
            shot("13-backup", Screens.BACKUP, night, tall = false)
            shot("14-top-bar", Screens.TOP_BAR, night, tall = true)
            dialogs(night)
        }
    }

    /** Home on an install that hasn't been asked its name: draws each popup in turn (What's new, then the name). */
    private fun dialogs(night: Boolean) {
        RuntimeEnvironment.setQualifiers("w411dp-h891dp" + (if (night) "-night" else "-notnight") + "-xxhdpi")
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        Prefs(ctx).apply { onboardingDone = true; nameAsked = false; userName = ""; lastUpdateCheck = System.currentTimeMillis() }
        val controller = Robolectric.buildActivity(MainActivity::class.java, Intent(ctx, MainActivity::class.java)).setup()
        var seen: android.app.Dialog? = null
        for (i in 1..2) {
            repeat(6) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500)) }
            val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog() ?: break
            if (dialog === seen || !dialog.isShowing) break
            seen = dialog
            val view = dialog.window!!.decorView
            val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            FileOutputStream(File(out, "15-dialog-$i-${if (night) "dark" else "light"}.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            dialog.dismiss()
        }
        controller.pause().stop().destroy()
    }
}
