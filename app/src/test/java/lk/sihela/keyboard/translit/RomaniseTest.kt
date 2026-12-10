package lk.sihela.keyboard.translit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RomaniseTest {
    @Test fun everydayWords() {
        assertEquals(listOf("mama"), Romanise.toLatin("මම"))
        assertEquals(listOf("sinhala"), Romanise.toLatin("සිංහල"))
        assertEquals(listOf("lassanayi", "lassanai"), Romanise.toLatin("ලස්සනයි"))
        assertEquals(listOf("kohomadha", "kohomada"), Romanise.toLatin("කොහොමද"))
        assertEquals(listOf("gedhara", "gedara"), Romanise.toLatin("ගෙදර"))
        assertEquals(listOf("api"), Romanise.toLatin("අපි"))
    }

    @Test fun joinedLetters() {
        assertTrue("shrama" in Romanise.toLatin("ශ්‍රම"))
        assertTrue("widhyawa" in Romanise.toLatin("විද්‍යාව"))
    }

    @Test fun roundTripsThroughSinglish() {
        for (w in listOf("මම", "අපි", "ගෙදර", "කොහොමද", "හෙට", "බොන්න")) {
            assertTrue(w, Romanise.toLatin(w).any { Singlish.toSinhala(it) == w })
        }
    }

    @Test fun unknownLettersGiveNothing() {
        assertEquals(emptyList<String>(), Romanise.toLatin("abc"))
    }
}
