package lk.sihela.keyboard.otp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** One-digit code boxes (banking apps) and ordinary fields both get the whole code. */
class OtpTyperTest {
    private var clock = 0L
    private val jobs = ArrayList<Pair<Long, () -> Unit>>()

    /** Runs the waiting jobs due by [ms] from now, in time order. */
    private fun advance(ms: Long) {
        val until = clock + ms
        while (true) {
            val next = jobs.filter { it.first <= until }.minByOrNull { it.first } ?: break
            jobs.remove(next)
            clock = next.first
            next.second()
        }
        clock = until
    }

    private fun typer(type: (Char) -> Unit) =
        OtpTyper(type, later = { ms, job -> jobs += (clock + ms) to job }, now = { clock })

    @Test fun boxesThatMoveTheFocusGetOneDigitEach() {
        val boxes = Array(6) { StringBuilder() }
        var focused = 0
        lateinit var t: OtpTyper
        t = typer { c ->
            // A one-digit box: keeps the digit and moves on, as the banking apps do.
            boxes[focused].setLength(0); boxes[focused].append(c)
            if (focused < 5) { focused++; t.onNewField("bank") }
        }
        t.start("482913", "bank")
        advance(2_000)
        assertEquals(listOf("4", "8", "2", "9", "1", "3"), boxes.map { it.toString() })
        assertFalse(t.typing)
    }

    @Test fun focusThatMovesALittleLateStillWorks() {
        val boxes = Array(4) { StringBuilder() }
        var focused = 0
        lateinit var t: OtpTyper
        t = typer { c ->
            boxes[focused].append(c)
            if (focused < 3) jobs += (clock + 150) to { focused++; t.onNewField("bank") }
        }
        t.start("7051", "bank")
        advance(3_000)
        assertEquals(listOf("7", "0", "5", "1"), boxes.map { it.toString() })
    }

    @Test fun anOrdinaryFieldGetsTheRestAtOnce() {
        val field = StringBuilder()
        val t = typer { field.append(it) }
        t.start("482913", "chat")
        assertEquals("4", field.toString())
        advance(OtpTyper.WAIT_MS)
        assertEquals("482913", field.toString())
        assertFalse(t.typing)
    }

    @Test fun anAppThatRestartsTheInputAfterEveryChangeStillGetsItAll() {
        val field = StringBuilder()
        lateinit var t: OtpTyper
        t = typer { c -> field.append(c); t.onNewField("chat"); t.onNewField("chat") }
        t.start("123456", "chat")
        advance(2_000)
        assertEquals("123456", field.toString())
    }

    @Test fun anotherAppStopsTheTyping() {
        val field = StringBuilder()
        val t = typer { field.append(it) }
        t.start("482913", "bank")
        t.onNewField("launcher")
        advance(2_000)
        assertEquals("4", field.toString())
        assertFalse(t.typing)
    }
}
