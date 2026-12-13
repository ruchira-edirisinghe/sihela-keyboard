package lk.sihela.keyboard.translit

/**
 * A consonant's vowel forms and joined letters, for its long-press pop-up: ක කා කැ කෑ කි කී කු කූ
 * කෙ කේ කො කෝ ක් කං, then yansaya (ක්‍ය) and rakaransaya (ක්‍ර), and ශ්‍රී on ශ and ක්‍ෂ on ක.
 * Each form comes with the Singlish that types it, so picking one continues the word being typed.
 */
object SinhalaForms {
    class Form(val text: String, val latin: String?)

    private val SIGNS = listOf(
        "" to "a", "ා" to "aa", "ැ" to "A", "ෑ" to "Aa", "ි" to "i", "ී" to "ii", "ු" to "u", "ූ" to "uu",
        "ෙ" to "e", "ේ" to "ee", "ො" to "o", "ෝ" to "oo", "්" to "", "ං" to "ax",
    )

    /** The Singlish for consonant [c] on its own (k for ක), or null when it has none. */
    private fun latinOf(c: Char): String? = Singlish.consonants.entries.firstOrNull { it.value == c }?.key

    fun of(c: Char): List<Form> {
        if (!isConsonant(c)) return emptyList()
        val key = latinOf(c)
        val out = ArrayList<Form>(18)
        for ((sign, v) in SIGNS) out += Form("$c$sign", key?.let { it + v })
        val zwj = Singlish.ZWJ
        val hal = Singlish.HAL
        if (c != 'ය' && c != 'ර') out += Form("$c$hal${zwj}ය", key?.let { it + "ya" })
        if (c != 'ර') out += Form("$c$hal${zwj}ර", key?.let { it + "ra" })
        if (c == 'ශ') out += Form("ශ$hal${zwj}රී", "shrii")
        if (c == 'ක') out += Form("ක$hal${zwj}ෂ", null)
        return out
    }

    fun isConsonant(c: Char): Boolean = c in 'ක'..'ෆ'
}
