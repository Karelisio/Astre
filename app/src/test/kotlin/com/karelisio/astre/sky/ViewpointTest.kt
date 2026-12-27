package com.karelisio.astre.sky

import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.TestCatalog
import com.karelisio.astre.astro.star
import java.time.Instant
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private fun direction(azimuth: Float, altitude: Float): FloatArray {
    val a = azimuth / DEGREES
    val h = altitude / DEGREES
    return floatArrayOf(sin(a) * cos(h), cos(a) * cos(h), sin(h))
}

private fun Viewpoint.project(d: FloatArray) = project(d[0], d[1], d[2])

class ViewpointTest {
    private val view = Viewpoint().apply { resize(1080f, 2400f) }
    private val pilot = Pilot(view)

    @Test
    fun `projeter puis deprojeter rend la direction`() {
        val out = FloatArray(3)
        for (field in listOf(MIN_FIELD, 40f, MAX_FIELD)) for (roll in listOf(0f, -70f, 180f)) for (altitude in listOf(-80f, 0f, 35f, 89f)) {
            pilot.look(217f, altitude, roll)
            view.field = field
            for (x in listOf(0f, 540f, 1080f)) for (y in listOf(0f, 700f, 2400f)) {
                view.unproject(x, y, out)
                assertEquals(1f, hypot(hypot(out[0], out[1]), out[2]), 1e-5f)
                assertTrue(view.project(out))
                assertEquals(x, view.x, 1f)
                assertEquals(y, view.y, 1f)
            }
        }
    }

    @Test
    fun `vise la bonne direction et le bon champ`() {
        pilot.look(123f, 41f, 17f)
        assertEquals(123f, view.azimuth, .01f)
        assertEquals(41f, view.altitude, .01f)
        assertEquals(17f, view.roll, .01f)
        pilot.look(123f, 41f)
        view.field = 60f
        assertTrue(view.project(direction(123f, 71f))) // le bord haut est à un demi-champ du centre
        assertEquals(540f, view.x, .5f)
        assertEquals(0f, view.y, .5f)
        assertFalse(view.project(direction(303f, -41f)))
    }

    @Test
    fun `le ciel n'est pas un miroir`() {
        // Face au sud, l'est est à gauche ; face au nord, à droite.
        pilot.look(180f, 30f)
        view.project(direction(150f, 30f))
        assertTrue(view.x < 540)
        view.project(direction(180f, 50f))
        assertTrue(view.y < 1200)
        pilot.look(0f, 30f)
        view.project(direction(30f, 30f))
        assertTrue(view.x > 540)

        // Orion au méridien : Bételgeuse en haut à gauche, Rigel en bas à droite, le baudrier monte vers la droite.
        val sky = Sky(Instant.parse("2027-01-15T21:30:00Z"), Grenoble)
        pilot.look(180f, 40f)
        fun place(name: String): Pair<Float, Float> {
            val i = star(name)
            view.project(direction(sky.azimuth(TestCatalog.directions, i), sky.altitude(TestCatalog.directions, i)))
            return view.x to view.y
        }
        val (red, redY) = place("Bételgeuse")
        val (blue, blueY) = place("Rigel")
        assertTrue(red < blue && redY < blueY)
        val (alnitak, alnitakY) = place("Alnitak")
        val (mintaka, mintakaY) = place("Mintaka")
        assertTrue(alnitak < mintaka && alnitakY > mintakaY)
        val (sirius, siriusY) = place("Sirius")
        assertTrue(sirius < red && siriusY > blueY)
    }

    @Test
    fun `la Lune est eclairee du cote du Soleil a l'ecran`() {
        val sky = Sky(Instant.parse("2027-02-09T18:10:00Z"), Grenoble)
        val i = SolarBody.MOON.ordinal
        val azimuth = sky.azimuth(sky.directions, i)
        val altitude = sky.altitude(sky.directions, i)
        pilot.look(azimuth, altitude)
        // Un pas le long du grand cercle vers le Soleil, comme moonLight dans SkyPainter.
        val moon = direction(azimuth, altitude)
        val sun = direction(sky.azimuth(sky.directions, 0), sky.altitude(sky.directions, 0))
        view.project(FloatArray(3) { moon[it] + .001f * sun[it] })
        val angle = atan2(view.x - view.centerX, view.centerY - view.y) * DEGREES
        assertEquals(sky.moonLimbAngle(), angle, .5f)
    }

    @Test
    fun `le ciel reste sous le doigt et l'horizon droit`() {
        val out = FloatArray(3)
        for (altitude in listOf(-20f, 10f, 45f)) for (zoom in listOf(1f, 1.3f)) {
            pilot.look(200f, altitude)
            view.field = 70f
            view.unproject(300f, 900f, out)
            pilot.drag(300f, 900f, 420f, 1010f, zoom)
            view.project(out)
            assertEquals(420f, view.x, .5f)
            assertEquals(1010f, view.y, .5f)
            assertEquals(0f, view.roll, .01f)
        }
        // Un téléphone penché : le premier geste ne fait pas sauter le ciel, puis l'horizon se redresse.
        pilot.look(200f, 30f, 25f)
        view.unproject(300f, 900f, out)
        pilot.drag(300f, 900f, 300f, 900f)
        view.project(out)
        assertEquals(300f, view.x, 1f)
        assertEquals(900f, view.y, 1f)
        repeat(120) { pilot.advance(1 / 120f, null) }
        assertEquals(0f, view.roll, .01f)
    }

    @Test
    fun `l'elan ralentit et le retour au telephone est continu`() {
        pilot.look(180f, 20f)
        pilot.fling(1500f, 0f)
        val start = view.azimuth
        repeat(240) { pilot.advance(1 / 120f, null) }
        assertTrue(view.azimuth < start - 5)
        val rest = view.azimuth
        repeat(60) { pilot.advance(1 / 120f, null) }
        assertEquals(rest, view.azimuth, .05f)

        val phone = floatArrayOf(0f, 0f, 0f, 1f)
        turnBefore(phone, 2, -300f)
        turnBefore(phone, 0, 90 + 60f)
        turnBefore(phone, 2, 12f)
        pilot.follow()
        var previous = view.axes.copyOf()
        var fastest = 0f
        repeat(360) {
            pilot.advance(1 / 120f, phone)
            val step = (6..8).maxOf { i -> abs(view.axes[i] - previous[i]) } * DEGREES
            fastest = maxOf(fastest, step)
            previous = view.axes.copyOf()
        }
        assertTrue("$fastest", fastest < 4) // jamais de saut
        assertEquals(300f, view.azimuth, .1f)
        assertEquals(60f, view.altitude, .1f)
        assertEquals(12f, view.roll, .1f)
    }

    @Test
    fun `quaternions des capteurs Android`() {
        // Téléphone à plat, écran vers le ciel, haut vers le nord : le dos vise le sol.
        view.orient(floatArrayOf(0f, 0f, 0f, 1f))
        assertEquals(-90f, view.altitude, .1f)
        assertArrayEquals(floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f), view.axes.copyOf(6), 1e-6f)
        // Redressé de 90° : le dos vise le nord, à l'horizon.
        val upright = floatArrayOf(0f, 0f, 0f, 1f).also { turnBefore(it, 0, 90f) }
        view.orient(upright)
        assertEquals(0f, view.altitude, .1f)
        assertEquals(0f, (view.azimuth + 180) % 360 - 180, .1f)
        // Couché sur le côté gauche, affichage tourné d'un quart (ROTATION_90) : l'horizon reste droit.
        val side = upright.copyOf().also { turnBefore(it, 2, -90f) }
        turnBefore(side, 2, 90f * 1)
        view.orient(side)
        assertEquals(0f, view.roll, .1f)
    }
}
