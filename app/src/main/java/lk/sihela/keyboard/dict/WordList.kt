package lk.sihela.keyboard.dict

import java.io.BufferedReader

/**
 * A frequency word list indexed by a lookup key (the word itself for English, the
 * [lk.sihela.keyboard.translit.Fuzzy] sound key for Sinhala), searchable by key prefix.
 */
class WordList private constructor(
    private val keys: Array<String>,
    private val words: Array<String>,
    private val weights: IntArray,
) {
    private val weightByWord: HashMap<String, Int> = HashMap<String, Int>(words.size * 2).apply {
        words.forEachIndexed { i, w -> put(w, weights[i]) }
    }

    val size: Int get() = words.size

    class Hit(val word: String, val key: String, val weight: Int)

    fun weightOf(word: String): Int = weightByWord[word] ?: 0
    fun contains(word: String): Boolean = weightByWord.containsKey(word)

    /** The [n] most common words with their weights, most common first. */
    fun top(n: Int): List<Pair<String, Int>> =
        words.indices.sortedByDescending { weights[it] }.take(n).map { words[it] to weights[it] }

    /**
     * Words whose key starts with [prefix], highest weight first. Scans at most [maxScan]
     * entries of the matching range so short prefixes stay fast.
     */
    fun prefixMatches(prefix: String, limit: Int, maxScan: Int = 20000): List<Hit> {
        if (prefix.isEmpty()) return emptyList()
        val best = ArrayList<Hit>(limit + 1)
        var i = lowerBound(prefix)
        var scanned = 0
        while (i < keys.size && scanned < maxScan && keys[i].startsWith(prefix)) {
            val w = weights[i]
            if (best.size < limit || w > best.last().weight) {
                val hit = Hit(words[i], keys[i], w)
                val pos = best.indexOfFirst { it.weight < w }.let { if (it < 0) best.size else it }
                best.add(pos, hit)
                if (best.size > limit) best.removeAt(best.size - 1)
            }
            i++
            scanned++
        }
        return best
    }

    /** Exact-key matches (words sharing the key), highest weight first. */
    fun exactMatches(key: String, limit: Int): List<Hit> {
        val out = ArrayList<Hit>(limit)
        var i = lowerBound(key)
        // Entries are sorted by key, then by weight descending, so exact matches come first.
        while (i < keys.size && keys[i] == key && out.size < limit) {
            out += Hit(words[i], keys[i], weights[i])
            i++
        }
        return out
    }

    private fun lowerBound(key: String): Int {
        var lo = 0
        var hi = keys.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (keys[mid] < key) lo = mid + 1 else hi = mid
        }
        return lo
    }

    companion object {
        /** Reads "word<TAB>weight" lines. */
        fun read(reader: BufferedReader, keyOf: (String) -> String): WordList {
            val entries = ArrayList<Triple<String, String, Int>>(65536)
            reader.forEachLine { line ->
                val tab = line.indexOf('\t')
                if (tab <= 0) return@forEachLine
                val word = line.substring(0, tab)
                val weight = line.substring(tab + 1).trim().toIntOrNull() ?: return@forEachLine
                entries += Triple(keyOf(word), word, weight)
            }
            return of(entries)
        }

        fun of(entries: List<Triple<String, String, Int>>): WordList {
            val sorted = entries.sortedWith(compareBy<Triple<String, String, Int>> { it.first }.thenByDescending { it.third })
            return WordList(
                Array(sorted.size) { sorted[it].first },
                Array(sorted.size) { sorted[it].second },
                IntArray(sorted.size) { sorted[it].third },
            )
        }

        val EMPTY = WordList(emptyArray(), emptyArray(), IntArray(0))
    }
}
