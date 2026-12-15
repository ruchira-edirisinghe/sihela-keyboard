package lk.sihela.keyboard.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test fun newerVersions() {
        assertTrue(Updater.isNewer("1.1.0", "1.0.0"))
        assertTrue(Updater.isNewer("v1.10.0", "1.9.2"))
        assertTrue(Updater.isNewer("2.0", "1.9.9"))
        assertTrue(Updater.isNewer("1.0.1", "1.0"))
    }

    @Test fun sameOrOlderVersions() {
        assertFalse(Updater.isNewer("1.0.0", "1.0.0"))
        assertFalse(Updater.isNewer("v1.0.0", "1.0"))
        assertFalse(Updater.isNewer("0.9.9", "1.0.0"))
        assertFalse(Updater.isNewer("1.4.0-beta.2", "1.4.0"))
        assertTrue(Updater.isNewer("1.4.0", "1.4.0-beta.2"))
        assertTrue(Updater.isNewer("1.4.1-beta.1", "1.4.0"))
    }

    @Test fun notesLoseMarkdown() {
        val md = """
            ## What's new
            <p align="center"><img src="x.jpg"></p>
            - **Square** keys with `hints`
            - See [the guide](https://example.com)
            ```
            SHA-256 abc
            ```
            Done.
        """.trimIndent()
        assertEquals("What's new\n• Square keys with hints\n• See the guide\nDone.", Updater.plainNotes(md))
    }

    @Test fun notesLoseQuoteBoxes() {
        val md = "> [!CAUTION]\n> **Android only.** Install it with ADB.\n\n## What's new\n- Faster"
        assertEquals("Android only. Install it with ADB.\n\nWhat's new\n• Faster", Updater.plainNotes(md))
    }

    /** A release without its .sha256 file is checked against the checksum GitHub reports for the APK. */
    @Test fun githubDigestIsAChecksum() {
        val hex = "57d941e628bd1022681424e9a46a5761f7ea7fb63b538643eef6f0076ee690d0"
        assertEquals(hex, Updater.sha256Of("sha256:$hex"))
        assertEquals(hex, Updater.sha256Of("SHA256:${hex.uppercase()}"))
        assertNull(Updater.sha256Of(""))
        assertNull(Updater.sha256Of(null))
        assertNull(Updater.sha256Of("sha1:abc"))
        assertNull(Updater.sha256Of("sha256:1234"))
    }
}
