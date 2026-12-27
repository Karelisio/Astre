package com.karelisio.astre.sky

import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.TestCatalog
import com.karelisio.astre.astro.star
import com.karelisio.astre.ui.Approach
import com.karelisio.astre.ui.Dipper
import com.karelisio.astre.ui.HourTicks
import com.karelisio.astre.ui.flightPath
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val FRAME = 1 / 120f

/** Les règles des grands gestes : ordre du tracé, hystérésis, cadence des tics, filé et voyages. */
class MovementTest {
    @Test
    fun `la plume part de la plus brillante et suit les branches ensemble`() {
        // Un Y : 0 est au bout d'une branche, 3 est le nœud.
        val tracing = Tracing(arrayOf(intArrayOf(0, 3, 1), intArrayOf(3, 2))) { a, b -> if (minOf(a, b) == 2) 2f else 1f }
        assertArrayEquals(intArrayOf(0, 1, 2, 3), tracing.stars)
        assertArrayEquals(floatArrayOf(0f, 2 / 3f, 1f, 1 / 3f), tracing.reached, 1e-6f)
        assertEquals("les deux branches partent en même temps", tracing.start[1], tracing.start[2], 1e-6f)
        assertEquals(3f, tracing.longest, 1e-6f)
        assertEquals(0f, tracing.share(1, .2f), 0f)
        assertEquals(.5f, tracing.share(1, .5f), 1e-5f)
        assertEquals(1f, tracing.share(1, .9f), 0f)
    }

    @Test
    fun `une boucle se referme des deux cotes, un morceau a part demarre aussitot`() {
        // Un carré 0-1-2-3, et un trait 4-5 qui n'y touche pas, écrit à l'envers.
        val tracing = Tracing(arrayOf(intArrayOf(0, 1, 2, 3, 0), intArrayOf(5, 4))) { _, _ -> 1f }
        val reached = tracing.stars.zip(tracing.reached.asIterable()).toMap()
        assertEquals(reached[1], reached[3])
        assertTrue(reached.getValue(2) > reached.getValue(1))
        assertEquals(0f, reached.getValue(4), 0f)
        assertTrue(tracing.backward[4])
        assertTrue("le dernier trait de la boucle part de 0", tracing.backward[2] && tracing.backward[3])
    }

    @Test
    fun `chaque constellation se trace en entier`() {
        for (constellation in TestCatalog.constellations) {
            val tracing = Tracing(constellation.lines) { a, b -> TestCatalog.separation(a, b) }
            assertTrue(constellation.name, tracing.reached.all { it in 0f..1f } && tracing.start.indices.all { tracing.share(it, 1f) > .999f && tracing.share(it, 0f) == 0f })
        }
    }

    @Test
    fun `une constellation ne s'allume qu'en restant, ne s'eteint qu'en s'eloignant`() {
        val focus = Focus()
        fun look(centre: Int, seconds: Float) = repeat((seconds / FRAME).toInt()) { focus.advance(centre, FRAME) }
        look(3, Focus.DWELL * .8f)
        assertEquals(-1, focus.current)
        look(3, Focus.DWELL * .4f)
        assertEquals(3, focus.current)
        // La main tremble à la frontière : rien ne bouge.
        repeat(20) {
            look(7, .15f)
            look(3, .15f)
            assertEquals(3, focus.current)
        }
        look(-1, Focus.LEAVE * .8f)
        assertEquals(3, focus.current)
        look(-1, Focus.LEAVE * .4f)
        assertEquals(-1, focus.current)
        look(3, 1f)
        look(7, Focus.DWELL * 1.2f)
        assertEquals(7, focus.current)
    }

    @Test
    fun `les tics se rapprochent, jamais en continu, jamais a l'arret`() {
        val approach = Approach()
        var nanos = 0L
        val ticks = ArrayList<Long>()
        fun hold(seconds: Float, distance: (Float) -> Float) = repeat((seconds / FRAME).toInt()) {
            nanos += (FRAME * 1e9f).toLong()
            if (approach.advance(distance(it * FRAME), nanos)) ticks += nanos
        }
        hold(3f) { 90f - 29.5f * it }
        val gaps = ticks.zipWithNext { a, b -> b - a }
        assertTrue("${ticks.size}", ticks.size in 10..22)
        assertTrue(gaps.all { it >= Approach.SHORTEST })
        assertTrue(gaps.zipWithNext().all { (a, b) -> b <= a + 10_000_000 })
        ticks.clear()
        // Immobile, tremblante, ou qui s'éloigne : silence.
        hold(2f) { 20f }
        hold(2f) { 20f + .3f * (it * 40 % 2) }
        hold(2f) { 20f + 20 * it }
        assertTrue("${ticks.size}", ticks.size <= 1)
        // Un mouvement brusque ne fait pas une rafale.
        ticks.clear()
        hold(.1f) { 60f - 580 * it }
        assertTrue(ticks.size <= 2)
    }

    @Test
    fun `un tic par heure franchie, dans les deux sens`() {
        fun at(hour: Int, minute: Int) = ZonedDateTime.of(2027, 1, 15, hour, minute, 0, 0, ZoneId.systemDefault()).toInstant().toEpochMilli()
        val ticks = HourTicks(at(20, 50))
        assertFalse(ticks.crossed(at(20, 57)))
        assertTrue(ticks.crossed(at(21, 3)))
        assertFalse(ticks.crossed(at(21, 40)))
        assertTrue("en arrière", ticks.crossed(at(20, 55)))
        assertTrue("plusieurs heures d'un coup : un seul tic", ticks.crossed(at(23, 30)))
        assertFalse(ticks.crossed(at(23, 31)))
        // Le doigt tremble sur l'heure ronde.
        var count = 0
        for (i in 0 until 50) if (ticks.crossed(at(22, 0) + if (i % 2 == 0) 40_000 else -40_000)) count++
        assertEquals(0, count)
    }

    @Test
    fun `le voyage part et arrive sans a-coup, et garde son elan`() {
        val glide = Glide()
        glide.aim(100.0, 2f)
        var last = 0.0
        var fastest = 0.0
        var jolt = 0.0
        var before = 0.0
        while (glide.moving) {
            glide.advance(FRAME)
            assertTrue(glide.value >= last - 1e-9)
            jolt = maxOf(jolt, abs(glide.speed - before))
            before = glide.speed
            fastest = maxOf(fastest, glide.speed)
            last = glide.value
        }
        assertEquals(100.0, glide.value, 1e-9)
        assertEquals(1.875 * 50, fastest, .1)
        assertTrue("saut de vitesse $jolt", jolt < .05 * fastest)
        // Relancé en pleine course.
        glide.aim(0.0, 2f)
        repeat(100) { glide.advance(FRAME) }
        val speed = glide.speed
        glide.aim(50.0, 2f)
        glide.advance(1e-4f)
        assertEquals(speed, glide.speed, .5)
    }

    @Test
    fun `un long voyage ne montre qu'un tour et quart`() {
        for (turns in listOf(.3, 1.2, 1.3, 7.5, 4000.1)) for (sign in listOf(1, -1)) {
            val seen = shortened(sign * turns, 1.0)
            assertTrue("$turns", abs(seen) <= 1.25 + 1e-9 && seen * sign > 0)
            assertEquals("même arrivée", 0.0, (sign * turns - seen).let { it - Math.rint(it) }, 1e-6)
        }
        // Le retard disparaît à l'arrivée, sans que la vitesse saute.
        val cycle = Cycle(Cycle.DAY)
        cycle.aim(60.3 * Cycle.DAY, 3f)
        repeat((3.1f / FRAME).toInt()) { cycle.advance(FRAME) }
        assertEquals(0.0, cycle.lag, 0.0)
        assertEquals(0.0, cycle.speed, 0.0)
    }

    private val view = Viewpoint().apply { resize(1233f, 2673f) }

    /** Longueur du filé d'une étoile, en pixels. */
    private fun trail(speed: Float, star: Int): Float {
        val now = Instant.parse("2027-01-15T21:30:00Z")
        val sky = Sky(now, Grenoble)
        val mesh = SkyMesh(TestCatalog, Relief(), 3f, false)
        Pilot(view).look(sky.azimuth(TestCatalog.directions, star), sky.altitude(TestCatalog.directions, star))
        mesh.sweep = speed * EXPOSURE
        mesh.aim(view, sky, 6.6f)
        mesh.streaks.clear()
        val d = TestCatalog.directions
        mesh.streak(view, d[3 * star], d[3 * star + 1], d[3 * star + 2], view.centerX, view.centerY, 2f, 1f, 0)
        val v = mesh.streaks.vertices
        return (0 until mesh.streaks.count).sumOf { hypot(v[12 * it + 4] - v[12 * it], v[12 * it + 5] - v[12 * it + 1]).toDouble() }.toFloat()
    }

    @Test
    fun `le file est long comme la vitesse, nul a l'arret et au pole`() {
        val rigel = star("Rigel")
        val slow = trail(.5f, rigel)
        assertEquals("deux fois plus vite, deux fois plus long", 2f, trail(1f, rigel) / slow, .03f)
        assertEquals(slow, trail(-.5f, rigel), .03f * slow)
        assertEquals(0f, trail(0f, rigel), 0f)
        assertTrue(trail(1f, star("Étoile polaire")) < .03f * trail(1f, rigel))
    }

    @Test
    fun `l'astre quitte sa place exacte et se pose exactement`() {
        fun at(way: Float) = floatArrayOf(300f, 700f, 40f).also { flightPath(way, 900f, 1500f, 800f, it) }
        assertArrayEquals(floatArrayOf(300f, 700f, 40f), at(0f), 1e-3f)
        assertArrayEquals(floatArrayOf(900f, 1500f, 800f), at(1f), .1f)
        val steps = (0..100).map { at(it / 100f) }
        assertTrue(steps.zipWithNext().all { (a, b) -> b[0] >= a[0] && b[1] >= a[1] && b[2] >= a[2] })
    }

    /** L'accueil dessine la Grande Ourse sans charger le catalogue. */
    @Test
    fun `la Grande Ourse de l'accueil est la vraie`() {
        val stars = listOf("Alkaïd", "Mizar", "Alioth", "Mégrez", "Phecda", "Mérak", "Dubhe", "Étoile polaire").map(::star)
        // Les distances à l'écran suivent les vraies séparations, à la déformation près de la projection.
        val scale = TestCatalog.separation(stars[0], stars[6]) / (Dipper[0] - Dipper[6]).getDistance()
        for (i in stars.indices) for (j in 0 until i) {
            assertEquals("$i-$j", TestCatalog.separation(stars[i], stars[j]), (Dipper[i] - Dipper[j]).getDistance() * scale, .035f * TestCatalog.separation(stars[0], stars[6]))
        }
        // Tout droit depuis Merak par Dubhe, cinq fois plus loin.
        val (merak, dubhe, pole) = Dipper.drop(5)
        val step = dubhe - merak
        val rest = pole - dubhe
        assertEquals(5f, rest.getDistance() / step.getDistance(), .5f)
        assertTrue(abs(step.x * rest.y - step.y * rest.x) / step.getDistance() / rest.getDistance() < .12f)
    }

    @Test
    fun `les nouveaux gestes n'allouent rien`() {
        val threads = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val sky = Sky(Instant.parse("2027-01-15T21:30:00Z"), Grenoble)
        val mesh = SkyMesh(TestCatalog, Relief(), 3f, false)
        val glide = Glide()
        val cycle = Cycle(Cycle.DAY)
        val focus = Focus()
        val approach = Approach()
        val path = FloatArray(3)
        val tracing = Tracing(TestCatalog.constellations.first { it.symbol == "Ori" }.lines) { a, b -> TestCatalog.separation(a, b) }
        Pilot(view).look(180f, 40f)
        var light = 0f
        fun frame(i: Int) {
            // Filé, onde, ciel qui se peuple et astre parti, tout à la fois.
            mesh.sweep = .1f + i % 100 * .001f
            mesh.peopled = .5f + i % 50 * .01f
            mesh.gone = 3
            mesh.left = .5f
            if (!mesh.wave.running) mesh.wave.start(0f, .7f, .7f)
            mesh.wave.advance(FRAME)
            mesh.aim(view, sky, 6.6f)
            mesh.prepare(view, sky, 1f, 0f, 0f, 0f)
            if (!glide.moving) glide.aim(i.toDouble(), 1f)
            glide.advance(FRAME)
            cycle.advance(FRAME)
            focus.advance(i / 60 % 5, FRAME)
            approach.advance(i % 90f, i * 8_000_000L)
            for (link in tracing.start.indices) light += tracing.share(link, i % 100 / 100f)
            path[2] = 40f
            flightPath(i % 100 / 100f, 900f, 1500f, 800f, path)
        }
        repeat(6000) { frame(it) }
        val bytes = threads.getThreadAllocatedBytes(Thread.currentThread().id)
        val before = System.nanoTime()
        repeat(1000) { frame(it) }
        val micros = (System.nanoTime() - before) / 1e6
        assertEquals(0, (threads.getThreadAllocatedBytes(Thread.currentThread().id) - bytes) / 1000)
        println("TEMPS image, tous effets : %.0f µs, %d tronçons".format(micros, mesh.streaks.count))
        assertTrue(light > 0 && mesh.streaks.count > 100)
    }
}
