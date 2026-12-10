package lk.sihela.keyboard.dict

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Checks the bundled Sinhala word lists use the same letters the keyboard types. */
class AssetsTest {
    private val zwj = '\u200D'
    private val hal = '\u0DCA'

    /** A joiner is only right between ් and ය / ර (yansaya, rakaransaya). */
    private fun strayJoiner(w: String) = w.indices.any { i ->
        w[i] == zwj && !(i > 0 && w[i - 1] == hal && i + 1 < w.length && (w[i + 1] == 'ය' || w[i + 1] == 'ර'))
    }

    @Test fun noStrayJoinersOrDuplicates() {
        for (name in listOf("si_words.tsv", "si_next.tsv")) {
            val words = File("src/main/assets/$name").readLines(Charsets.UTF_8)
                .flatMap { it.split('\t').filter { f -> f.any { c -> c in '\u0D80'..'\u0DFF' } } }
            assertEquals("$name: stray joiners", emptyList<String>(), words.filter(::strayJoiner).take(5))
        }
        val first = File("src/main/assets/si_words.tsv").readLines(Charsets.UTF_8).map { it.substringBefore('\t') }
        assertEquals("si_words.tsv: duplicates", emptyList<String>(), first.groupBy { it }.filter { it.value.size > 1 }.keys.take(5).toList())
    }
}
