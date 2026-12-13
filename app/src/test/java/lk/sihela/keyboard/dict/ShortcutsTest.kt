package lk.sihela.keyboard.dict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ShortcutsTest {
    private val list = listOf(Shortcuts.Shortcut("@addr", "No 12, Galle Road\nColombo 3"), Shortcuts.Shortcut("acc", "1234 5678"))

    @Test fun matchesWithTheSymbolBefore() {
        val (s, take) = Shortcuts.match(list, "send to @", "addr")!!
        assertEquals("@addr", s.trigger)
        assertEquals(1, take)
    }

    @Test fun matchesPlainWordsAndIgnoresCase() {
        assertEquals(0, Shortcuts.match(list, "my ", "Acc")!!.second)
        assertNull(Shortcuts.match(list, "my ", "ad"))
        assertNull(Shortcuts.match(list, "x", "addr")) // "xaddr" isn't a trigger, nor "addr" alone
    }

    @Test fun jsonRoundTripDropsBadOnes() {
        val back = Shortcuts.parse(Shortcuts.toJson(list + Shortcuts.Shortcut("a b", "x")))
        assertEquals(listOf("@addr", "acc"), back.map { it.trigger })
        assertEquals("No 12, Galle Road\nColombo 3", back[0].text)
        assertEquals(emptyList<Shortcuts.Shortcut>(), Shortcuts.parse("not json"))
    }

    @Test fun triggerRules() {
        assertNull(Shortcuts.problem("@addr"))
        assertNotNull(Shortcuts.problem("a"))
        assertNotNull(Shortcuts.problem("my addr"))
        assertNotNull(Shortcuts.problem("addr@"))
    }
}
