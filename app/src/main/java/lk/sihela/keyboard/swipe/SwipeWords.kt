package lk.sihela.keyboard.swipe

import lk.sihela.keyboard.dict.WordList
import lk.sihela.keyboard.translit.Romanise

/** Builds the swipe-typing word lists from the bundled dictionaries. */
object SwipeWords {
    /** English words made of plain letters. */
    fun english(en: WordList): SwipeDecoder = SwipeDecoder.build(
        en.top(40_000).asSequence()
            .filter { (w, _) -> w.length >= 2 && w.all { it in 'a'..'z' } }
            .map { (w, n) -> SwipeDecoder.Entry(w, w, n) }
            .asIterable(),
    )

    /** The most common Sinhala words, each under the Singlish spellings someone would swipe. */
    fun sinhala(si: WordList, count: Int = 30_000): SwipeDecoder = SwipeDecoder.build(
        si.top(count).asSequence()
            .flatMap { (w, n) -> Romanise.toLatin(w).map { SwipeDecoder.Entry(w, it, n) } }
            .asIterable(),
    )
}
