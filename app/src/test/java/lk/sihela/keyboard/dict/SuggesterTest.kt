package lk.sihela.keyboard.dict

import lk.sihela.keyboard.translit.Fuzzy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Runs against the real bundled word lists in src/main/assets. */
class SuggesterTest {
    companion object {
        private val si by lazy {
            File("src/main/assets/si_words.tsv").bufferedReader(Charsets.UTF_8).use { WordList.read(it, Fuzzy::ofSinhala) }
        }
        private val en by lazy {
            File("src/main/assets/en_words.tsv").bufferedReader(Charsets.UTF_8).use { WordList.read(it) { w -> w } }
        }
    }

    private fun suggester(userSi: UserWords = UserWords(null)) = Suggester(si, en, userSi, UserWords(null))

    @Test fun literalConversionComesFirst() {
        val s = suggester().sinhala("kohomadha")
        assertEquals("කොහොමද", s.first())
    }

    @Test fun looseTypingFindsRealWord() {
        val s = suggester().sinhala("sinhala")
        assertEquals("සින්හල", s.first())
        assertTrue(s.toString(), "සිංහල" in s)
    }

    @Test fun dTypedForDhStillFindsWord() {
        val s = suggester().sinhala("kohomada")
        assertEquals("කොහොමඩ", s.first())
        assertTrue(s.toString(), "කොහොමද" in s)
    }

    @Test fun doubledHFindsAspirated() {
        assertTrue(suggester().sinhala("dhharmaya").toString(), "ධර්මය" in suggester().sinhala("dhharmaya"))
    }

    @Test fun eeAlsoOffersLongI() {
        val s = suggester().sinhala("jeewithaya")
        assertEquals("ජේවිතය", s.first())
        assertTrue(s.toString(), "ජීවිතය" in s)
    }

    @Test fun aiEndingFindsWord() {
        assertTrue(suggester().sinhala("karayi").toString(), "කරයි" in suggester().sinhala("karayi"))
        // Typed the old way ("ai" is now ෛ): the -යි word is still offered.
        assertTrue(suggester().sinhala("karai").toString(), "කරයි" in suggester().sinhala("karai"))
    }

    @Test fun findsWordWithAnusvara() {
        assertTrue(suggester().sinhala("lankawa").toString(), "ලංකාව" in suggester().sinhala("lankawa"))
    }

    @Test fun prefixCompletion() {
        val s = suggester().sinhala("sthu")
        assertTrue(s.toString(), s.any { it.startsWith("ස්තුති") || it.startsWith("ස්තූති") })
    }

    @Test fun learnedWordIsSuggested() {
        val user = UserWords(null)
        repeat(3) { user.learn("මචං") }
        assertTrue(suggester(user).sinhala("macha").contains("මචං"))
    }

    @Test fun englishWordOfferedInSinhalaMode() {
        assertTrue(suggester().sinhala("hello").contains("hello"))
    }

    @Test fun englishCompletionKeepsCapital() {
        val s = suggester().english("Hel")
        assertEquals("Hel", s.first())
        assertTrue(s.toString(), "Hello" in s)
    }
}
