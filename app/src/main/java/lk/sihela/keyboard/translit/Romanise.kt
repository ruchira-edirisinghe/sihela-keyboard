package lk.sihela.keyboard.translit

/**
 * Sinhala back to the Singlish letters someone would type for it, in lower case, for swipe
 * typing (a swipe can't show capitals). Some letters are typed more than one way (ත as th or t,
 * ද as dh or d, ව as w or v, -යි as yi or i), so a word can have a few spellings.
 */
object Romanise {
    private val CONSONANTS: Map<Char, List<String>> = mapOf(
        'ක' to listOf("k"), 'ඛ' to listOf("kh"), 'ග' to listOf("g"), 'ඝ' to listOf("gh"),
        'ඞ' to listOf("ng"), 'ඟ' to listOf("ng"), 'ච' to listOf("ch"), 'ඡ' to listOf("ch"),
        'ජ' to listOf("j"), 'ඣ' to listOf("jh"), 'ඤ' to listOf("kn"), 'ඥ' to listOf("gn"),
        'ඦ' to listOf("nj"), 'ට' to listOf("t"), 'ඨ' to listOf("t"), 'ඩ' to listOf("d"),
        'ඪ' to listOf("d"), 'ණ' to listOf("n"), 'ඬ' to listOf("nd"), 'ත' to listOf("th", "t"),
        'ථ' to listOf("th"), 'ද' to listOf("dh", "d"), 'ධ' to listOf("dh"), 'න' to listOf("n"),
        'ඳ' to listOf("nd"), 'ප' to listOf("p"), 'ඵ' to listOf("p"), 'බ' to listOf("b"),
        'භ' to listOf("b"), 'ම' to listOf("m"), 'ඹ' to listOf("mb"), 'ය' to listOf("y"),
        'ර' to listOf("r"), 'ල' to listOf("l"), 'ව' to listOf("w", "v"), 'ශ' to listOf("sh"),
        'ෂ' to listOf("sh"), 'ස' to listOf("s"), 'හ' to listOf("h"), 'ළ' to listOf("l"),
        'ෆ' to listOf("f"),
    )
    private val INDEPENDENT: Map<Char, String> = mapOf(
        'අ' to "a", 'ආ' to "a", 'ඇ' to "a", 'ඈ' to "a", 'ඉ' to "i", 'ඊ' to "i", 'උ' to "u",
        'ඌ' to "u", 'එ' to "e", 'ඒ' to "e", 'ඓ' to "ai", 'ඔ' to "o", 'ඕ' to "o", 'ඖ' to "au",
        'ඍ' to "ru", 'ඎ' to "ru",
    )
    private val SIGNS: Map<Char, String> = mapOf(
        'ා' to "a", 'ැ' to "a", 'ෑ' to "a", 'ි' to "i", 'ී' to "i", 'ු' to "u", 'ූ' to "u",
        'ෙ' to "e", 'ේ' to "e", 'ෛ' to "ai", 'ො' to "o", 'ෝ' to "o", 'ෞ' to "au", 'ෘ' to "ru",
        'ෲ' to "ru", 'ෟ' to "lu",
    )
    private const val HAL = '්'
    private const val ZWJ = '\u200D'

    /** The ways to type [word], at most [limit]; empty if it has letters we don't know. */
    fun toLatin(word: String, limit: Int = 4): List<String> {
        var out = listOf("")
        fun add(options: List<String>) {
            out = if (options.size == 1) out.map { it + options[0] }
            else out.flatMap { prefix -> options.map { prefix + it } }.take(limit)
        }
        var i = 0
        while (i < word.length) {
            val c = word[i]
            val cons = CONSONANTS[c]
            when {
                cons != null -> {
                    val next = word.getOrNull(i + 1)
                    // -යි after a vowel is typed "yi" (karayi); a swipe through just "ai" counts too.
                    if (c == 'ය' && next == 'ි' && i > 0 && out.all { it.endsWith("a") }) {
                        add(listOf("yi", "i"))
                        i += 2
                        continue
                    }
                    add(cons)
                    when {
                        next == HAL -> {
                            i += 2
                            // ්‍ය / ්‍ර: the joiner and the letter come next, typed straight after.
                            if (word.getOrNull(i) == ZWJ) i++
                            continue
                        }
                        next != null && SIGNS.containsKey(next) -> { add(listOf(SIGNS.getValue(next))); i += 2; continue }
                        else -> add(listOf("a"))
                    }
                }
                INDEPENDENT.containsKey(c) -> add(listOf(INDEPENDENT.getValue(c)))
                c == 'ං' -> add(listOf("n"))
                c == 'ඃ' -> add(listOf("h"))
                c == ZWJ || c == '\u200C' -> Unit
                else -> return emptyList()
            }
            i++
        }
        return out.distinct()
    }
}
