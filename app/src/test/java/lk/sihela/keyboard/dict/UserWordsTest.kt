package lk.sihela.keyboard.dict

import org.junit.Assert.assertEquals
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
}
