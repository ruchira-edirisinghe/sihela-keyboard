package lk.sihela.keyboard.translit

import lk.sihela.keyboard.dict.Shorthand
import lk.sihela.keyboard.dict.WordList

/**
 * Converts whole messages: Singlish (or chat shorthand) to Sinhala, and Sinhala to Singlish.
 *
 * To Sinhala, each Latin word becomes, in order: its shorthand word (mn → මං), the exact Singlish
 * conversion when that is a known word, the most common word that sounds the same (kohomada →
 * කොහොමද), the word itself when it is a common English word (ok, bus), or else the exact
 * conversion. Web and email addresses, numbers, emoji and Sinhala already there are kept.
 *
 * Pure Kotlin, unit tested on the JVM.
 */
class Converter(private val sinhala: WordList, private val english: WordList) {

    fun toSinhala(text: String): String = mapTokens(text) { token ->
        if (keep(token)) token else LATIN_RUN.replace(token) { m -> word(m.value) }
    }

    /** One Latin word in Sinhala. */
    fun word(latin: String): String {
        Shorthand.lookup(latin)?.let { return it }
        val literal = Singlish.toSinhala(latin)
        if (sinhala.contains(literal)) return literal
        var best: WordList.Hit? = null
        for (key in Fuzzy.ofLatin(latin)) {
            for (hit in sinhala.exactMatches(key, 3)) if (best == null || hit.weight > best.weight) best = hit
        }
        best?.takeIf { it.weight >= MIN_WEIGHT }?.let { return it.word }
        if (english.weightOf(latin.lowercase()) >= COMMON_ENGLISH) return latin
        return literal
    }

    companion object {
        private const val MIN_WEIGHT = 60
        private const val COMMON_ENGLISH = 50_000
        private val LATIN_RUN = Regex("[A-Za-z]+")
        private val SINHALA_RUN = Regex("[඀-෿‍]+")

        /** Sinhala words in the Singlish someone would type for them (machine-readable, lower case). */
        fun toSinglish(text: String): String = SINHALA_RUN.replace(text) { m ->
            Romanise.toLatin(m.value, 1).firstOrNull() ?: m.value
        }

        /** Addresses, handles and codes stay as typed. */
        private fun keep(token: String): Boolean =
            '@' in token || "://" in token || token.startsWith("www.") || token.startsWith("#") ||
                (token.any { it.isDigit() } && token.any { it.isLetter() })

        /** Applies [f] to each run of non-space characters, keeping the spaces and new lines. */
        private fun mapTokens(text: String, f: (String) -> String): String {
            val out = StringBuilder(text.length * 2)
            var i = 0
            while (i < text.length) {
                if (text[i].isWhitespace()) { out.append(text[i]); i++; continue }
                var j = i
                while (j < text.length && !text[j].isWhitespace()) j++
                out.append(f(text.substring(i, j)))
                i = j
            }
            return out.toString()
        }
    }
}
