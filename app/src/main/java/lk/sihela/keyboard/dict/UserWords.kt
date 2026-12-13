package lk.sihela.keyboard.dict

import java.io.File

/**
 * Words the user has typed, with how often. Boosts them in suggestions and lets words that
 * are not in the bundled list (names, slang) be suggested too. Stored only on the phone.
 */
class UserWords(private val file: File?, private val maxLength: Int = 40) {
    private val counts = HashMap<String, Int>()
    private var dirty = false

    init {
        file?.takeIf { it.exists() }?.forEachLine(Charsets.UTF_8) { line ->
            val tab = line.indexOf('\t')
            if (tab > 0) line.substring(tab + 1).toIntOrNull()?.let { counts[line.substring(0, tab)] = it }
        }
    }

    @Synchronized fun count(word: String): Int = counts[word] ?: 0

    /**
     * Saved: typed at least [SAVED] times (or added by hand). A word typed once is only counted:
     * it isn't suggested, listed or kept from autocorrect until it is typed again, so a slip
     * typed once is never learned. Words in the bundled dictionary don't need this.
     */
    @Synchronized fun saved(word: String): Boolean = (counts[word] ?: 0) >= SAVED

    /** The saved words with their counts. */
    @Synchronized fun savedWords(): Map<String, Int> = counts.filterValues { it >= SAVED }

    /** [times] > 1 for a word the user clearly wants (put back after autocorrect). */
    @Synchronized fun learn(word: String, times: Int = 1) {
        if (word.length < 2 || word.length > maxLength || !storable(word)) return
        counts[word] = ((counts[word] ?: 0).toLong() + times).coerceAtMost(MAX_COUNT.toLong()).toInt()
        dirty = true
        if (counts.size > 5000) {
            // Drop the rarest half so the file stays small.
            val keep = counts.entries.sortedByDescending { it.value }.take(2500)
            counts.clear()
            keep.forEach { counts[it.key] = it.value }
        }
    }

    /** Adds [word] by hand (saved straight away), or keeps its count if it is already saved. */
    @Synchronized fun add(word: String): Boolean {
        val w = word.trim()
        if (w.length < 2 || w.length > maxLength || w.any { it.isWhitespace() }) return false
        if ((counts[w] ?: 0) < SAVED) { counts[w] = SAVED; dirty = true }
        return true
    }

    /** Renames [old] to [new], keeping the higher count. */
    @Synchronized fun rename(old: String, new: String): Boolean {
        val w = new.trim()
        if (w.length < 2 || w.length > maxLength || w.any { it.isWhitespace() }) return false
        val n = maxOf(counts.remove(old) ?: 0, counts[w] ?: 0, SAVED)
        counts[w] = n
        dirty = true
        return true
    }

    @Synchronized fun forget(word: String) {
        if (counts.remove(word) != null) dirty = true
    }

    /** Forgets every entry [match] picks; true if any went. */
    @Synchronized fun forgetMatching(match: (String) -> Boolean): Boolean {
        val gone = counts.keys.removeAll { match(it) }
        if (gone) dirty = true
        return gone
    }

    @Synchronized fun clear() {
        counts.clear()
        dirty = true
        save()
    }

    @Synchronized fun snapshot(): Map<String, Int> = HashMap(counts)

    /** Adds words from a backup: each keeps the higher of the two counts. */
    @Synchronized fun mergeFrom(other: Map<String, Int>) {
        for ((w, raw) in other) {
            // A backup is a file anyone can edit: a tab or line break would break the word file's
            // lines, and a huge count would overflow on the next learn().
            if (w.isBlank() || w.length > maxLength || raw <= 0 || !storable(w)) continue
            val c = raw.coerceAtMost(MAX_COUNT)
            if (c > (counts[w] ?: 0)) { counts[w] = c; dirty = true }
        }
        if (counts.size > 5000) {
            val keep = counts.entries.sortedByDescending { it.value }.take(5000)
            counts.clear()
            keep.forEach { counts[it.key] = it.value }
        }
    }

    @Synchronized fun save() {
        val target = file
        if (!dirty || target == null) return
        runCatching {
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.bufferedWriter(Charsets.UTF_8).use { w ->
                counts.forEach { (k, v) -> w.write(k); w.write("\t"); w.write(v.toString()); w.write("\n") }
            }
            tmp.renameTo(target) || run { target.delete(); tmp.renameTo(target) }
            dirty = false
        }
    }

    companion object {
        /** How many times a word must be typed before it is saved. */
        const val SAVED = 2
        /** Counts stop here: plenty to rank words, far from overflowing. */
        const val MAX_COUNT = 1_000_000

        /** No tabs, line breaks or other control characters: the file is one "word<TAB>count" per line. */
        internal fun storable(word: String): Boolean = word.none { it.isISOControl() || it == '\u2028' || it == '\u2029' }
    }
}
