package lk.sihela.keyboard.dict

import java.io.BufferedReader

/**
 * Words for emoji (assets/emoji_keywords.tsv, from tools/build_emoji_keywords.py): English names
 * and keywords from Unicode CLDR, plus hand-written Sinhala and Singlish words (හිනා / hinawa → 😂).
 * Used for emoji search in the emoji panel and for emoji suggestions while typing.
 */
class EmojiKeywords private constructor(private val all: List<Entry>) {
    private class Entry(val emoji: String, val order: Int, val name: String, val words: List<String>, val curated: List<String>)

    private val byWord: Map<String, List<Entry>> = HashMap<String, MutableList<Entry>>().apply {
        for (e in all) for (w in (e.words + e.curated + e.name).toSet()) getOrPut(w) { ArrayList() } += e
    }

    val size: Int get() = all.size

    /**
     * Emoji for a typed word (love → ❤️, ආදරෙයි → ❤️), best first: a hand-picked word first, then an
     * emoji named exactly that, then the rest in chart order. Whole words only.
     */
    fun forWord(word: String, limit: Int = 2): List<String> {
        val w = word.trim().lowercase()
        if (w.length < 2) return emptyList()
        val hits = byWord[w] ?: return emptyList()
        return hits.sortedWith(
            compareByDescending<Entry> { w in it.curated }.thenByDescending { it.name == w }.thenBy { it.order }
        ).map { it.emoji }.take(limit)
    }

    /**
     * Emoji search: every word of [query] must start a word of the emoji's name, a keyword or a
     * hand-written word. Exact and hand-written matches rank first.
     */
    fun search(query: String, limit: Int = 40): List<String> {
        val parts = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return emptyList()
        val scored = ArrayList<Pair<Entry, Int>>()
        for (e in all) {
            var score = 0
            var all = true
            for (p in parts) {
                val s = scoreOf(e, p)
                if (s == 0) { all = false; break }
                score += s
            }
            if (all) scored += e to score
        }
        return scored.sortedWith(compareByDescending<Pair<Entry, Int>> { it.second }.thenBy { it.first.name.length }.thenBy { it.first.order })
            .map { it.first.emoji }.take(limit)
    }

    private fun scoreOf(e: Entry, p: String): Int = when {
        p in e.curated -> 6
        e.name == p -> 6
        p in e.words -> 4
        e.curated.any { it.startsWith(p) } -> 3
        e.name.split(' ').any { it.startsWith(p) } -> 2
        e.words.any { kw -> kw.split(' ').any { it.startsWith(p) } } -> 1
        else -> 0
    }

    companion object {
        /** Reads "emoji<TAB>name|keyword...<TAB>curated|..." lines. */
        fun read(reader: BufferedReader): EmojiKeywords {
            val out = ArrayList<Entry>(2048)
            reader.forEachLine { raw ->
                // A checkout with Windows line endings must not glue \r to the last word.
                val cols = raw.trimEnd('\r').split('\t')
                if (cols.size < 2 || cols[0].isEmpty()) return@forEachLine
                fun words(s: String?) = s.orEmpty().split('|').filter { w -> w.any { it.isLetter() } }
                val cldr = words(cols[1])
                out += Entry(cols[0], out.size, cldr.firstOrNull().orEmpty(), cldr, words(cols.getOrNull(2)))
            }
            return EmojiKeywords(out)
        }

        val EMPTY = EmojiKeywords(emptyList())
    }
}
