package lk.sihela.keyboard.dict

import android.content.Context
import lk.sihela.keyboard.translit.Fuzzy

/** The bundled word lists for the settings app's screens (the keyboard loads its own). */
object Bundled {
    @Volatile private var si: WordList? = null
    @Volatile private var en: WordList? = null

    /** Reads the lists the first time (about a second): call it off the main thread. */
    fun sinhala(context: Context): WordList = si ?: synchronized(this) {
        si ?: runCatching {
            context.assets.open("si_words.tsv").bufferedReader(Charsets.UTF_8).use { WordList.read(it, Fuzzy::ofSinhala) }
        }.getOrDefault(WordList.EMPTY).also { si = it }
    }

    fun english(context: Context): WordList = en ?: synchronized(this) {
        en ?: runCatching {
            context.assets.open("en_words.tsv").bufferedReader(Charsets.UTF_8).use { WordList.read(it) { w -> w } }
        }.getOrDefault(WordList.EMPTY).also { en = it }
    }
}
