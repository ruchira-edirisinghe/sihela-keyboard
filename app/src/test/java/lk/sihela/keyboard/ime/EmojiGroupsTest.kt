package lk.sihela.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The emoji tab uses WhatsApp's groups, so emoji are where people expect them. */
class EmojiGroupsTest {
    private val groups: Map<String, List<String>> = LinkedHashMap<String, MutableList<String>>().also { out ->
        var current: MutableList<String>? = null
        File("src/main/assets/emoji.txt").readLines(Charsets.UTF_8).filter { it.isNotEmpty() }.forEach { line ->
            if (line.startsWith("@")) current = ArrayList<String>().also { out[line.substring(1)] = it }
            else current!!.add(line.substringBefore('\t'))
        }
    }

    private fun groupOf(emoji: String) = groups.entries.first { emoji in it.value }.key

    @Test fun whatsAppGroupsInWhatsAppOrder() {
        assertEquals(
            listOf("Smileys & People", "Animals & Nature", "Food & Drink", "Activity", "Travel & Places", "Objects", "Symbols", "Flags"),
            groups.keys.toList(),
        )
        val all = groups.values.flatten()
        assertEquals("each emoji once", all.size, all.toSet().size)
    }

    @Test fun emojiSitWhereWhatsAppPutsThem() {
        assertEquals("Symbols", groupOf("❤️")) // hearts aren't smileys
        assertEquals("Symbols", groupOf("💯"))
        assertEquals("Smileys & People", groupOf("👕")) // clothes and bags go with people
        assertEquals("Smileys & People", groupOf("🎒"))
        assertEquals("Activity", groupOf("🏊")) // sports people go with sports
        assertEquals("Activity", groupOf("🎸"))
        assertEquals("Animals & Nature", groupOf("🌧️")) // weather is nature
        assertEquals("Animals & Nature", groupOf("🙈"))
        assertEquals("Objects", groupOf("⌚"))
        assertEquals("Symbols", groupOf("🕐"))
    }

    @Test fun eachGroupStartsLikeWhatsApp() {
        assertEquals(listOf("😀", "😃", "😄", "😁", "😆"), groups.getValue("Smileys & People").take(5))
        assertEquals(listOf("🐶", "🐱", "🐭"), groups.getValue("Animals & Nature").take(3))
        assertEquals(listOf("🍏", "🍎", "🍐"), groups.getValue("Food & Drink").take(3))
        assertEquals(listOf("⚽", "🏀", "🏈"), groups.getValue("Activity").take(3))
        assertEquals(listOf("🚗", "🚕", "🚙"), groups.getValue("Travel & Places").take(3))
        assertEquals(listOf("⌚", "📱", "📲"), groups.getValue("Objects").take(3))
        assertEquals(listOf("🩷", "❤️", "🧡"), groups.getValue("Symbols").take(3))
        val flags = groups.getValue("Flags")
        assertTrue("countries by name", flags.indexOf("🇦🇫") < flags.indexOf("🇦🇱") && flags.indexOf("🇱🇰") < flags.indexOf("🇸🇩"))
    }
}
