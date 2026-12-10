package lk.sihela.keyboard.dict

import java.io.BufferedReader

/**
 * Next-word prediction: the words most likely to follow a word, from a bundled table
 * (tools/build_bigrams.py) plus pairs the user has typed, which come first.
 */
class NextWords private constructor(private val table: HashMap<String, Array<String>>) {

    /** Words that often follow [prev], best first. [pairs] holds the user's own "prev next" pairs. */
    fun after(prev: String, pairs: UserWords?, limit: Int = 4): List<String> {
        val out = ArrayList<String>(limit)
        if (pairs != null) {
            val prefix = "$prev "
            pairs.snapshot().entries
                .filter { it.key.startsWith(prefix) && it.value >= 2 }
                .sortedByDescending { it.value }
                .forEach { e -> val w = e.key.substring(prefix.length); if (w.isNotEmpty() && w !in out) out += w }
        }
        table[prev]?.forEach { if (it !in out) out += it }
        return out.take(limit)
    }

    companion object {
        /** Reads "prev<TAB>next1<TAB>next2..." lines. */
        fun read(reader: BufferedReader): NextWords {
            val map = HashMap<String, Array<String>>(16384)
            reader.forEachLine { line ->
                val parts = line.split('\t')
                if (parts.size >= 2) map[parts[0]] = parts.subList(1, parts.size).toTypedArray()
            }
            return NextWords(map)
        }

        val EMPTY = NextWords(HashMap())
    }
}
