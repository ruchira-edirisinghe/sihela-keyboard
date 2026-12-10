package lk.sihela.keyboard.clip

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Copied text, newest first, stored in the app's private files on the phone. It is never sent
 * anywhere and is excluded from backups. Pinned clips are kept until removed; others expire
 * after the retention time (pruned on every copy) and the list is capped.
 */
class ClipboardHistory(private val file: File) {
    class Clip(val id: Long, val text: String, val time: Long, var pinned: Boolean)

    private val items = ArrayList<Clip>()
    private var nextId = 1L

    init {
        runCatching {
            if (file.exists()) {
                val arr = JSONArray(file.readText(Charsets.UTF_8))
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    items += Clip(o.getLong("id"), o.getString("text"), o.getLong("time"), o.optBoolean("pinned"))
                }
                nextId = (items.maxOfOrNull { it.id } ?: 0L) + 1
            }
        }
    }

    @Synchronized fun all(): List<Clip> = items.toList()

    @Synchronized fun add(raw: String, now: Long = System.currentTimeMillis()) {
        val text = raw.take(MAX_LENGTH)
        if (text.isBlank()) return
        val existing = items.firstOrNull { it.text == text }
        if (existing != null) items.remove(existing)
        items.add(0, Clip(nextId++, text, now, existing?.pinned ?: false))
        trim()
        save()
    }

    @Synchronized fun setPinned(id: Long, pinned: Boolean) {
        items.firstOrNull { it.id == id }?.pinned = pinned
        save()
    }

    @Synchronized fun remove(id: Long) {
        items.removeAll { it.id == id }
        save()
    }

    @Synchronized fun clearUnpinned() {
        items.removeAll { !it.pinned }
        save()
    }

    /** Removes unpinned clips older than [retentionMs]. */
    @Synchronized fun prune(retentionMs: Long, now: Long = System.currentTimeMillis()) {
        if (items.removeAll { !it.pinned && now - it.time > retentionMs }) save()
    }

    private fun trim() {
        var unpinned = 0
        val it = items.iterator()
        while (it.hasNext()) {
            val c = it.next()
            if (!c.pinned && ++unpinned > MAX_UNPINNED) it.remove()
        }
    }

    private fun save() {
        runCatching {
            val arr = JSONArray()
            items.forEach { c ->
                arr.put(JSONObject().put("id", c.id).put("text", c.text).put("time", c.time).put("pinned", c.pinned))
            }
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }
    }

    companion object {
        const val MAX_UNPINNED = 50
        const val MAX_LENGTH = 10_000
    }
}
