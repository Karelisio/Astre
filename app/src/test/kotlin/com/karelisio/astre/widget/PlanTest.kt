package com.karelisio.astre.widget

import com.karelisio.astre.TestAssets
import com.karelisio.astre.CaptureTest
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.NightEvent
import com.karelisio.astre.astro.NightKind
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.Orbit2024
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.Tonight
import com.karelisio.astre.astro.tonight
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanTest : CaptureTest() {
    private fun night(date: String, orbit: Orbit? = null, place: Place = Grenoble) = tonight(TestAssets.catalog, place, Instant.parse(date).toEpochMilli(), orbit, null)

    @Test
    fun `ce que montre chaque taille`() {
        assertEquals(Layout.MOON, layoutFor(72f, 80f))
        assertEquals(Layout.MOON, layoutFor(160f, 400f))
        assertEquals(Layout.LINE, layoutFor(260f, 64f))
        assertEquals(Layout.LINE, layoutFor(220f, 300f))
        assertEquals(Layout.BAND, layoutFor(300f, 184f))
        // De plus grands caractères demandent plus de hauteur.
        val just = HEADER + GAP + bandHeight(1f) + 2 * MARGIN
        assertEquals(Layout.BAND, layoutFor(300f, just))
        assertEquals(Layout.LINE, layoutFor(300f, just, 1.5f))
    }

    /** Aucune perle n'en touche une autre ni ne sort de la bande, et chacune est à son heure. */
    private fun check(night: Tonight, width: Float, fontScale: Float): List<NightEvent> {
        val bead = beadWidth(fontScale)
        val scale = BandScale(night, width, bead)
        val beads = night.beads(scale, bead)
        val places = beads.map { scale.x(it.epochMillis) }
        assertTrue(beads.size <= 8)
        assertTrue(places.zipWithNext().all { (a, b) -> b - a >= bead - .01f })
        assertTrue(places.all { it >= bead / 2 - .01f && it <= width - bead / 2 + .01f })
        for (event in beads) assertEquals(event.epochMillis / 1e3, scale.time(scale.x(event.epochMillis)) / 1e3, 5.0)
        return beads
    }

    @Test
    fun `les perles, avec et sans orbite`() {
        val iss = night("2024-05-14T19:00:00Z", Orbit2024)
        for (width in listOf(230f, 354f, 700f)) for (font in listOf(1f, 1.5f, 2f)) assertTrue(check(iss, width, font).any { it is NightEvent.Station })
        val none = night("2024-05-14T19:00:00Z")
        assertTrue(check(none, 354f, 1f).run { isNotEmpty() && none { it is NightEvent.Station } })
        assertTrue(check(iss, 1400f, 1f).size > check(iss, 354f, 1f).size)
    }

    @Test
    fun `les rendez-vous sont ceux qui restent`() {
        val late = night("2024-05-14T23:30:00Z", Orbit2024)
        assertTrue(late.coming().isNotEmpty() && late.coming().size < late.events.size)
        assertEquals(2, late.meetings(110f, 1f).size)
        assertEquals(1, late.meetings(110f, 1.5f).size)
        assertEquals(0, late.meetings(-20f, 1f).size)
        assertEquals(6, night("2024-05-14T19:00:00Z", Orbit2024).meetings(5000f, 1f).size)
    }

    @Test
    fun `nuit polaire et soleil de minuit`() {
        val dark = night("2027-12-20T11:00:00Z", place = Place(69.65, 18.96))
        assertEquals(NightKind.POLAR_NIGHT, dark.arc.night.kind)
        assertTrue(check(dark, 354f, 1f).isNotEmpty())
        check(night("2027-06-20T18:00:00Z", place = Place(69.65, 18.96)), 354f, 1f)
        check(night("2027-06-20T18:00:00Z", place = Place(89.0, 0.0)), 354f, 1f)
    }

    /** Le système refuse un widget de plus de six octets par pixel d'écran ; on s'en tient à un cinquième. */
    @Test
    fun `les images restent legeres`() {
        val limit = 6L * 1080 * 2400 / 5
        for ((width, height) in listOf(354f to 126f, 800f to 126f)) {
            val band = picture(width, height, 3.5f) {}
            assertTrue("${band.byteCount}", band.byteCount <= 2_400_000)
            val moon = picture(44f, 44f, 3.5f) {}
            val event = picture(60f, 40f, 3.5f) {}
            val all = band.byteCount + moon.byteCount + 5L * event.byteCount
            println("INFO images du grand widget, ${width.toInt()} dp : ${all / 1000} ko")
            assertTrue("$all", all < limit)
        }
    }
}
