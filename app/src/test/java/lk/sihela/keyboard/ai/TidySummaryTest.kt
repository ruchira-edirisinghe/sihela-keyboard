package lk.sihela.keyboard.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class TidySummaryTest {
    @Test fun onePointIsAPlainSentence() {
        assertEquals("School trip moved to Friday.", MlKitWritingEngine.tidySummary("* School trip moved to Friday.\n"))
    }

    @Test fun severalPointsGetBullets() {
        assertEquals(
            "• Trip moved to Friday.\n• Bring lunch.\n• Sign the form.",
            MlKitWritingEngine.tidySummary("* Trip moved to Friday.\n* Bring lunch.\n\n- Sign the form."),
        )
    }

    @Test fun textWithoutMarkersIsKept() {
        assertEquals("Trip moved to Friday.", MlKitWritingEngine.tidySummary("  Trip moved to Friday.  "))
    }
}
