package lk.sihela.keyboard.swipe

import lk.sihela.keyboard.dict.WordList
import lk.sihela.keyboard.translit.Fuzzy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Swipes drawn over a QWERTY layout with 100px keys, against the real bundled word lists. */
class SwipeDecoderTest {
    companion object {
        private val en by lazy {
            SwipeWords.english(File("src/main/assets/en_words.tsv").bufferedReader().use { WordList.read(it) { w -> w } })
        }
        private val si by lazy {
            SwipeWords.sinhala(File("src/main/assets/si_words.tsv").bufferedReader().use { WordList.read(it, Fuzzy::ofSinhala) })
        }
        private val keys: SwipeDecoder.Keys = run {
            val x = FloatArray(26) { Float.NaN }
            val y = FloatArray(26) { Float.NaN }
            listOf("qwertyuiop" to 0f, "asdfghjkl" to 0.5f, "zxcvbnm" to 1.5f).forEachIndexed { r, (row, off) ->
                row.forEachIndexed { i, c -> x[c - 'a'] = (i + off) * 100f + 50f; y[c - 'a'] = r * 130f + 65f }
            }
            SwipeDecoder.Keys(x, y, 100f)
        }
    }

    /** A wobbly finger path through the keys of [letters]. */
    private fun swipe(letters: String, seed: Int = 1): Pair<FloatArray, FloatArray> {
        val rnd = Random(seed)
        val xs = ArrayList<Float>()
        val ys = ArrayList<Float>()
        val l = SwipeDecoder.collapse(letters)
        for (i in 0 until l.length - 1) {
            val a = l[i] - 'a'
            val b = l[i + 1] - 'a'
            for (s in 0 until 8) {
                val f = s / 8f
                xs += keys.x[a] + (keys.x[b] - keys.x[a]) * f + rnd.nextFloat() * 30f - 15f
                ys += keys.y[a] + (keys.y[b] - keys.y[a]) * f + rnd.nextFloat() * 30f - 15f
            }
        }
        xs += keys.x[l.last() - 'a'] + 10f
        ys += keys.y[l.last() - 'a'] - 8f
        return xs.toFloatArray() to ys.toFloatArray()
    }

    private fun decode(dec: SwipeDecoder, letters: String, seed: Int = 1): List<String> {
        val (x, y) = swipe(letters, seed)
        return dec.decode(x, y, keys)
    }

    @Test fun englishWords() {
        val wrong = listOf("hello", "the", "keyboard", "thanks", "where", "people", "would", "good", "morning", "phone")
            .map { it to decode(en, it) }.filter { it.first != it.second.firstOrNull() }
        assertEquals(wrong.toString(), 0, wrong.size)
    }

    @Test fun alternativesOffered() {
        val list = decode(en, "fort")
        assertTrue(list.toString(), list.size > 1)
    }

    @Test fun sinhalaWords() {
        val wrong = listOf("kohomada" to "කොහොමද", "gedara" to "ගෙදර", "lassana" to "ලස්සන", "mama" to "මම", "heta" to "හෙට")
            .map { Triple(it.first, it.second, decode(si, it.first)) }.filter { it.second != it.third.firstOrNull() }
        assertEquals(wrong.toString(), 0, wrong.size)
    }

    @Test fun resampleKeepsEnds() {
        val r = SwipeDecoder.resample(floatArrayOf(0f, 10f, 10f), floatArrayOf(0f, 0f, 10f), 5)
        assertEquals(0f, r[0][0], 1e-3f)
        assertEquals(10f, r[0][4], 1e-3f)
        assertEquals(10f, r[1][4], 1e-3f)
        assertEquals(10f, r[0][2], 1e-3f) // halfway along is the corner
    }
}
