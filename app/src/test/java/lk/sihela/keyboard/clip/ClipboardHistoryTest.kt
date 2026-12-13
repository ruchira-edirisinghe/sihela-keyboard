package lk.sihela.keyboard.clip

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ClipboardHistoryTest {
    @Test fun writesHappenOnTheWriterInOrder() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val file = File(dir, "clipboard.json")
        val queued = ArrayList<Runnable>()
        val h = ClipboardHistory(file) { queued += it }
        h.add("one", 1)
        h.add("two", 2)
        h.setPinned(h.all().first { it.text == "one" }.id, true)
        // Nothing written by the caller itself.
        assertEquals(false, file.exists())
        queued.forEach { it.run() }
        val back = ClipboardHistory(file) { it.run() }
        assertEquals(listOf("two", "one"), back.all().map { it.text })
        assertEquals(true, back.all().first { it.text == "one" }.pinned)
        dir.deleteRecursively()
    }
}
