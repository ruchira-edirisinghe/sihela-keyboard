package lk.sihela.keyboard.translit

/**
 * Converts Singlish (romanised Sinhala) into Sinhala Unicode, Helakuru-style.
 *
 * The scheme is the common phonetic one: `ka` → ක, `kaa` → කා, `k` → ක්, `t` → ට and `th` → ත,
 * `d` → ඩ and `dh` → ද, a second h for the aspirated letter (`thh` → ථ, `dhh` → ධ), capitals for the
 * "heavier" letters (`T` → ඨ, `D` → ඪ, `N` → ණ, `L` → ළ, `Sh` → ෂ ...), `ee` → ේ (`adee` → අඩේ),
 * `ii` → ී, `yi` → යි (`karayi` → කරයි), `ai` → ෛ (`karai` → කරෛ) and `Ai` → ඇයි.
 * Yansaya (ක්‍ය) and rakaransaya (ක්‍ර) are added automatically when `y` or `r` follows a consonant.
 *
 * Pure Kotlin (no Android types) so it is unit tested on the JVM. To change how a key sequence
 * converts, edit the tables below; the in-app Singlish guide is generated from them.
 */
object Singlish {
    const val HAL = '්'   // ් (al-lakuna / virama)
    const val ZWJ = '‍'   // zero-width joiner, used for yansaya / rakaransaya

    class Vowel(val independent: String, val sign: String)

    /** Vowels: independent form (word start / after a vowel) and sign form (after a consonant). */
    val vowels: Map<String, Vowel> = linkedMapOf<String, Vowel>().apply {
        fun v(keys: List<String>, ind: String, sign: String) = keys.forEach { put(it, Vowel(ind, sign)) }
        v(listOf("a"), "අ", "")
        v(listOf("aa"), "ආ", "ා")
        v(listOf("A"), "ඇ", "ැ")
        v(listOf("Aa", "AA", "ae"), "ඈ", "ෑ")
        v(listOf("i"), "ඉ", "ි")
        v(listOf("ii", "ie"), "ඊ", "ී")
        v(listOf("u"), "උ", "ු")
        v(listOf("uu"), "ඌ", "ූ")
        v(listOf("e"), "එ", "ෙ")
        // "ee" is ේ, as in nee (නේ), mee (මේ) and eeka (ඒක). The long i is "ii".
        v(listOf("ee", "ea", "ei", "E"), "ඒ", "ේ")
        // "ai" is ෛ (karai → කරෛ, vaidhya → වෛද්‍ය). The everyday -යි ending is "yi", which needs no
        // rule: karayi → කරයි, lassanayi → ලස්සනයි, ayiyaa → අයියා.
        v(listOf("ai"), "ඓ", "ෛ")
        // "Ai" is ඇ with -යි: Ai → ඇයි (why), kAi → කැයි.
        v(listOf("Ai", "AI"), "ඇයි", "ැයි")
        v(listOf("o"), "ඔ", "ො")
        v(listOf("oo", "oe", "O"), "ඕ", "ෝ")
        v(listOf("au"), "ඖ", "ෞ")
        v(listOf("Ru"), "ඍ", "ෘ")
        v(listOf("Ruu"), "ඎ", "ෲ")
    }

    /** Consonants. Longer keys win over shorter ones (greedy longest match). */
    val consonants: Map<String, Char> = linkedMapOf(
        // prenasalised letters
        "nndh" to 'ඳ', "nnd" to 'ඬ', "nng" to 'ඟ', "mmb" to 'ඹ',
        "zdh" to 'ඳ', "zd" to 'ඬ', "zg" to 'ඟ', "zb" to 'ඹ', "zj" to 'ඦ',
        // aspirated: a second h (or a capital) gives the aspirated letter
        "thh" to 'ථ', "dhh" to 'ධ', "chh" to 'ඡ', "jh" to 'ඣ',
        "Th" to 'ථ', "Dh" to 'ධ', "Ch" to 'ඡ', "Sh" to 'ෂ', "GN" to 'ඥ', "KN" to 'ඤ',
        "kh" to 'ඛ', "gh" to 'ඝ', "ph" to 'ඵ', "bh" to 'භ', "sh" to 'ශ',
        "th" to 'ත', "dh" to 'ද', "ch" to 'ච',
        // single letters
        "k" to 'ක', "g" to 'ග', "c" to 'ච', "j" to 'ජ', "t" to 'ට', "d" to 'ඩ', "n" to 'න',
        "p" to 'ප', "b" to 'බ', "m" to 'ම', "y" to 'ය', "r" to 'ර', "l" to 'ල', "v" to 'ව',
        "w" to 'ව', "s" to 'ස', "h" to 'හ', "f" to 'ෆ', "q" to 'ඣ',
        // capitals
        "N" to 'ණ', "L" to 'ළ', "K" to 'ඛ', "G" to 'ඝ', "T" to 'ඨ', "D" to 'ඪ', "P" to 'ඵ',
        "B" to 'ඹ', "C" to 'ඡ', "J" to 'ඣ', "S" to 'ෂ',
    )

    /** Signs that follow a syllable: anusvara (ං) and visarga (ඃ). */
    val specials: Map<String, Char> = linkedMapOf("x" to 'ං', "H" to 'ඃ')

    private val maxKey: Int = (vowels.keys + consonants.keys + specials.keys).maxOf { it.length }

    private sealed interface Token {
        data class V(val v: Vowel) : Token
        data class C(val c: Char) : Token
        data class S(val c: Char) : Token
    }

    private fun lookup(key: String): Token? =
        vowels[key]?.let { Token.V(it) }
            ?: consonants[key]?.let { Token.C(it) }
            ?: specials[key]?.let { Token.S(it) }

    /** Transliterates [latin] to Sinhala. Characters with no mapping (digits, symbols) pass through. */
    fun toSinhala(latin: CharSequence): String {
        val s = latin.toString()
        val out = StringBuilder(s.length + 4)
        var pending = false // out ends with consonant + HAL, which a following vowel replaces
        var i = 0
        while (i < s.length) {
            var token: Token? = null
            var used = 0
            for (len in minOf(maxKey, s.length - i) downTo 1) {
                token = lookup(s.substring(i, i + len))
                if (token != null) { used = len; break }
            }
            if (token == null) {
                // Unknown capital such as "I" or "U": fall back to the lowercase letter.
                val lower = s[i].lowercaseChar()
                if (lower != s[i]) {
                    token = lookup(lower.toString())
                    used = 1
                }
            }
            when (token) {
                is Token.V -> {
                    if (pending) {
                        out.setLength(out.length - 1) // drop HAL
                        out.append(token.v.sign)
                    } else {
                        out.append(token.v.independent)
                    }
                    pending = false
                }
                is Token.C -> {
                    // ksh is ක්ෂ (pakshaya → පක්ෂය), not ක්ශ.
                    val c = if (pending && token.c == 'ශ' && out[out.length - 2] == 'ක') 'ෂ' else token.c
                    if (pending && needsJoiner(out[out.length - 2], c)) out.append(ZWJ)
                    out.append(c).append(HAL)
                    pending = true
                }
                is Token.S -> {
                    val last = out.lastOrNull()
                    when {
                        pending -> { out.setLength(out.length - 1); out.append(token.c) }
                        // ං and ඃ need a letter before them.
                        last != null && last in '\u0D80'..'\u0DFF' -> out.append(token.c)
                        // "H" at the start of a word (shift or caps lock on) means හ.
                        token.c == 'ඃ' -> { out.append('හ').append(HAL); pending = true; i += used; continue }
                        else -> out.append(s[i])
                    }
                    pending = false
                }
                null -> {
                    out.append(s[i])
                    used = 1
                    pending = false
                }
            }
            i += used
        }
        return out.toString()
    }

    /** Yansaya after any consonant except ය / ර; rakaransaya after any consonant except ර. */
    private fun needsJoiner(prev: Char, next: Char): Boolean = when (next) {
        'ය' -> prev != 'ය' && prev != 'ර'
        'ර' -> prev != 'ර'
        else -> false
    }

    /** The Sinhala hint shown on a key for a single typed letter, e.g. "k" → "ක". */
    fun hintFor(letter: String): String? =
        consonants[letter]?.toString()
            ?: vowels[letter]?.independent
            ?: specials[letter]?.toString()

    /** Rows for the in-app guide: (keys typed, result). */
    fun guide(): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<String, String>>()
        vowels.entries.groupBy { it.value.independent }.forEach { (ind, list) ->
            val sign = list.first().value.sign
            rows += list.joinToString(" / ") { it.key } to (if (sign.isEmpty()) ind else "$ind  ක$sign")
        }
        consonants.entries.groupBy { it.value }.forEach { (c, list) ->
            rows += list.joinToString(" / ") { it.key } to c.toString()
        }
        specials.forEach { (k, c) -> rows += k to "ක$c" }
        rows += "kya / kra" to "ක්‍ය  ක්‍ර"
        rows += "ksha" to "ක්ෂ"
        return rows
    }
}
