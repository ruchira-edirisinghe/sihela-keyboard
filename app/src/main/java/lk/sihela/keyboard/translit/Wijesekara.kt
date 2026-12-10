package lk.sihela.keyboard.translit

/**
 * Builds Sinhala text from keys typed on the Wijesekara layout, the typewriter layout most
 * Sinhala typists learned.
 *
 * Keys are typed in the order the letters are seen: the kombuva (ෙ) comes before its consonant
 * (ෙ ක → කෙ, ෙ ෙ ක → කෛ), then a hal or ා after the consonant finishes the vowel (ෙ ක ් → කේ,
 * ෙ ක ා → කො, ෙ ක ා ් → කෝ, ෙ ක ෟ → කෞ). Vowel signs typed after අ, උ, එ, ඔ make the long
 * letters (අ ා → ආ, අ ැ → ඇ, අ ෑ → ඈ, උ ෟ → ඌ, එ ් → ඒ, ඔ ් → ඕ, ඔ ෟ → ඖ).
 * Pure Kotlin so it is unit tested on the JVM.
 */
object Wijesekara {
    private const val KOMBU = 'ෙ'
    private const val KOMBU2 = 'ෛ'
    private const val HAL = '්'
    private const val ZWJ = '\u200D'

    fun isConsonant(c: Char): Boolean = c in '\u0D9A'..'\u0DC6'

    /** The text for keys typed in order (each key's text appended to [typed]). */
    fun render(typed: CharSequence): String {
        val out = StringBuilder(typed.length + 2)
        var pending = 0 // kombuvas typed, waiting for their consonant
        var i = 0
        while (i < typed.length) {
            val c = typed[i]
            // Yansaya / rakaransaya keys type "්‍ය" / "්‍ර": they join the consonant before them,
            // so a kombuva already placed after that consonant moves to after the joined letter.
            if (c == HAL && typed.getOrNull(i + 1) == ZWJ && i + 2 < typed.length) {
                val joined = typed.substring(i, i + 3)
                val sign = out.lastOrNull()?.takeIf { it == KOMBU || it == KOMBU2 }
                if (sign != null) out.setLength(out.length - 1)
                out.append(joined)
                if (sign != null) out.append(sign)
                i += 3
                continue
            }
            val last = out.lastOrNull()
            when {
                c == KOMBU -> pending = minOf(pending + 1, 2)
                isConsonant(c) -> {
                    out.append(c)
                    if (pending > 0) out.append(if (pending == 2) KOMBU2 else KOMBU)
                    pending = 0
                }
                c == HAL -> when (last) {
                    KOMBU -> replaceLast(out, 'ේ')
                    'ො' -> replaceLast(out, 'ෝ')
                    'එ' -> replaceLast(out, 'ඒ')
                    'ඔ' -> replaceLast(out, 'ඕ')
                    else -> out.append(c)
                }
                c == 'ා' -> when (last) {
                    KOMBU -> replaceLast(out, 'ො')
                    'අ' -> replaceLast(out, 'ආ')
                    else -> out.append(c)
                }
                c == 'ැ' && last == 'අ' -> replaceLast(out, 'ඇ')
                c == 'ෑ' && last == 'අ' -> replaceLast(out, 'ඈ')
                c == 'ෟ' -> when (last) {
                    KOMBU -> replaceLast(out, 'ෞ')
                    'උ' -> replaceLast(out, 'ඌ')
                    'ඔ' -> replaceLast(out, 'ඖ')
                    else -> out.append(c)
                }
                else -> out.append(c)
            }
            i++
        }
        // A kombuva still waiting for its consonant shows on its own.
        repeat(pending) { out.append(KOMBU) }
        return out.toString()
    }

    private fun replaceLast(sb: StringBuilder, c: Char) { sb.setCharAt(sb.length - 1, c) }
}
