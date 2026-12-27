package com.karelisio.astre.sky

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BearingTest {
    private val view = Viewpoint().apply { resize(1080f, 2400f) }
    private val pilot = Pilot(view)

    /** On vise (azimut, hauteur), l'astre est ailleurs ; angles en degrés. */
    private fun bearing(azimuth: Float, altitude: Float, toAzimuth: Float, toAltitude: Float, roll: Float = 0f): Bearing {
        pilot.look(azimuth, altitude, roll)
        val a = toAzimuth / DEGREES
        val h = toAltitude / DEGREES
        return Bearing().apply { aim(view.axes, sin(a) * cos(h), cos(a) * cos(h), sin(h)) }
    }

    @Test
    fun `gauche, droite, haut et bas`() {
        assertEquals("encore 40° vers la droite", bearing(180f, 0f, 220f, 0f).words())
        assertEquals("encore 40° vers la gauche", bearing(180f, 0f, 140f, 0f).words())
        assertEquals("encore 30° vers le haut", bearing(180f, 10f, 180f, 40f).words())
        assertEquals("encore 12° vers le bas", bearing(90f, 22f, 90f, 10f).words())
        assertEquals("encore 45° vers la gauche et un peu plus haut", bearing(180f, 5f, 140f, 25f).words())
        assertEquals(0f, bearing(180f, 0f, 220f, 0f).arrow, .01f)
        assertEquals(-PI.toFloat() / 2, bearing(180f, 10f, 180f, 40f).arrow, .01f)
    }

    @Test
    fun `en passant par le nord`() {
        val east = bearing(350f, 0f, 20f, 0f)
        assertEquals(30f, east.distance, .01f)
        assertEquals("encore 30° vers la droite", east.words())
        assertEquals("encore 30° vers la gauche", bearing(10f, 0f, 340f, 0f).words())
    }

    @Test
    fun `derriere soi, on se retourne`() {
        assertEquals("derrière toi, tourne-toi par la droite", bearing(0f, 20f, 170f, 20f).words())
        assertEquals("derrière toi, tourne-toi par la gauche", bearing(0f, 20f, 190f, 20f).words())
        val opposite = bearing(90f, 0f, 270f, 0f)
        assertEquals(180f, opposite.distance, .1f)
        assertEquals(0f, opposite.arrow, .05f)
        // La flèche indique le côté, pas le ciel au-dessus de la tête.
        assertTrue(kotlin.math.abs(sin(bearing(0f, 20f, 170f, 20f).arrow)) < .5f)
    }

    @Test
    fun `telephone penche, la fleche suit l'ecran et les mots suivent l'horizon`() {
        val tilted = bearing(180f, 0f, 220f, 0f, roll = 30f)
        assertEquals("encore 40° vers la droite", tilted.words())
        // L'astre se projette sur l'écran du côté que montre la flèche.
        val a = 200f / DEGREES
        view.project(sin(a), cos(a), 0f)
        assertEquals(kotlin.math.atan2(view.y - view.centerY, view.x - view.centerX), tilted.arrow, .02f)
    }

    @Test
    fun `verrouillage plus fin en zoomant, avec de la marge pour en sortir`() {
        assertEquals(2.25f, lockAngle(75f, false), .01f)
        assertTrue(lockAngle(75f, true) > 1.5f * lockAngle(75f, false))
        assertTrue(lockAngle(5f, false) < .5f)
    }
}
