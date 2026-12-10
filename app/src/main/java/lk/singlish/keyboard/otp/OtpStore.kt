package lk.singlish.keyboard.otp

import java.util.concurrent.CopyOnWriteArrayList

/**
 * The latest one-time code, kept in memory only (never written to disk) and valid for
 * [VALID_MS]. Sources (SMS, notifications, clipboard) offer codes; the keyboard shows the
 * current one as a chip and consumes it when inserted.
 */
object OtpStore {
    const val VALID_MS = 10 * 60_000L

    data class Otp(
        val code: String,
        /** Where it came from, e.g. "SMS", "WhatsApp", "Gmail", "Clipboard". */
        val source: String,
        /** Sender or notification title, if known. */
        val detail: String?,
        val time: Long,
        /** Notification key, so it can be dismissed after use. */
        val notificationKey: String?,
    )

    private var current: Otp? = null
    /** Codes already used or dismissed, so re-reading old notifications doesn't bring them back. */
    private val finished = HashMap<String, Long>()
    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }

    @Synchronized fun current(now: Long = System.currentTimeMillis()): Otp? {
        val c = current ?: return null
        if (now - c.time > VALID_MS) { current = null; return null }
        return c
    }

    fun offer(otp: Otp) {
        synchronized(this) {
            finished.entries.removeAll { otp.time - it.value > VALID_MS }
            if (finished.containsKey(otp.code)) return
            val c = current
            if (c != null && c.code == otp.code && otp.time - c.time < VALID_MS) {
                // Same code seen again (SMS + its notification): keep the first, fill in the key.
                if (c.notificationKey == null && otp.notificationKey != null) current = c.copy(notificationKey = otp.notificationKey)
                else return
            } else if (c != null && otp.time < c.time) {
                return // older than what we have
            } else {
                current = otp
            }
        }
        listeners.forEach { it() }
    }

    /** Called after the code is inserted or dismissed. */
    fun clear() {
        synchronized(this) {
            current?.let { finished[it.code] = System.currentTimeMillis() }
            current = null
        }
        listeners.forEach { it() }
    }
}
