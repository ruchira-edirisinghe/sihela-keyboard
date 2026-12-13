package lk.sihela.keyboard.otp

/**
 * Types a one-time code a character at a time, as a person would, so it also works in code
 * boxes that take one digit each (many banking apps).
 *
 * Pasting the whole code into such a box fails: the box keeps one digit (or the app clears it)
 * and moves the focus on, so the other boxes stay empty. Instead the first digit is typed and
 * the typer waits. If the app moves to the next box, the keyboard is given a new field
 * ([onNewField]) and the next digit goes there, and so on. If the field keeps the focus, it is
 * an ordinary box and the rest is typed straight after [WAIT_MS].
 *
 * [type] puts one character into the field that has the focus now; [later] runs a job after a
 * delay on the main thread.
 */
class OtpTyper(
    private val type: (Char) -> Unit,
    private val later: (Long, () -> Unit) -> Unit,
    private val now: () -> Long,
) {
    private var rest = ""
    private var app = ""
    private var startedAt = 0L
    /** Bumped on every step, so a job that was overtaken does nothing. */
    private var step = 0

    val typing: Boolean get() = rest.isNotEmpty()

    fun start(code: String, packageName: String) {
        rest = code
        app = packageName
        startedAt = now()
        typeNext()
    }

    /** The keyboard was given a field (focus moved to the next box, or the app restarted the input). */
    fun onNewField(packageName: String) {
        if (rest.isEmpty()) return
        if (packageName != app || now() - startedAt > GIVE_UP_MS) { stop(); return }
        val s = ++step
        // Let the new box settle (some apps select or clear it as it gains the focus).
        later(SETTLE_MS) { if (s == step) typeNext() }
    }

    fun stop() {
        rest = ""
        step++
    }

    private fun typeNext() {
        if (rest.isEmpty()) return
        val c = rest[0]
        rest = rest.substring(1)
        if (rest.isNotEmpty()) {
            // Still the same field after a while: an ordinary box, so the rest goes in now. Set
            // before typing, so a new field that comes while the digit goes in cancels it.
            val s = ++step
            later(WAIT_MS) {
                if (s == step) {
                    val all = rest
                    stop()
                    all.forEach(type)
                }
            }
        }
        type(c)
    }

    companion object {
        /** How long a box gets to pass the focus on after a digit (the app, Android and the keyboard all take part). */
        const val WAIT_MS = 400L
        const val SETTLE_MS = 40L
        /** A code still being typed after this long has lost its place: stop. */
        const val GIVE_UP_MS = 8_000L
    }
}
