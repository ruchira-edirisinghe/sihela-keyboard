package lk.sihela.keyboard.dict

import lk.sihela.keyboard.translit.Fuzzy
import lk.sihela.keyboard.translit.Singlish

/**
 * Picks the word space should type instead of what was typed, or null to keep it.
 *
 * English: missing apostrophes (dont → don't, im → I'm), a lone i → I, and one slip of the
 * finger (a letter missed, doubled, swapped with the next one, or a neighbouring key hit), when
 * the fixed word is far more common than what was typed.
 *
 * Sinhala: when the Singlish spelling isn't a known word but a common word sounds the same
 * (kohomada → කොහොමද).
 *
 * Words you have saved (typed twice, see [UserWords.saved]) are never changed.
 */
class AutoCorrect(
    private val sinhala: WordList,
    private val english: WordList,
    private val userSi: UserWords,
    private val userEn: UserWords,
) {
    fun english(typed: String): String? {
        if (typed.isEmpty() || typed.length > 20 || !typed.all { it.isLetter() && it.code < 128 }) return null
        val allCaps = typed.length > 1 && typed.all { it.isUpperCase() }
        // Mixed case (iPhone, McDonald) is on purpose.
        if (!allCaps && typed.drop(1).any { it.isUpperCase() }) return null
        val lower = typed.lowercase()
        if (lower == "i") return "I"
        CONTRACTIONS[lower]?.let { return withCase(it, typed, allCaps) }
        if (lower.length < 3 || userEn.saved(lower)) return null
        val typedWeight = english.weightOf(lower)
        if (typedWeight >= 5000) return null
        var best: String? = null
        var bestWeight = 0
        var bestScore = 0.0
        for ((c, likely) in edits(lower)) {
            if (c.length < 3) continue // dat is not "at"
            val w = english.weightOf(c)
            if (w * likely > bestScore) { best = c; bestWeight = w; bestScore = w * likely }
        }
        if (best == null || bestWeight < maxOf(1000, typedWeight * 50)) return null
        return withCase(best, typed, allCaps)
    }

    /** A word without its apostrophe (dont, im) with it put back, or null. */
    fun apostrophe(word: String): String? = CONTRACTIONS[word.lowercase()]

    fun sinhala(latin: String): String? {
        if (latin.length < 3 || !latin.all { it.isLetter() }) return null
        val literal = Singlish.toSinhala(latin)
        if (sinhala.contains(literal) || userSi.saved(literal)) return null
        // A common English word typed in Sinhala mode (ok, bus) is left alone.
        if (english.weightOf(latin.lowercase()) >= 50_000) return null
        var best: WordList.Hit? = null
        for (key in Fuzzy.ofLatin(latin)) {
            for (hit in sinhala.exactMatches(key, 3)) if (best == null || hit.weight > best.weight) best = hit
        }
        return best?.takeIf { it.weight >= MIN_SINHALA_WEIGHT && it.word != literal }?.word
    }

    private fun withCase(word: String, typed: String, allCaps: Boolean): String = when {
        allCaps -> word.uppercase()
        typed.first().isUpperCase() -> word.replaceFirstChar { it.uppercaseChar() }
        else -> word
    }

    companion object {
        private const val MIN_SINHALA_WEIGHT = 60

        private val CONTRACTIONS = mapOf(
            "im" to "I'm", "ive" to "I've",
            "dont" to "don't", "cant" to "can't", "wont" to "won't", "didnt" to "didn't",
            "doesnt" to "doesn't", "isnt" to "isn't", "wasnt" to "wasn't", "arent" to "aren't",
            "werent" to "weren't", "couldnt" to "couldn't", "shouldnt" to "shouldn't",
            "wouldnt" to "wouldn't", "hasnt" to "hasn't", "havent" to "haven't", "hadnt" to "hadn't",
            "youre" to "you're", "youve" to "you've", "youll" to "you'll", "theyre" to "they're",
            "theyve" to "they've", "theyll" to "they'll", "thats" to "that's", "whats" to "what's",
            "theres" to "there's", "heres" to "here's", "shes" to "she's",
            "hes" to "he's", "weve" to "we've", "itll" to "it'll", "alot" to "a lot",
        )

        private val ROWS = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        private val OFFSET = floatArrayOf(0f, 0.5f, 1.5f)

        /** Letters next to each letter on a QWERTY keyboard. */
        private val NEAR: Map<Char, String> = buildMap {
            for ((r, row) in ROWS.withIndex()) for ((i, c) in row.withIndex()) {
                val x = i + OFFSET[r]
                val near = StringBuilder()
                for ((r2, row2) in ROWS.withIndex()) {
                    if (kotlin.math.abs(r2 - r) > 1) continue
                    for ((j, d) in row2.withIndex()) {
                        if (d != c && kotlin.math.abs(j + OFFSET[r2] - x) <= 1f) near.append(d)
                    }
                }
                put(c, near.toString())
            }
        }

        /**
         * Every word one slip away (a letter missed, extra, swapped with the next, or a neighbour
         * key), with how likely that slip is: a doubled letter typed once (helo) and two letters
         * swapped (teh) are the most common.
         */
        internal fun edits(w: String): Map<String, Double> {
            val out = HashMap<String, Double>()
            fun add(c: String, likely: Double) { if (likely > (out[c] ?: 0.0)) out[c] = likely }
            // An extra first letter is rare: "nto" is more likely "not" than "to".
            for (i in w.indices) add(w.removeRange(i, i + 1), if (i == 0) 0.3 else 1.0)
            for (i in 0 until w.length - 1) {
                if (w[i] != w[i + 1]) add(w.substring(0, i) + w[i + 1] + w[i] + w.substring(i + 2), 2.0)
            }
            for (i in w.indices) NEAR[w[i]]?.forEach { add(w.substring(0, i) + it + w.substring(i + 1), 1.0) }
            for (i in 0..w.length) for (c in 'a'..'z') {
                val doubled = (i > 0 && w[i - 1] == c) || (i < w.length && w[i] == c)
                add(w.substring(0, i) + c + w.substring(i), if (doubled) 3.0 else 1.0)
            }
            out -= w
            return out
        }
    }
}
