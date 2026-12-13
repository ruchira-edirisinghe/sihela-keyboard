package lk.sihela.keyboard.dict

import lk.sihela.keyboard.translit.Fuzzy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/** Runs against the real bundled word lists in src/main/assets. */
class AutoCorrectTest {
    companion object {
        private val si by lazy {
            File("src/main/assets/si_words.tsv").bufferedReader(Charsets.UTF_8).use { WordList.read(it, Fuzzy::ofSinhala) }
        }
        private val en by lazy {
            File("src/main/assets/en_words.tsv").bufferedReader(Charsets.UTF_8).use { WordList.read(it) { w -> w } }
        }
    }

    private fun ac(userEn: UserWords = UserWords(null), userSi: UserWords = UserWords(null)) = AutoCorrect(si, en, userSi, userEn)

    @Test fun fixesCommonSlips() {
        val a = ac()
        assertEquals("the", a.english("teh"))
        assertEquals("hello", a.english("helo"))
        assertEquals("because", a.english("becuase"))
        assertEquals("The", a.english("Teh"))
        assertEquals("THE", a.english("TEH"))
    }

    @Test fun apostrophesAndI() {
        val a = ac()
        assertEquals("don't", a.english("dont"))
        assertEquals("I'm", a.english("im"))
        assertEquals("Don't", a.english("Dont"))
        assertEquals("I", a.english("i"))
    }

    @Test fun leavesRealWordsAlone() {
        val a = ac()
        for (w in listOf("the", "form", "from", "bad", "had", "okay", "ok", "iPhone", "lets", "at")) {
            assertNull(w, a.english(w))
        }
    }

    @Test fun learnedWordsAreNeverChanged() {
        val user = UserWords(null).apply { learn("helo"); learn("helo") }
        assertNull(ac(userEn = user).english("helo"))
    }

    @Test fun aWordTypedOnceIsStillCorrected() {
        val user = UserWords(null).apply { learn("helo") }
        assertEquals("hello", ac(userEn = user).english("helo"))
    }

    @Test fun sinhalaSoundsAlike() {
        val a = ac()
        assertEquals("කොහොමද", a.sinhala("kohomada"))
        // Already a word: kept.
        assertNull(a.sinhala("mama"))
        // Common English typed in Sinhala mode: kept.
        assertNull(a.sinhala("okay"))
    }

    @Test fun editsIncludeNeighbourKeys() {
        val e = AutoCorrect.edits("cat").keys
        assert("vat" in e && "xat" in e && "at" in e && "act" in e && "cart" in e)
        assert("pat" !in e) // p is nowhere near c
    }
}
