package com.karelisio.astre.sky

import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.TestCatalog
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
    fun `les montagnes ferment le tour d'horizon`() {
        val heights = relief.heights
        for (plane in 0..2) assertEquals(heights[plane], heights[3 * (Relief.SIZE - 1) + plane], .003f)
        assertTrue(heights.all { it in .004f..Relief.HIGHEST })
    }

    @Test
    fun `cout d'une image, sans allocation`() {
        val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val id = Thread.currentThread().id
        for (field in listOf(110f, 75f, 20f)) {
            view.field = field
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
    }
}
