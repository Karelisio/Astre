package com.karelisio.astre.sky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AtmosphereTest {
    private val atmosphere = Atmosphere()

    /** Couleur r, v, b ; `away` : azimut par rapport au Soleil, de 0 à 180. `row` : 0 à l'horizon, 31 au zénith. */
    private fun light(sunAltitude: Float, away: Int, row: Int): List<Float> {
        val grid = FloatArray(3 * Atmosphere.WIDTH * Atmosphere.HEIGHT)
        atmosphere.fill(sunAltitude, grid)
        assertTrue("$sunAltitude", grid.all { it.isFinite() && it >= 0 })
        val at = 3 * (row * Atmosphere.WIDTH + away * (Atmosphere.WIDTH - 1) / 180)
        return grid.slice(at..at + 2)
    }

    @Test
    fun `bleu le jour, orange au coucher, bleu a l'heure bleue, noir la nuit`() {
        light(50f, 90, 31).let { (r, _, b) -> assertTrue("jour $r $b", b > 2.5 * r) }
        light(1f, 0, 1).let { (r, _, b) -> assertTrue("coucher $r $b", r > 2 * b) }
        light(-5f, 90, 31).let { (r, g, b) -> assertTrue("heure bleue $r $g $b", b > 2 * r && b > 1.5 * g) }
        assertEquals(0f, light(-25f, 0, 1).max(), 0f)
        assertEquals(0f, light(-60f, 0, 1).max(), 0f)
    }

    @Test
    fun `le Soleil rougit en descendant`() {
        val high = FloatArray(3).also { atmosphere.tint(60f, it) }
        val low = FloatArray(3).also { atmosphere.tint(0f, it) }
        assertTrue(high[2] > .7f)
        assertTrue(low[0] == 1f && low[2] < .2f)
    }
}
