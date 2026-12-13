package lk.sihela.keyboard.translit

import lk.sihela.keyboard.dict.WordList
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Runs against the real bundled word lists in src/main/assets. */
class ConverterTest {
    companion object {
        private val converter by lazy {
            val si = File("src/main/assets/si_words.tsv").bufferedReader(Charsets.UTF_8).use { WordList.read(it, Fuzzy::ofSinhala) }
            val en = File("src/main/assets/en_words.tsv").bufferedReader(Charsets.UTF_8).use { WordList.read(it) { w -> w } }
            Converter(si, en)
        }
    }

    @Test fun shorthandAndSoundAlikeWords() {
        assertEquals("මං හරි", converter.toSinhala("mn hari"))
        assertEquals("කොහොමද", converter.toSinhala("kohomada"))
        assertEquals("දැන් එකක් කරන්න", converter.toSinhala("dn ekk krnna"))
    }

    @Test fun keepsSpacesPunctuationAndAddresses() {
        assertEquals("හරි,\nමං  එන්නම් me@x.lk 10am", converter.toSinhala("hari,\nmn  ennam me@x.lk 10am"))
        assertEquals("ඔයා 😀", converter.toSinhala("oya 😀"))
    }

    @Test fun sinhalaToSinglish() {
        assertEquals("mama gedhara yanawa.", Converter.toSinglish("මම ගෙදර යනවා."))
        assertEquals("ok mama", Converter.toSinglish("ok මම"))
    }
}
