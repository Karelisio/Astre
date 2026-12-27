package com.karelisio.astre.sky

import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val WIDTH = 1080f
private const val HEIGHT = 2400f

/** Un module courant : 6,81 mm sur un capteur de 9,8 × 7,3 mm et 4080 × 3072 pixels, soit 71,5° sur son grand côté. */
private fun lens(imageWidth: Int = 1920, imageHeight: Int = 1080, active: Pair<Int, Int> = 4080 to 3072, zooms: ClosedFloatingPointRange<Float> = 1f..10f) =
    Lens(6.81f, 9.8f, 4080, active.first, active.second, imageWidth, imageHeight, zooms)

class LensTest {
    private val view = Viewpoint().apply { resize(WIDTH, HEIGHT) }

    private fun direction(azimuth: Float, altitude: Float) = floatArrayOf(
        sin(azimuth / DEGREES) * cos(altitude / DEGREES), cos(azimuth / DEGREES) * cos(altitude / DEGREES), sin(altitude / DEGREES),
    )

    @Test
    fun `le champ vient de la focale, du capteur et du rognage`() {
        // Le grand côté du capteur couvre le grand côté de l'écran, quelle que soit la définition de l'image.
        val whole = 2 * atan(9.8f / 2 / 6.81f) * DEGREES
        assertEquals(71.5f, whole, .1f)
        assertEquals(whole, lens().field(WIDTH, HEIGHT, 1f), .01f)
        assertEquals(whole, lens(1440, 1080).field(WIDTH, HEIGHT, 1f), .01f)
        // Une image carrée perd un quart du grand côté : 3072 pixels sur 4080.
        assertEquals(2 * atan(tan(whole / 2 / DEGREES) * 3072 / 4080) * DEGREES, lens(1080, 1080).field(WIDTH, HEIGHT, 1f), .01f)
        // Un capteur dont seule une moitié sert, au centre : même focale, moitié moins de large.
        assertEquals(2 * atan(tan(whole / 2 / DEGREES) / 2) * DEGREES, lens(active = 2040 to 1536).field(WIDTH, HEIGHT, 1f), .01f)
        // Écran couché, image droite : rien ne change. Écran large et image debout : c'est la hauteur du capteur qui borde.
        assertEquals(whole, lens().apply { turned = false }.field(HEIGHT, WIDTH, 1f), .01f)
        assertEquals(2 * atan(tan(whole / 2 / DEGREES) * 1080 / 1920) * DEGREES, lens().field(HEIGHT, WIDTH, 1f), .01f)
        // Écran presque carré : l'image déborde en longueur.
        assertEquals(2 * atan(tan(whole / 2 / DEGREES) * 1080 / 1920 * 1.2f) * DEGREES, lens().field(2000f, 2400f, 1f), .01f)
        // Deux fois plus gros, deux fois moins de tangente.
        assertEquals(tan(whole / 2 / DEGREES) / 2, tan(lens().field(WIDTH, HEIGHT, 2f) / 2 / DEGREES), 1e-4f)
    }

    @Test
    fun `le zoom reste dans ce que l'appareil et le ciel savent montrer`() {
        assertEquals(1f, lens().limit(.3f, WIDTH, HEIGHT), 0f)
        assertEquals(10f, lens().limit(40f, WIDTH, HEIGHT), 0f)
        val wide = lens(zooms = .3f..100f)
        assertEquals(MAX_FIELD, wide.field(WIDTH, HEIGHT, wide.limit(.1f, WIDTH, HEIGHT)), .01f)
        assertEquals(MIN_FIELD, wide.field(WIDTH, HEIGHT, wide.limit(100f, WIDTH, HEIGHT)), .01f)
    }

    @Test
    fun `un angle connu tombe au bon pixel de l'image`() {
        val immersion = Immersion(view)
        val pilot = Pilot(view)
        view.field = 75f
        immersion.lens = lens()
        immersion.advance(0f, false)
        assertEquals(1f, immersion.amount, 0f)
        // Focale de l'image à l'écran, comptée à la main : 6,81 mm, 4080 pixels pour 9,8 mm, 4080 pixels étalés sur 2400.
        val focal = 6.81f / 9.8f * 2400
        pilot.look(180f, 0f)
        for (altitude in listOf(-30f, 0f, 10f, 25f, 35f)) for (azimuth in listOf(168f, 180f, 190f)) {
            val d = direction(azimuth, altitude)
            assertTrue(view.project(d[0], d[1], d[2]))
            val turn = tan((azimuth - 180) / DEGREES)
            assertEquals(WIDTH / 2 + focal * turn, view.x, .5f)
            assertEquals(HEIGHT / 2 - focal * tan(altitude / DEGREES) / cos((azimuth - 180) / DEGREES), view.y, .5f)
        }
        assertFalse(view.project(0f, 1f, 0f))

        // Aller et retour, partout sur l'écran, penché ou non.
        val out = FloatArray(3)
        for (roll in listOf(0f, 40f)) for (x in listOf(0f, 540f, 1080f)) for (y in listOf(0f, 900f, 2400f)) {
            pilot.look(217f, 50f, roll)
            view.unproject(x, y, out)
            assertEquals(1f, hypot(hypot(out[0], out[1]), out[2]), 1e-5f)
            assertTrue(view.project(out[0], out[1], out[2]))
            assertEquals(x, view.x, .5f)
            assertEquals(y, view.y, .5f)
        }

        immersion.pinch(2f)
        immersion.advance(0f, false)
        val d = direction(190f, 0f)
        pilot.look(180f, 0f)
        view.project(d[0], d[1], d[2])
        assertEquals(WIDTH / 2 + 2 * focal * tan(10 / DEGREES), view.x, .5f)

        // En sortant, le ciel dessiné retrouve son champ et sa projection.
        immersion.lens = null
        immersion.advance(0f, false)
        assertEquals(75f, view.field, .001f)
        assertEquals(1f, view.bend, 0f)
    }

    @Test
    fun `ce qu'aurait coute la projection stereographique`() {
        view.field = lens().field(WIDTH, HEIGHT, 1f)
        Pilot(view).look(180f, 0f)
        var worst = 0f
        for (altitude in 0..35) {
            view.bend = 1f
            val d = direction(180f, altitude.toFloat())
            view.project(d[0], d[1], d[2])
            val y = view.y
            view.bend = 0f
            view.project(d[0], d[1], d[2])
            worst = maxOf(worst, abs(view.y - y) / (view.scale / DEGREES))
        }
        println("INFO écart stéréographique/rectiligne à champ égal : %.2f° au pire, pour un champ de %.1f°".format(worst, view.field))
        assertTrue(worst > .5f)
    }

    @Test
    fun `du ciel a l'image, tout glisse sans saut`() {
        val immersion = Immersion(view)
        view.field = 100f
        immersion.lens = lens()
        var field = 100f
        repeat(100) {
            immersion.advance(1 / 120f, true)
            assertTrue(view.field <= field + 1e-3f && field - view.field < 2)
            field = view.field
        }
        assertEquals(1f, immersion.amount, 0f)
        assertEquals(lens().field(WIDTH, HEIGHT, 1f), field, .01f)
        // Quitter à mi-chemin puis revenir garde le champ d'avant.
        immersion.lens = null
        repeat(20) { immersion.advance(1 / 120f, true) }
        immersion.lens = lens()
        repeat(100) { immersion.advance(1 / 120f, true) }
        immersion.lens = null
        repeat(100) { immersion.advance(1 / 120f, true) }
        assertEquals(100f, view.field, .001f)
    }

    /** Orientation d'un téléphone qui vise cette direction, penché de `roll`. */
    private fun phone(azimuth: Float, altitude: Float, roll: Float) = floatArrayOf(0f, 0f, 0f, 1f).also {
        turnBefore(it, 2, -azimuth)
        turnBefore(it, 0, 90 + altitude)
        turnBefore(it, 2, roll)
    }

    @Test
    fun `le doigt recale le ciel sans quitter le suivi`() {
        // Couché dans un écran resté debout, loin du centre, l'étoile traîne un peu derrière le doigt.
        for ((roll, slack) in listOf(0f to 14f, 25f to 14f, -90f to 35f)) {
            val pilot = Pilot(view, animate = false)
            view.bend = 0f
            view.field = 70f
            val phone = phone(200f, 30f, roll)
            pilot.follow()
            pilot.advance(.01f, phone)
            val star = FloatArray(3)
            view.unproject(400f, 1000f, star)
            var x = 400f
            var y = 1000f
            repeat(20) {
                pilot.align(x, y, x + 12, y - 9)
                x += 12
                y -= 9
                pilot.advance(.01f, phone)
            }
            assertTrue(pilot.following && pilot.corrected)
            view.project(star[0], star[1], star[2])
            // L'étoile est restée sous le doigt.
            assertEquals("roulis $roll", x, view.x, slack)
            assertEquals("roulis $roll", y, view.y, slack)
            val azimuth = view.azimuth
            val altitude = view.altitude
            assertTrue(hypot(azimuth - 200, altitude - 30) > 4)
            // L'écart d'azimut reste le même ailleurs, et le roulis du téléphone est respecté.
            pilot.advance(.01f, phone(290f, 30f, roll))
            assertEquals(azimuth + 90, view.azimuth, .05f)
            assertEquals(altitude, view.altitude, .05f)
            pilot.realign()
            assertFalse(pilot.corrected)
            pilot.advance(.01f, phone)
            assertEquals(200f, view.azimuth, .05f)
            assertEquals(30f, view.altitude, .05f)
        }
    }

    @Test
    fun `au zenith, la correction ne fait pas sauter le ciel`() {
        val pilot = Pilot(view, animate = false)
        view.bend = 0f
        pilot.follow()
        pilot.advance(.01f, phone(180f, 30f, 0f))
        repeat(10) { pilot.align(540f, 1200f, 540f, 1260f) }
        val before = view.axes.copyOf()
        var jump = 0f
        for (i in 0..200) {
            // Le téléphone passe par-dessus la tête.
            pilot.advance(.01f, phone(180f, 80 + i * .1f, 0f))
            if (i > 0) jump = maxOf(jump, view.axes.indices.maxOf { abs(view.axes[it] - before[it]) })
            view.axes.copyInto(before)
        }
        assertTrue("saut de $jump", jump < .02f)
    }
}
