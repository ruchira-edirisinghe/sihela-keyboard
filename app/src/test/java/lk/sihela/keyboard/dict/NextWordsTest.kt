package lk.sihela.keyboard.dict

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class NextWordsTest {
    private val table = NextWords.read("how\tto\tmuch\tthe\nthank\tyou\n".reader().buffered())

    @Test fun bundledTableInOrder() {
        assertEquals(listOf("to", "much", "the"), table.after("how", null))
        assertEquals(emptyList<String>(), table.after("zebra", null))
    }

    @Test fun userPairsComeFirstOnceTypedTwice() {
        val pairs = UserWords(null, maxLength = 80)
        pairs.learn("how are")
        assertEquals("one use is not enough", listOf("to", "much", "the"), table.after("how", pairs))
        pairs.learn("how are")
        assertEquals(listOf("are", "to", "much"), table.after("how", pairs, limit = 3))
    }

    @Test fun bundledAssetsLoad() {
        val file = listOf("src/main/assets/en_next.tsv", "app/src/main/assets/en_next.tsv").map(::File).first { it.exists() }
        val en = file.bufferedReader().use { NextWords.read(it) }
        assertEquals("you", en.after("thank", null).first())
    }
}
