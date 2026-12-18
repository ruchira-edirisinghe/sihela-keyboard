package lk.sihela.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The three numbers-and-symbols pages: Samsung's layout, every symbol once, pages in a loop. */
class SymbolPagesTest {
    private val pages = listOf(Layouts.symbols(), Layouts.symbols2(), Layouts.symbols3())

    private fun typed(l: KeyboardLayout) = l.rows.dropLast(1).flatMap { r -> r.keys.filter { it.isChar } }
        .map { it.text ?: it.label }

    @Test fun samsungLayout() {
        val p1 = pages[0].rows.map { r -> r.keys.filter { it.isChar }.joinToString("") { it.label } }
        assertEquals(listOf("1234567890", "+×÷=/_<>[]", "!@#£%^&*()", "-'\":;,?", ",."), p1)
        val p2 = pages[1].rows.map { r -> r.keys.filter { it.isChar }.joinToString("") { it.label } }
        assertEquals(listOf("1234567890", "`~\\|{}€$¥₩", "°•○●□■♤♡◇♧", "☆▪¤《》¡¿", ",."), p2)
    }

    @Test fun pageKeysTurnToTheNextPage() {
        val pageKey = pages.map { l -> l.rows[3].keys.first() }
        assertEquals(listOf("1/3", "2/3", "3/3"), pageKey.map { it.label })
        assertEquals(listOf(Code.SYMBOLS2, Code.SYMBOLS3, Code.SYMBOLS), pageKey.map { it.code })
        pages.forEach { l ->
            assertTrue(l.kind.isSymbols)
            assertEquals(Code.DELETE, l.rows[3].keys.last().code)
            assertEquals(Code.ALPHA, l.rows.last().keys.first().code)
        }
    }

    @Test fun everyPageIsFullAndNoSymbolRepeats() {
        pages.forEach { l -> l.rows.forEach { r -> assertEquals(10f, r.keys.sumOf { it.width.toDouble() }.toFloat(), 0.001f) } }
        val symbols = pages.flatMap { typed(it).drop(10) } // the digits are on every page
        assertEquals(symbols.size, symbols.toSet().size)
        // Nothing from the old pages went missing.
        val all = symbols.toSet()
        listOf("$", "₹", "රු.", "©", "®", "™", "√", "π", "∆", "¶", "…", "\\", "|", "{", "}").forEach {
            assertTrue("$it is on a page", it in all)
        }
    }
}
