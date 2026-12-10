package lk.singlish.keyboard

import android.content.Context
import lk.singlish.keyboard.clip.ClipboardHistory
import lk.singlish.keyboard.dict.UserWords
import java.io.File

/**
 * Process-wide instances shared by the keyboard service and the settings screen, so clearing
 * history or learned words in settings is seen by the keyboard straight away.
 */
object Shared {
    @Volatile private var clip: ClipboardHistory? = null
    @Volatile private var si: UserWords? = null
    @Volatile private var en: UserWords? = null

    fun clipboard(context: Context): ClipboardHistory = clip ?: synchronized(this) {
        clip ?: ClipboardHistory(File(context.applicationContext.filesDir, "clipboard.json")).also { clip = it }
    }

    fun userSinhala(context: Context): UserWords = si ?: synchronized(this) {
        si ?: UserWords(File(context.applicationContext.filesDir, "user_si.tsv")).also { si = it }
    }

    fun userEnglish(context: Context): UserWords = en ?: synchronized(this) {
        en ?: UserWords(File(context.applicationContext.filesDir, "user_en.tsv")).also { en = it }
    }
}
