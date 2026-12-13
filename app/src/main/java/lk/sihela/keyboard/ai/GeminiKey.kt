package lk.sihela.keyboard.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The user's own Gemini API key for the online writing tools. It is stored encrypted with a key
 * held in Android's keystore (which never leaves it), in a file of its own that backups never
 * include, and it is only ever sent to Google's Gemini API.
 */
object GeminiKey {
    private const val FILE = "gemini"
    private const val PREF = "key"
    private const val ALIAS = "sihela_gemini_key"

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun has(ctx: Context): Boolean = sp(ctx).contains(PREF)

    /** The key, or null if none is saved (or it can no longer be read, e.g. after a restore to a new phone). */
    fun get(ctx: Context): String? {
        val stored = sp(ctx).getString(PREF, null) ?: return null
        return runCatching {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val iv = bytes.copyOfRange(0, 12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
        }.getOrNull()
    }

    fun set(ctx: Context, key: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secret())
        val out = cipher.iv + cipher.doFinal(key.trim().toByteArray(Charsets.UTF_8))
        sp(ctx).edit { putString(PREF, Base64.encodeToString(out, Base64.NO_WRAP)) }
    }

    fun clear(ctx: Context) {
        sp(ctx).edit { clear() }
        runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS) }
    }

    /** The last four characters, to show which key is saved without showing it. */
    fun hint(ctx: Context): String? = get(ctx)?.takeLast(4)

    /** A plausible Gemini API key. AI Studio has issued more than one format (older "AIza…" keys, newer "AQ.…" ones), so only the length and characters are checked and Google decides the rest. */
    fun looksValid(key: String): Boolean {
        val k = key.trim()
        return k.length in 30..200 && k.all { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }
    }

    private fun secret(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }
}
