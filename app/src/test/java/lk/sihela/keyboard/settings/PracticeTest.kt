package lk.sihela.keyboard.settings

import lk.sihela.keyboard.translit.Singlish
import org.junit.Assert.assertEquals
import org.junit.Test

class PracticeTest {
    /** The onboarding practice only works if typing the hint really makes the word. */
    @Test fun everyPracticeWordComesOutRight() {
        for ((latin, sinhala) in Practice.WORDS) assertEquals(latin, sinhala, Singlish.toSinhala(latin))
    }

    @Test fun theCheatSheetIsRight() {
        for ((latin, sinhala) in Practice.CHEATS) assertEquals(latin, sinhala, Singlish.toSinhala(latin))
    }
}
