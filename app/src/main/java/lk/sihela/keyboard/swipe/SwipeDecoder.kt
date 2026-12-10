package lk.sihela.keyboard.swipe

import kotlin.math.hypot
import kotlin.math.ln

/**
 * Turns a finger path across the letter keys into words.
 *
 * Every word is a "template": the line through the centres of its letters' keys (a letter typed
 * twice in a row is one point). The path and each template that starts near where the finger
 * went down and ends near where it lifted are resampled to the same number of points; the closer
 * the two lines, and the more common the word, the better.
 */
class SwipeDecoder private constructor(private val byEnds: Map<Int, List<Entry>>) {

    /** [word] is what is typed; [letters] (a-z) is the path over the keys. */
    class Entry(val word: String, val letters: String, val weight: Int)

    /** Where the letter keys are: the centre of a..z (NaN when not on the keyboard), and the key width. */
    class Keys(val x: FloatArray, val y: FloatArray, val keyWidth: Float) {
        fun has(c: Char) = c in 'a'..'z' && !x[c - 'a'].isNaN()
    }

    /**
     * The best words for the path [px]/[py], best first. [bonus] adds to a word's score (learned
     * or predicted words).
     */
    fun decode(px: FloatArray, py: FloatArray, keys: Keys, limit: Int = 5, bonus: (String) -> Double = { 0.0 }): List<String> {
        if (px.size < 2) return emptyList()
        val unit = keys.keyWidth
        val path = resample(px, py, N)
        // How close the path comes to each key: a word whose letters it never goes near is out.
        val near = FloatArray(26) { Float.MAX_VALUE }
        for (c in 0 until 26) {
            if (keys.x[c].isNaN()) continue
            var best = Float.MAX_VALUE
            for (i in px.indices) {
                val d = hypot(px[i] - keys.x[c], py[i] - keys.y[c])
                if (d < best) best = d
            }
            near[c] = best / unit
        }
        val starts = closest(px.first(), py.first(), keys)
        val ends = closest(px.last(), py.last(), keys)
        val scored = HashMap<String, Double>()
        val tx = FloatArray(32)
        val ty = FloatArray(32)
        for (s in starts) for (e in ends) {
            val list = byEnds[s * 32 + e] ?: continue
            entries@ for (entry in list) {
                val l = entry.letters
                if (l.length > tx.size) continue
                for (ch in l) if (near[ch - 'a'] > MAX_MISS) continue@entries
                for (k in l.indices) { tx[k] = keys.x[l[k] - 'a']; ty[k] = keys.y[l[k] - 'a'] }
                val t = resample(tx, ty, N, l.length)
                var sum = 0.0
                for (k in 0 until N) sum += hypot(path[0][k] - t[0][k], path[1][k] - t[1][k])
                val dist = sum / N / unit
                val score = -DIST_WEIGHT * dist + FREQ_WEIGHT * ln(entry.weight + 1.0) + bonus(entry.word)
                scored.merge(entry.word, score, ::maxOf)
            }
        }
        return scored.entries.sortedByDescending { it.value }.take(limit).map { it.key }
    }

    /** Letters whose key is within reach of a point, nearest first. */
    private fun closest(x: Float, y: Float, keys: Keys): List<Int> {
        val out = ArrayList<Pair<Int, Float>>()
        for (c in 0 until 26) {
            if (keys.x[c].isNaN()) continue
            val d = hypot(x - keys.x[c], y - keys.y[c]) / keys.keyWidth
            if (d <= END_REACH) out += c to d
        }
        return out.sortedBy { it.second }.take(4).map { it.first }
    }

    companion object {
        private const val N = 32
        /** A letter's key may be at most this many key widths from the path. */
        private const val MAX_MISS = 0.9f
        /** The first and last letters' keys may be this far from where the finger went down and up. */
        private const val END_REACH = 1.1f
        private const val DIST_WEIGHT = 5.0
        private const val FREQ_WEIGHT = 0.35

        fun build(entries: Iterable<Entry>): SwipeDecoder {
            val map = HashMap<Int, ArrayList<Entry>>()
            for (e in entries) {
                val l = collapse(e.letters)
                if (l.length < 2 || l.any { it !in 'a'..'z' }) continue
                map.getOrPut((l.first() - 'a') * 32 + (l.last() - 'a')) { ArrayList() } += Entry(e.word, l, e.weight)
            }
            return SwipeDecoder(map)
        }

        /** A letter typed twice in a row is one point on the path (hello -> helo). */
        fun collapse(s: String): String {
            val sb = StringBuilder(s.length)
            for (c in s.lowercase()) if (sb.isEmpty() || sb.last() != c) sb.append(c)
            return sb.toString()
        }

        /** [n] points evenly spaced along the line through the first [count] points. */
        internal fun resample(xs: FloatArray, ys: FloatArray, n: Int, count: Int = xs.size): Array<FloatArray> {
            val ox = FloatArray(n)
            val oy = FloatArray(n)
            var total = 0f
            for (i in 1 until count) total += hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
            if (count == 1 || total == 0f) {
                ox.fill(xs[0]); oy.fill(ys[0])
                return arrayOf(ox, oy)
            }
            val step = total / (n - 1)
            var seg = 1
            var segStart = 0f // distance along the line where segment [seg-1, seg] starts
            var segLen = hypot(xs[1] - xs[0], ys[1] - ys[0])
            for (k in 0 until n) {
                val at = minOf(k * step, total)
                while (seg < count - 1 && segStart + segLen < at) {
                    segStart += segLen
                    seg++
                    segLen = hypot(xs[seg] - xs[seg - 1], ys[seg] - ys[seg - 1])
                }
                val f = if (segLen == 0f) 0f else ((at - segStart) / segLen).coerceIn(0f, 1f)
                ox[k] = xs[seg - 1] + (xs[seg] - xs[seg - 1]) * f
                oy[k] = ys[seg - 1] + (ys[seg] - ys[seg - 1]) * f
            }
            return arrayOf(ox, oy)
        }

    }
}
