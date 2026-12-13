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

    @Test fun aWordIsSavedOnlyOnceTypedTwice() {
        val u = UserWords(null)
        u.learn("කොහොමඩ")
        assertFalse(u.saved("කොහොමඩ"))
        assertTrue(u.savedWords().isEmpty())
        u.learn("කොහොමඩ")
        assertTrue(u.saved("කොහොමඩ"))
        assertEquals(mapOf("කොහොමඩ" to 2), u.savedWords())
    }

    @Test fun addRenameAndForgetByHand() {
        val u = UserWords(null)
        assertTrue(u.add("machan"))
        assertTrue(u.saved("machan"))
        assertFalse(u.add("two words"))
        assertFalse(u.add("x"))
        repeat(5) { u.learn("bn") }
        assertTrue(u.rename("bn", "bro"))
        assertEquals(0, u.count("bn"))
        assertEquals(5, u.count("bro"))
        u.forget("bro")
        assertFalse(u.saved("bro"))
    }

    @Test fun backupsCantPlantBrokenWords() {
        val dir = createTempDir()
        val file = java.io.File(dir, "w.tsv")
        val u = UserWords(file)
        u.mergeFrom(mapOf("a\tb" to 3, "line\nbreak" to 3, "ok" to Int.MAX_VALUE))
        assertEquals(0, u.count("a\tb"))
        assertEquals(0, u.count("line\nbreak"))
        assertEquals(UserWords.MAX_COUNT, u.count("ok"))
        u.learn("ok")
        assertEquals(UserWords.MAX_COUNT, u.count("ok")) // no overflow
        u.save()
        assertEquals(listOf("ok\t${UserWords.MAX_COUNT}"), file.readLines())
        assertEquals(UserWords.MAX_COUNT, UserWords(file).count("ok"))
        dir.deleteRecursively()
    }
}
