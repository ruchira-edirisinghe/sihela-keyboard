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

    @Synchronized fun learn(word: String) {
        if (word.length < 2 || word.length > maxLength) return
        counts[word] = (counts[word] ?: 0) + 1
        dirty = true
        if (counts.size > 5000) {
            // Drop the rarest half so the file stays small.
            val keep = counts.entries.sortedByDescending { it.value }.take(2500)
            counts.clear()
            keep.forEach { counts[it.key] = it.value }
        }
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
        for ((w, c) in other) {
            if (w.isBlank() || w.length > maxLength || c <= 0) continue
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
}
