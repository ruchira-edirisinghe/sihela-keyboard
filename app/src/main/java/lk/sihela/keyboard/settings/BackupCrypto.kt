package lk.sihela.keyboard.settings

import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Locks a backup with a passphrase: AES-256-GCM with a key made from the passphrase by
 * PBKDF2-HMAC-SHA256 (random salt, [ITERATIONS] rounds). The locked file is still JSON, so it
 * can be recognised, but everything in it except these few fields is unreadable without the
 * passphrase. GCM also notices any change to the file, and a wrong passphrase.
 */
object BackupCrypto {
    const val ITERATIONS = 150_000
    private const val KDF = "PBKDF2WithHmacSHA256"

    class WrongPassphrase : Exception("That passphrase doesn't open this backup.")

    fun isLocked(root: JSONObject): Boolean = root.optInt("encrypted", 0) == 1

    fun lock(app: String, plain: JSONObject, passphrase: String, random: SecureRandom = SecureRandom()): JSONObject {
        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(passphrase, salt, ITERATIONS), GCMParameterSpec(128, iv))
        cipher.updateAAD(app.toByteArray(Charsets.UTF_8))
        val data = cipher.doFinal(plain.toString().toByteArray(Charsets.UTF_8))
        val b64 = Base64.getEncoder()
        return JSONObject()
            .put("app", app)
            .put("encrypted", 1)
            .put("kdf", KDF)
            .put("iter", ITERATIONS)
            .put("salt", b64.encodeToString(salt))
            .put("iv", b64.encodeToString(iv))
            .put("data", b64.encodeToString(data))
    }

    /** The backup inside [locked]; throws [WrongPassphrase] if [passphrase] isn't the one it was locked with. */
    fun unlock(locked: JSONObject, passphrase: String): JSONObject {
        val app = locked.optString("app")
        val iter = locked.optInt("iter", 0)
        if (locked.optString("kdf") != KDF || iter !in 10_000..2_000_000) error("This backup was locked in a way this version can't open.")
        val b64 = Base64.getDecoder()
        val (salt, iv, data) = runCatching {
            Triple(b64.decode(locked.getString("salt")), b64.decode(locked.getString("iv")), b64.decode(locked.getString("data")))
        }.getOrElse { error("This backup file is damaged.") }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(passphrase, salt, iter), GCMParameterSpec(128, iv))
        cipher.updateAAD(app.toByteArray(Charsets.UTF_8))
        val plain = try { cipher.doFinal(data) } catch (_: AEADBadTagException) { throw WrongPassphrase() }
        return runCatching { JSONObject(String(plain, Charsets.UTF_8)) }.getOrElse { error("This backup file is damaged.") }
    }

    private fun key(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        try {
            return SecretKeySpec(SecretKeyFactory.getInstance(KDF).generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
