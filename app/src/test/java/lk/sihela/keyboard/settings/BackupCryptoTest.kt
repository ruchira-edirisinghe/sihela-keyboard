package lk.sihela.keyboard.settings

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupCryptoTest {
    private val plain = JSONObject()
        .put("app", "sihela-keyboard")
        .put("words_si", JSONObject().put("මචං", 7).put("කොහොමද", 3))

    @Test fun locksAndUnlocksWithTheSamePassphrase() {
        val locked = BackupCrypto.lock("sihela-keyboard", plain, "kandy 1990")
        assertTrue(BackupCrypto.isLocked(locked))
        assertFalse(BackupCrypto.isLocked(plain))
        // Nothing readable is left in the file.
        assertFalse(locked.toString().contains("words_si"))
        val back = BackupCrypto.unlock(locked, "kandy 1990")
        assertEquals(7, back.getJSONObject("words_si").getInt("මචං"))
    }

    @Test fun aWrongPassphraseIsSaidSo() {
        val locked = BackupCrypto.lock("sihela-keyboard", plain, "right one")
        try {
            BackupCrypto.unlock(locked, "wrong one")
            fail("opened with the wrong passphrase")
        } catch (_: BackupCrypto.WrongPassphrase) {
        }
    }

    @Test fun aChangedFileDoesNotOpen() {
        val locked = BackupCrypto.lock("sihela-keyboard", plain, "pass")
        val data = locked.getString("data")
        val flipped = (if (data[5] == 'A') 'B' else 'A') + ""
        locked.put("data", data.substring(0, 5) + flipped + data.substring(6))
        try {
            BackupCrypto.unlock(locked, "pass")
            fail("opened a changed file")
        } catch (_: Exception) {
        }
    }

    @Test fun eachLockUsesItsOwnSalt() {
        val a = BackupCrypto.lock("sihela-keyboard", plain, "pass")
        val b = BackupCrypto.lock("sihela-keyboard", plain, "pass")
        assertTrue(a.getString("salt") != b.getString("salt"))
        assertTrue(a.getString("data") != b.getString("data"))
    }
}
