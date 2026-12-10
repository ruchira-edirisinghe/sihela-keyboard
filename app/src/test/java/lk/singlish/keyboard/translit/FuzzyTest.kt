package lk.singlish.keyboard.translit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyTest {
    @Test fun sinhalaKeys() {
        assertEquals("kohomada", Fuzzy.ofSinhala("කොහොමද"))
        assertEquals("lankava", Fuzzy.ofSinhala("ලංකාව"))
        assertEquals("sri", Fuzzy.ofSinhala("ශ්‍රී"))
        assertEquals("kama", Fuzzy.ofSinhala("කෑම"))
        assertEquals("amma", Fuzzy.ofSinhala("අම්මා"))
    }

    @Test fun latinMatchesLooseTyping() {
        val target = Fuzzy.ofSinhala("කොහොමද")
        assertTrue(target in Fuzzy.ofLatin("kohomada"))
        assertTrue(target in Fuzzy.ofLatin("kohomadha"))
        assertTrue(Fuzzy.ofSinhala("ලංකාව") in Fuzzy.ofLatin("lankawa"))
        assertTrue(Fuzzy.ofSinhala("කෑම") in Fuzzy.ofLatin("kaema"))
    }

    @Test fun eeGivesBothVowels() {
        val keys = Fuzzy.ofLatin("mee")
        assertTrue("mi" in keys)
        assertTrue("me" in keys)
    }

    @Test fun sameKeyForTypedAndConverted() {
        for (w in listOf("gedhara", "lassana", "sthuuthiyi", "ammaa", "kramaya")) {
            val sinhala = Singlish.toSinhala(w)
            assertTrue("$w -> $sinhala", Fuzzy.ofSinhala(sinhala) in Fuzzy.ofLatin(w))
        }
    }
}
