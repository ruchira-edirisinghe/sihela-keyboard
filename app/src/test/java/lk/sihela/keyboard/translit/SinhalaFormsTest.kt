package lk.sihela.keyboard.translit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SinhalaFormsTest {
    @Test fun vowelFormsOfKa() {
        val forms = SinhalaForms.of('ක').map { it.text }
        assertEquals(listOf("ක", "කා", "කැ", "කෑ", "කි", "කී", "කු", "කූ", "කෙ", "කේ", "කො", "කෝ", "ක්", "කං"), forms.take(14))
        assertTrue("ක්‍ය" in forms)
        assertTrue("ක්‍ර" in forms)
        assertTrue("ක්‍ෂ" in forms)
    }

    @Test fun shriOnSha() {
        assertTrue("ශ්‍රී" in SinhalaForms.of('ශ').map { it.text })
    }

    @Test fun noJoinerOnRaOrYa() {
        assertTrue(SinhalaForms.of('ර').none { it.text.endsWith("‍ර") || it.text.endsWith("‍ය") })
        assertTrue(SinhalaForms.of('ය').none { it.text.endsWith("‍ය") })
    }

    /** Every form's Singlish types exactly that form, so picking one can continue a word. */
    @Test fun singlishTypesTheForm() {
        for (c in 'ක'..'ෆ') {
            for (f in SinhalaForms.of(c)) {
                val latin = f.latin ?: continue
                assertEquals("$c: $latin", f.text, Singlish.toSinhala(latin))
            }
        }
    }

    @Test fun notAConsonant() {
        assertTrue(SinhalaForms.of('අ').isEmpty())
    }
}
