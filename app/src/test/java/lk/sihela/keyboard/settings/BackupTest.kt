package lk.sihela.keyboard.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupTest {
    @Test fun onlyKnownSettingsAreRestored() {
        assertEquals("b", Backup.kindOf("autocorrect"))
        assertEquals("f", Backup.kindOf("height"))
        assertEquals("s", Backup.kindOf("sound_pack"))
        assertEquals("b", Backup.kindOf("lang_com.whatsapp"))
        assertEquals("s", Backup.kindOf("tone_👍"))
        // This phone's own state, and anything the app doesn't know.
        assertNull(Backup.kindOf("last_update_check"))
        assertNull(Backup.kindOf("photo_bg"))
        assertNull(Backup.kindOf("update_url"))
        assertNull(Backup.kindOf("lang_"))
        // Online writing tools need the Gemini key, which is never in a backup.
        assertNull(Backup.kindOf("ai_online"))
        assertNull(Backup.kindOf("gemini_last_model"))
    }
}
