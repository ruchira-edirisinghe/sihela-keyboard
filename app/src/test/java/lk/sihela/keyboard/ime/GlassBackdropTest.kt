package lk.sihela.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassBackdropTest {
    @Test fun flatColourStaysTheSame() {
        val c = 0xFF2A3640.toInt()
        val px = IntArray(12 * 7) { c }
        GlassBackdrop.blur(px, 12, 7, 3)
        px.forEach { assertEquals(c, it) }
    }

    @Test fun aBrightSpotSpreadsAndKeepsItsLight() {
        val w = 9
        val h = 9
        val px = IntArray(w * h) { 0xFF000000.toInt() }
        px[4 * w + 4] = 0xFFFFFFFF.toInt()
        GlassBackdrop.blur(px, w, h, 1)
        val red = px.map { (it shr 16) and 0xFF }
        // The spot is now a 3 × 3 patch, each a ninth as bright; the rest stays black.
        assertEquals(255 / 9, red[4 * w + 4])
        assertEquals(255 / 9, red[3 * w + 3])
        assertEquals(0, red[2 * w + 2])
        assertTrue(px.all { it ushr 24 == 0xFF })
    }
}
