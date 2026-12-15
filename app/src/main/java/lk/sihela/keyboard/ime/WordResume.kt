package lk.sihela.keyboard.ime

import lk.sihela.keyboard.translit.Romanise
import lk.sihela.keyboard.translit.Singlish

/**
 * Typing on right after a word already in the text (backspaced into it, the cursor put at its end,
 * or the app ended our word): that word is picked up again as the word being typed, so the
 * suggestions, autocorrect and Singlish carry on from all of it rather than from the new letters.
 *
 * Only a whole word ending at the cursor qualifies: a space or an opening bracket or quote (or the
 * start of the text) before it, and no letter right after the cursor. Sinhala needs the Singlish
 * that types exactly that word; anything else starts a new word as before.
 */
object WordResume {
    /** Longer runs are not words (a code, a link): leave them alone. */
    const val MAX = 32
    private const val OPENERS = "(\"“‘[{«-"

    class Found(val word: String, val latin: String)

    fun isWordChar(c: Char) = c.isLetter() || c in '඀'..'෿' || c == '‍'

    /**
     * The word to carry on with, from [before] the cursor (at least [MAX] + 1 characters when the
     * text has them) and the character [after] it. [sinhala]: the keyboard types Singlish, so only
     * a Sinhala word qualifies; otherwise only an English one. [remembered]: the Singlish recently
     * typed for a Sinhala word, if known.
     */
    fun find(before: String, after: Char?, sinhala: Boolean, remembered: (String) -> String?): Found? {
        if (after != null && isWordChar(after)) return null
        var start = before.length
        while (start > 0 && isWordChar(before[start - 1])) start--
        val word = before.substring(start)
        if (word.isEmpty() || word.length > MAX) return null
        val prev = before.getOrNull(start - 1)
        if (prev != null && !prev.isWhitespace() && prev !in OPENERS) return null
        val isSinhala = word.any { it in '඀'..'෿' }
        if (isSinhala != sinhala) return null
        val latin = if (isSinhala) latinFor(word, remembered) ?: return null
        else word.takeIf { w -> w.all { it in 'a'..'z' || it in 'A'..'Z' } } ?: return null
        return Found(word, latin)
    }

    /** Singlish that types exactly [word]: what was typed for it, or a spelling worked out from it. */
    fun latinFor(word: String, remembered: (String) -> String?): String? =
        remembered(word)?.takeIf { Singlish.toSinhala(it) == word }
            ?: Romanise.toLatin(word, 8).firstOrNull { Singlish.toSinhala(it) == word }
}
