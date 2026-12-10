package lk.sihela.keyboard.translit

/**
 * A loose "sound key" shared by Sinhala words and typed Singlish, used to find suggestions.
 *
 * Singlish is ambiguous: `t` could mean ට or ත, `n` could mean න or ණ, `s` could mean ස/ශ/ෂ,
 * long and short vowels are often typed the same. Both sides are reduced to the same key, so
 * typing `lankawa` finds ලංකාව and `sinhala` finds සිංහල even though the exact Singlish
 * would be `laxkaava` and `sixhala`.
 */
object Fuzzy {
    private const val HAL = '්'

    private val consonantKey: Map<Char, String> = buildMap {
        fun m(chars: String, key: String) = chars.forEach { put(it, key) }
        m("කඛ", "k"); m("ගඝ", "g"); m("ඟ", "ng"); m("චඡ", "c"); m("ජඣ", "j"); m("ඦ", "nj")
        m("ටඨතථ", "t"); m("ඩඪදධ", "d"); m("ඬඳ", "nd"); m("ණනඤඥ", "n")
        m("පඵ", "p"); m("බභ", "b"); m("ඹ", "mb"); m("ම", "m"); m("ය", "y"); m("ර", "r")
        m("ලළ", "l"); m("ව", "v"); m("ශෂස", "s"); m("හ", "h"); m("ෆ", "f")
    }

    private val independentVowelKey: Map<Char, String> = buildMap {
        fun m(chars: String, key: String) = chars.forEach { put(it, key) }
        m("අආඇඈ", "a"); m("ඉඊ", "i"); m("උඌ", "u"); m("එඒ", "e"); m("ඔඕඖ", "o"); m("ඍඎ", "ru")
        // ඓ / ෛ sound like -ayi, so "vaidya" finds වෛද්‍ය too and "karai" (typed out of habit) still finds කරයි.
        m("ඓ", "ayi")
    }

    private val vowelSignKey: Map<Char, String> = buildMap {
        fun m(chars: String, key: String) = chars.forEach { put(it, key) }
        m("ාැෑ", "a"); m("ිී", "i"); m("ුූ", "u"); m("ෙේ", "e"); m("ෛ", "ayi"); m("ොෝෞ", "o"); m("ෘෲ", "ru")
    }

    /** Key for a Sinhala word, e.g. "කොහොමද" → "kohomada". */
    fun ofSinhala(word: String): String {
        val sb = StringBuilder(word.length * 2)
        var i = 0
        while (i < word.length) {
            val ch = word[i]
            val cons = consonantKey[ch]
            when {
                cons != null -> {
                    sb.append(cons)
                    val next = word.getOrNull(i + 1)
                    val hasVowelSign = next != null && (next == HAL || vowelSignKey.containsKey(next))
                    if (!hasVowelSign) sb.append('a') // inherent vowel
                }
                vowelSignKey.containsKey(ch) -> sb.append(vowelSignKey[ch])
                independentVowelKey.containsKey(ch) -> sb.append(independentVowelKey[ch])
                ch == 'ං' -> sb.append('n')
                ch == 'ඃ' -> sb.append('h')
                ch == HAL || ch == '‍' -> Unit
                else -> sb.append(ch.lowercaseChar())
            }
            i++
        }
        return collapseVowels(sb)
    }

    private val latinRules: List<Pair<String, String>> = listOf(
        "nndh" to "nd", "nnd" to "nd", "nng" to "ng", "mmb" to "mb",
        "zdh" to "nd", "zd" to "nd", "zg" to "ng", "zb" to "mb", "zj" to "nj",
        "thh" to "t", "dhh" to "d", "chh" to "c", "jh" to "j",
        "th" to "t", "dh" to "d", "sh" to "s", "ch" to "c", "kh" to "k", "gh" to "g",
        "ph" to "p", "bh" to "b",
        "aa" to "a", "ae" to "a", "ii" to "i", "ie" to "i", "uu" to "u", "oo" to "o",
        "oe" to "o", "ea" to "e", "ei" to "e", "ai" to "ayi", "au" to "o",
        "w" to "v", "x" to "n", "q" to "j",
    ).sortedByDescending { it.first.length }

    /**
     * Keys for typed Singlish. "ee" is typed for both ඊ and ඒ, so it yields two keys;
     * everything else yields one. At most four keys are returned.
     */
    fun ofLatin(latin: String): List<String> {
        val s = latin.lowercase()
        var variants = listOf(StringBuilder())
        var i = 0
        while (i < s.length) {
            if (s.startsWith("ee", i)) {
                variants = if (variants.size >= 4) {
                    variants.onEach { it.append('i') }
                } else {
                    variants.flatMap { listOf(StringBuilder(it).append('i'), StringBuilder(it).append('e')) }
                }
                i += 2
                continue
            }
            val rule = latinRules.firstOrNull { s.startsWith(it.first, i) }
            if (rule != null) {
                variants.forEach { it.append(rule.second) }
                i += rule.first.length
            } else {
                variants.forEach { it.append(s[i]) }
                i++
            }
        }
        return variants.map { collapseVowels(it) }.distinct()
    }

    private fun collapseVowels(sb: CharSequence): String {
        val out = StringBuilder(sb.length)
        for (c in sb) {
            if (c in "aeiou" && out.isNotEmpty() && out.last() == c) continue
            out.append(c)
        }
        return out.toString()
    }
}
