package lk.sihela.keyboard

import android.content.Context
import lk.sihela.keyboard.clip.ClipboardHistory
import lk.sihela.keyboard.dict.UserWords
import java.io.File

/**
 * Process-wide instances shared by the keyboard service and the settings screen, so clearing
 * history or learned words in settings is seen by the keyboard straight away.
 */
object Shared {
    @Volatile private var clip: ClipboardHistory? = null
    @Volatile private var si: UserWords? = null
    @Volatile private var en: UserWords? = null
    @Volatile private var pairsSi: UserWords? = null
    @Volatile private var pairsEn: UserWords? = null

    fun clipboard(context: Context): ClipboardHistory = clip ?: synchronized(this) {
        clip ?: ClipboardHistory(File(context.applicationContext.filesDir, "clipboard.json")).also { clip = it }
    }

    fun userSinhala(context: Context): UserWords = si ?: synchronized(this) {
        si ?: UserWords(File(context.applicationContext.filesDir, "user_si.tsv")).also { si = it }
    }

    fun userEnglish(context: Context): UserWords = en ?: synchronized(this) {
        en ?: UserWords(File(context.applicationContext.filesDir, "user_en.tsv")).also { en = it }
    }

    /** Word pairs ("prev next") the user typed, for next-word prediction. */
    fun pairsSinhala(context: Context): UserWords = pairsSi ?: synchronized(this) {
        pairsSi ?: UserWords(File(context.applicationContext.filesDir, "pairs_si.tsv"), maxLength = 80).also { pairsSi = it }
    }

    fun pairsEnglish(context: Context): UserWords = pairsEn ?: synchronized(this) {
        pairsEn ?: UserWords(File(context.applicationContext.filesDir, "pairs_en.tsv"), maxLength = 80).also { pairsEn = it }
    }
}
