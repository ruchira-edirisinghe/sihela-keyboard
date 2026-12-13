package lk.sihela.keyboard.dict

import org.json.JSONArray
import org.json.JSONObject

/**
 * Text shortcuts the user sets up: a short trigger (@addr) offered as a suggestion that types the
 * whole text (an address, an account number). Kept in settings as a small JSON list.
 */
object Shortcuts {
    class Shortcut(val trigger: String, val text: String)

    const val MAX_TEXT = 2000
    const val MAX = 100

    fun parse(json: String?): List<Shortcut> = runCatching {
        val arr = JSONArray(json ?: return emptyList())
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val t = o.optString("t")
            val x = o.optString("x")
            if (problem(t) == null && x.isNotBlank()) Shortcut(t, x.take(MAX_TEXT)) else null
        }.distinctBy { it.trigger.lowercase() }.take(MAX)
    }.getOrDefault(emptyList())

    fun toJson(list: List<Shortcut>): String = JSONArray().apply {
        list.take(MAX).forEach { put(JSONObject().put("t", it.trigger).put("x", it.text.take(MAX_TEXT))) }
    }.toString()

    /** Why [trigger] can't be used (shown in the editor), or null when it can. */
    fun problem(trigger: String): String? {
        val t = trigger.trim()
        return when {
            t.length < 2 -> "At least two characters"
            t.length > 24 -> "24 characters at most"
            t.any { it.isWhitespace() } -> "No spaces"
            t.none { it.isLetterOrDigit() } -> "Needs a letter or digit"
            // The keyboard sees the letters being typed and the symbols just before them.
            !t.last().isLetterOrDigit() -> "End it with a letter or digit"
            else -> null
        }
    }

    /**
     * The shortcut for the word being typed: [typed] is its letters, [before] the characters
     * typed right before them in the same word (the @ of @addr). Returns the shortcut and how
     * many of [before]'s characters it takes in.
     */
    fun match(list: List<Shortcut>, before: String, typed: String): Pair<Shortcut, Int>? {
        if (typed.isEmpty() || list.isEmpty()) return null
        val run = before.takeLastWhile { !it.isWhitespace() }
        for (take in run.length downTo 0) {
            val word = run.takeLast(take) + typed
            list.firstOrNull { it.trigger.equals(word, ignoreCase = true) }?.let { return it to take }
        }
        return null
    }
}
