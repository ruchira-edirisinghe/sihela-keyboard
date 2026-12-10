package lk.sihela.keyboard.ime

import org.junit.Assert.assertTrue
import org.junit.Test

class KeySoundsTest {
    @Test fun everyPackMakesAShortAudibleSound() {
        for ((id, _) in KeySounds.PACKS.filter { it.first != KeySounds.SYSTEM }) {
            for (big in listOf(false, true)) {
                val s = KeySounds.synth(id, big)
                assertTrue(id, s.size in 500..3000) // 20-130 ms at 22 kHz
                assertTrue(id, s.maxOf { kotlin.math.abs(it) } > 0.05f)
                assertTrue(id, s.none { it.isNaN() })
            }
        }
    }
}
