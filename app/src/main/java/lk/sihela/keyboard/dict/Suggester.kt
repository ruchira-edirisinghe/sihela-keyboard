package lk.sihela.keyboard.dict

import lk.sihela.keyboard.translit.Fuzzy
import lk.sihela.keyboard.translit.Singlish
import kotlin.math.ln

/**
 * Produces the suggestion strip contents.
 *
 * Sinhala mode: the exact Singlish conversion comes first (that is what space commits, like
 * Helakuru), then dictionary words whose sound key matches what was typed, so `sinhala`
 * offers සිංහල even though the strict conversion is සින්හල. An English word that matches
 * exactly is offered last, for mixing English into Sinhala chats.
 *
 * English mode: the typed word, then completions by frequency.
 */
class Suggester(
    private val sinhala: WordList,
    private val english: WordList,
    private val userSi: UserWords,
    private val userEn: UserWords,
) {
    /** [boost]: words likely to come next (next-word prediction), ranked up a little. */
    fun sinhala(latin: String, limit: Int = 6, boost: Collection<String> = emptyList()): List<String> {
        if (latin.isEmpty()) return emptyList()
        val literal = Singlish.toSinhala(latin)
        val scores = HashMap<String, Double>()
        val keys = Fuzzy.ofLatin(latin)
        for (key in keys) {
            for (hit in sinhala.exactMatches(key, 8) + sinhala.prefixMatches(key, 40)) {
                val extra = hit.key.length - key.length
                val s = ln(hit.weight + 1.0) - 0.7 * extra + (if (extra == 0) 4.0 else 0.0) +
                    2.0 * ln(1.0 + userSi.count(hit.word)) + (if (hit.word in boost) 3.0 else 0.0)
                scores.merge(hit.word, s, ::maxOf)
            }
        }
        // Learned words that are not in the bundled list.
        for ((word, n) in userSi.savedWords()) {
            if (sinhala.contains(word)) continue
            val wk = Fuzzy.ofSinhala(word)
            for (key in keys) {
                if (wk.startsWith(key)) {
                    val extra = wk.length - key.length
                    val s = 6.0 + 2.0 * ln(1.0 + n) - 0.7 * extra + (if (extra == 0) 4.0 else 0.0)
                    scores.merge(word, s, ::maxOf)
                }
            }
        }
        val out = ArrayList<String>(limit + 1)
        out += literal
        scores.entries.sortedByDescending { it.value }
            .map { it.key }
            .filter { it != literal }
            .take(limit - 1)
            .forEach { out += it }
        val lower = latin.lowercase()
        if (latin.length >= 2 && english.contains(lower) && lower !in out) out += latin
        return out
    }

    /**
     * Sinhala typed in Sinhala letters (the Wijesekara layout): what was typed first, then words
     * that sound like it begins.
     */
    fun sinhalaScript(typed: String, limit: Int = 6, boost: Collection<String> = emptyList()): List<String> {
        if (typed.isEmpty()) return emptyList()
        val key = Fuzzy.ofSinhala(typed)
        val scores = HashMap<String, Double>()
        for (hit in sinhala.exactMatches(key, 8) + sinhala.prefixMatches(key, 40)) {
            if (!hit.word.startsWith(typed.take(1))) continue
            val extra = hit.key.length - key.length
            scores.merge(
                hit.word,
                ln(hit.weight + 1.0) - 0.7 * extra + (if (extra == 0) 4.0 else 0.0) +
                    2.0 * ln(1.0 + userSi.count(hit.word)) + (if (hit.word in boost) 3.0 else 0.0),
                ::maxOf,
            )
        }
        val out = ArrayList<String>(limit)
        out += typed
        scores.entries.sortedByDescending { it.value }.map { it.key }.filter { it != typed }.take(limit - 1).forEach { out += it }
        return out
    }

    fun english(typed: String, limit: Int = 5, boost: Collection<String> = emptyList()): List<String> {
        if (typed.isEmpty()) return emptyList()
        val lower = typed.lowercase()
        val capital = typed.first().isUpperCase()
        val allCaps = typed.length > 1 && typed.all { !it.isLetter() || it.isUpperCase() }
        val scores = HashMap<String, Double>()
        for (hit in english.prefixMatches(lower, 30)) {
            val extra = hit.word.length - lower.length
            scores[hit.word] = ln(hit.weight + 1.0) - 0.25 * extra + 2.0 * ln(1.0 + userEn.count(hit.word)) +
                (if (hit.word in boost) 3.0 else 0.0)
        }
        for ((word, n) in userEn.savedWords()) {
            if (!english.contains(word) && word.startsWith(lower) && word != lower) {
                scores.merge(word, 12.0 + 2.0 * ln(1.0 + n), ::maxOf)
            }
        }
        val out = ArrayList<String>(limit)
        out += typed
        scores.entries.sortedByDescending { it.value }
            .map { w ->
                when {
                    allCaps -> w.key.uppercase()
                    capital -> w.key.replaceFirstChar { it.uppercaseChar() }
                    else -> w.key
                }
            }
            .filter { it != typed }
            .take(limit - 1)
            .forEach { out += it }
        return out
    }
}
