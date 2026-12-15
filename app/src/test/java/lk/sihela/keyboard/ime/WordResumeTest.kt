package lk.sihela.keyboard.ime

import lk.sihela.keyboard.translit.Singlish
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Typing on after an existing word carries on with that word. */
class WordResumeTest {
    private val none: (String) -> String? = { null }

    @Test fun englishWordBeforeTheCursor() {
        val f = WordResume.find("I am typ", null, sinhala = false, none)!!
        assertEquals("typ", f.word)
        assertEquals("typ", f.latin)
        assertEquals("Hello", WordResume.find("Hello", ' ', sinhala = false, none)!!.latin)
        assertEquals("quote", WordResume.find("he said \"quote", null, sinhala = false, none)!!.word)
    }

    @Test fun notAfterASpaceSymbolOrInsideAWord() {
        assertNull(WordResume.find("hello ", null, sinhala = false, none))
        assertNull(WordResume.find("hello.", null, sinhala = false, none))
        assertNull(WordResume.find("hel", 'l', sinhala = false, none)) // the cursor is inside "hell"
        assertNull(WordResume.find("abc123def", null, sinhala = false, none)) // part of a code
        assertNull(WordResume.find("me@mail", null, sinhala = false, none)) // an address
        assertNull(WordResume.find("x".repeat(WordResume.MAX + 1), null, sinhala = false, none))
        assertNull(WordResume.find("", null, sinhala = false, none))
    }

    @Test fun onlyTheLanguageBeingTyped() {
        assertNull(WordResume.find("hello", null, sinhala = true, none))
        assertNull(WordResume.find("කොහොමද", null, sinhala = false, none))
    }

    @Test fun sinhalaWordGetsSinglishThatTypesExactlyIt() {
        val typed = "kohomad"
        val word = Singlish.toSinhala(typed)
        // What was typed for it, when remembered.
        val remembered = WordResume.find("hari $word", null, sinhala = true) { if (it == word) typed else null }!!
        assertEquals(word, remembered.word)
        assertEquals(typed, remembered.latin)
        // Otherwise a spelling that gives the same Sinhala.
        val worked = WordResume.find("hari කොහොමද", null, sinhala = true, none)!!
        assertEquals("කොහොමද", Singlish.toSinhala(worked.latin))
        // A remembered spelling that no longer matches (the word was corrected) isn't used.
        val stale = WordResume.find("කොහොමද", null, sinhala = true) { "kohomad" }!!
        assertEquals("කොහොමද", Singlish.toSinhala(stale.latin))
    }

    @Test fun carryingOnJoinsTheSinhalaLetter() {
        // Backspace after කොහොමඩ් then "a": the a joins the word (කොහොමඩ), not a new අ.
        val word = Singlish.toSinhala("kohomad")
        val f = WordResume.find(word, null, sinhala = true) { "kohomad" }!!
        assertEquals(Singlish.toSinhala("kohomada"), Singlish.toSinhala(f.latin + "a"))
    }
}
