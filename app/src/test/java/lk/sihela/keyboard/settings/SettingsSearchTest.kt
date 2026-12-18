package lk.sihela.keyboard.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SettingsSearchTest {
    private fun first(q: String) = SettingsSearch.search(q).first().title

    @Test fun findsByTitle() {
        assertEquals("Number row", first("number row"))
        assertEquals("Vibrate on key press", first("vibrate"))
        assertEquals("Swipe typing", first("swipe"))
        assertEquals("Key height", first("key hei"))
    }

    @Test fun findsByWhatItDoes() {
        assertTrue(SettingsSearch.search("dark mode").any { it.title == "Keyboard follows" })
        assertTrue(SettingsSearch.search("haptic").any { it.title == "Vibrate on key press" })
        assertTrue(SettingsSearch.search("mic").any { it.title == "Voice typing" })
        assertTrue(SettingsSearch.search("OTP").size >= 3)
    }

    @Test fun nothingForEmptyOrUnknown() {
        assertTrue(SettingsSearch.search("").isEmpty())
        assertTrue(SettingsSearch.search("  ,. ").isEmpty())
        assertTrue(SettingsSearch.search("zzzqqq").isEmpty())
    }

    /** On tabbed screens, search has to know which tab holds the row. */
    @Test fun everyTabbedAnchorHasATab() {
        for ((screen, tabs) in listOf(Screens.TYPING to TYPING_TABS, Screens.CUSTOMIZE to CUSTOMIZE_TABS)) {
            val titles = tabs.flatMap { it.titles }.toSet()
            SettingsSearch.ALL.filter { it.screen == screen && it.anchor != null && it.anchor != "Reset look" }.forEach {
                assertTrue("${it.anchor} is on a tab of $screen", it.anchor in titles)
            }
        }
    }

    /** Each result's row must exist on its screen, or opening it highlights nothing. */
    @Test fun everyAnchorIsARealRowTitle() {
        val dir = File("src/main/java/lk/sihela/keyboard/settings")
        val source = dir.walk().filter { it.extension == "kt" && it.name != "SettingsSearch.kt" }
            .joinToString("\n") { it.readText() }
        SettingsSearch.ALL.mapNotNull { it.anchor }.forEach { anchor ->
            assertTrue("\"$anchor\" is a title in the settings screens", "\"$anchor\"" in source)
        }
        SettingsSearch.ALL.forEach { assertTrue("${it.title} has a screen name", it.where.isNotEmpty()) }
    }
}
