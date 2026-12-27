package com.karelisio.astre.sky

import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Orbit2024
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.TestCatalog
import com.karelisio.astre.astro.star
import java.lang.management.ManagementFactory
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SkyMeshTest {
    private val relief = Relief()
    private val mesh = SkyMesh(TestCatalog, relief, 3f, false)
    private val view = Viewpoint().apply { resize(1233f, 2673f) }
    private val pilot = Pilot(view)
    private val now = Instant.parse("2027-01-15T21:30:00Z")
    private val millis = now.toEpochMilli()
    private val sky = Sky(now, Grenoble)

    private fun prepare(faintest: Float) {
        sky.orient(millis, Grenoble)
        mesh.aim(view, sky, faintest)
        mesh.prepare(view, sky, 1f, 0f, 0f, 0f)
    }

    @Test
    fun `plus d'etoiles en zoomant, aucune le jour`() {
        pilot.look(180f, 40f)
        view.field = 75f
        prepare(6.6f)
        val wide = mesh.limit
        assertTrue(mesh.triangles in 100..1500)
        val belt = TestCatalog.constellations.indexOfFirst { it.symbol == "Ori" }
        assertTrue(mesh.visible[belt] > 15 && mesh.buried[belt] == 0)
        view.field = 20f
        prepare(6.6f)
        assertTrue(mesh.limit > wide)
        view.field = 75f
        prepare(faintestMagnitude(30f))
        assertEquals(0, mesh.triangles)
    }

    @Test
    fun `le doigt choisit la plus brillante, et la premiere d'une etoile double`() {
        fun touch(star: Int, dx: Float = 0f, dy: Float = 0f): Int {
            assertTrue(view.project(sky, TestCatalog.directions, star))
            return mesh.starAt(view, sky, view.x + dx, view.y + dy, 72f)
        }
        pilot.look(170f, 35f)
        view.field = 75f
        prepare(6.6f)
        val sirius = star("Sirius")
        assertEquals(sirius, touch(sirius, 40f, -30f))
        // Une voisine faible, touchée en plein, cède à Bételgeuse toute proche.
        val betelgeuse = star("Bételgeuse")
        assertEquals(betelgeuse, touch(betelgeuse, 50f))
        assertEquals(-1, mesh.starAt(view, sky, -500f, -500f, 72f))
        // Sous l'horizon, puis de jour : rien à toucher.
        assertEquals(-1, touch(star("Canopus")))
        prepare(faintestMagnitude(30f))
        assertEquals(-1, touch(sirius))

        // Alpha du Centaure, vue de Santiago du Chili.
        val santiago = Place(-33.4, -70.7)
        val south = Sky(now, santiago)
        val first = star("Alpha du Centaure")
        pilot.look(south.azimuth(TestCatalog.directions, first), south.altitude(TestCatalog.directions, first))
        mesh.aim(view, south, 6.6f)
        val near = (first + 1 until TestCatalog.size).first { other -> (0..2).sumOf { (TestCatalog.directions[3 * first + it] * TestCatalog.directions[3 * other + it]).toDouble() } > .999999 }
        assertTrue(view.project(south, TestCatalog.directions, near))
        assertEquals(first, mesh.starAt(view, south, view.x, view.y, 72f))
    }

    @Test
    fun `les montagnes ferment le tour d'horizon`() {
        val heights = relief.heights
        for (plane in 0..2) assertEquals(heights[plane], heights[3 * (Relief.SIZE - 1) + plane], .003f)
        assertTrue(heights.all { it in .004f..Relief.HIGHEST })
    }

    @Test
    fun `cout d'une image, sans allocation`() {
        val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val id = Thread.currentThread().id
        // Le dernier : la vue caméra.
        for ((field, bend) in listOf(110f to 1f, 75f to 1f, 20f to 1f, 70f to 0f)) {
            view.field = field
            view.bend = bend
            pilot.look(180f, 40f)
            repeat(3000) { prepare(6.6f) }
            val bytes = threads.getThreadAllocatedBytes(id)
            val before = System.nanoTime()
            repeat(1000) { prepare(6.6f) }
            val micros = (System.nanoTime() - before) / 1e6
            val allocated = (threads.getThreadAllocatedBytes(id) - bytes) / 1000
            println("TEMPS image, champ de %.0f° : %.0f µs, %d halos, %d octets".format(field, micros, mesh.triangles, allocated))
            assertEquals(0, allocated)
        }
        // L'ISS se recalcule à chaque image.
        val start = Instant.parse("2024-05-14T19:55:00Z").toEpochMilli()
        val pass = Sky(Instant.ofEpochMilli(start), Grenoble, Orbit2024)
        repeat(20_000) { pass.orient(start + 8L * it, Grenoble) }
        val bytes = threads.getThreadAllocatedBytes(id)
        repeat(1000) { pass.orient(start + 8L * it, Grenoble) }
        assertTrue(pass.iss.known)
        assertEquals(0, (threads.getThreadAllocatedBytes(id) - bytes) / 1000)
    }
}
