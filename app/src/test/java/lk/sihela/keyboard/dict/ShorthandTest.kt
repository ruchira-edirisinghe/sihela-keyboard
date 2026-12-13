package lk.sihela.keyboard.dict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShorthandTest {
    @Test fun commonShorthand() {
        assertEquals("මං", Shorthand.lookup("mn"))
        assertEquals("එකක්", Shorthand.lookup("ekk"))
        assertEquals("දැන්", Shorthand.lookup("dn"))
        assertEquals("කරන්න", Shorthand.lookup("krnna"))
        assertEquals("මං", Shorthand.lookup("Mn"))
    }

    @Test fun notShorthand() {
        assertNull(Shorthand.lookup("m"))
        assertNull(Shorthand.lookup("hello"))
    }

    @Test fun everyWordIsSinhala() {
        for ((k, v) in Shorthand.WORDS) {
            assertEquals(k, k.lowercase())
            assert(v.all { it in '඀'..'෿' || it == '‍' }) { "$k → $v" }
        }
    }
}
