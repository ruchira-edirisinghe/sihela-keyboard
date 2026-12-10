package lk.sihela.keyboard.dict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserWordsTest {
    @Test fun mergeKeepsTheHigherCount() {
        val u = UserWords(null)
        repeat(3) { u.learn("machan") }
        u.mergeFrom(mapOf("machan" to 2, "kohomada" to 5, "" to 9, "x".repeat(60) to 4, "zero" to 0))
        assertEquals(3, u.count("machan"))
        assertEquals(5, u.count("kohomada"))
        assertEquals(0, u.count(""))
        assertEquals(0, u.count("x".repeat(60)))
        assertEquals(0, u.count("zero"))
    }

    @Test fun forgetMatchingDropsThePairsAWordIsIn() {
        val pairs = UserWords(null, maxLength = 80)
        pairs.learn("mama kohomada")
        pairs.learn("kohomada oya")
        pairs.learn("oya kohomada2")
        assertTrue(pairs.forgetMatching { it.endsWith(" kohomada") || it.startsWith("kohomada ") })
        assertEquals(0, pairs.count("mama kohomada"))
        assertEquals(0, pairs.count("kohomada oya"))
        assertEquals(1, pairs.count("oya kohomada2"))
        assertFalse(pairs.forgetMatching { it.startsWith("nothing ") })
    }
}
