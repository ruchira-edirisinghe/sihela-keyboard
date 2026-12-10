package lk.sihela.keyboard.translit

import org.junit.Assert.assertEquals
import org.junit.Test

class WijesekaraTest {
    private fun w(vararg keys: String) = Wijesekara.render(keys.joinToString(""))

    @Test fun plainLetters() {
        assertEquals("මම", w("ම", "ම"))
        assertEquals("ගෙදර", w("ෙ", "ග", "ද", "ර"))
        assertEquals("කොහොමද", w("ෙ", "ක", "ා", "ෙ", "හ", "ා", "ම", "ද"))
    }

    @Test fun kombuvaBeforeConsonant() {
        assertEquals("කෙ", w("ෙ", "ක"))
        assertEquals("කේ", w("ෙ", "ක", "්"))
        assertEquals("කො", w("ෙ", "ක", "ා"))
        assertEquals("කෝ", w("ෙ", "ක", "ා", "්"))
        assertEquals("කෞ", w("ෙ", "ක", "ෟ"))
        assertEquals("කෛ", w("ෙ", "ෙ", "ක"))
        assertEquals("ෙ", w("ෙ"))
    }

    @Test fun longVowels() {
        assertEquals("ආ", w("අ", "ා"))
        assertEquals("ඇ", w("අ", "ැ"))
        assertEquals("ඈ", w("අ", "ෑ"))
        assertEquals("ඌ", w("උ", "ෟ"))
        assertEquals("ඒ", w("එ", "්"))
        assertEquals("ඕ", w("ඔ", "්"))
    }

    @Test fun joinedLetters() {
        assertEquals("ක්‍ය", w("ක", "්‍ය"))
        assertEquals("ශ්‍රී", w("ශ", "්‍ර", "ී"))
        // ෙ ක ්‍ය : the kombuva goes after the joined letter.
        assertEquals("ක්‍යෙ", w("ෙ", "ක", "්‍ය"))
        assertEquals("ප්‍රේ", w("ෙ", "ප", "්‍ර", "්"))
    }

    @Test fun halAfterConsonant() {
        assertEquals("ක්", w("ක", "්"))
        assertEquals("අම්මා", w("අ", "ම", "්", "ම", "ා"))
    }
}
