package lk.sihela.keyboard.dict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Runs against the real bundled assets/emoji_keywords.tsv. */
class EmojiKeywordsTest {
    companion object {
        private val k by lazy { File("src/main/assets/emoji_keywords.tsv").bufferedReader(Charsets.UTF_8).use { EmojiKeywords.read(it) } }
    }

    @Test fun loadsMostEmoji() = assertTrue(k.size.toString(), k.size > 1400)

    @Test fun suggestionsForEnglishWords() {
        assertEquals("✨", k.forWord("sparkles").first())
        assertEquals("❤️", k.forWord("love").first())
        assertEquals("❤️", k.forWord("Love").first())
    }

    @Test fun suggestionsForSinhalaAndSinglish() {
        assertEquals("❤️", k.forWord("ආදරෙයි").first())
        assertEquals("😂", k.forWord("hinawa").first())
        assertEquals("😂", k.forWord("හිනා").first())
    }

    @Test fun noSuggestionForOrdinaryWords() {
        assertTrue(k.forWord("the").isEmpty())
        assertTrue(k.forWord("a").isEmpty())
    }

    @Test fun searchByPrefixAndSeveralWords() {
        assertTrue(k.search("spark").toString(), "✨" in k.search("spark").take(5))
        assertTrue("😂" in k.search("hina").take(3))
        assertTrue("❤️" in k.search("red heart").take(3))
        assertTrue(k.search("zzzz").isEmpty())
    }
}
