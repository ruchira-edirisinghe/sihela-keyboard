package lk.sihela.keyboard.settings

import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import lk.sihela.keyboard.Prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
/** Robolectric (an x64 JDK on Windows, see app/build.gradle.kts). */
class BackupRoboTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Test fun passwordSuggestionsAreOnByDefault() {
        Prefs(ctx).sp.edit(commit = true) { clear() }
        assertTrue(Prefs(ctx).passwordSuggestions)
        assertEquals("b", Backup.kindOf("password_suggestions"))
    }

    @Test fun passwordSuggestionsSurviveABackup() {
        val prefs = Prefs(ctx)
        prefs.sp.edit(commit = true) { clear() }
        prefs.passwordSuggestions = false
        val (json, _) = Backup.toJson(ctx)
        prefs.sp.edit(commit = true) { clear() }
        assertTrue(Prefs(ctx).passwordSuggestions)
        Backup.restore(ctx, json)
        assertFalse(Prefs(ctx).passwordSuggestions)
    }
}
