package com.karelisio.astre.astro

import java.time.Instant
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeArcTest {
    private fun arc(date: String, place: Place = Grenoble) = timeArc(Instant.parse(date).toEpochMilli(), place)

    /** L'arc avance toujours dans le même sens, et l'heure lue est bien celle posée. */
    private fun assertRoundTrip(arc: TimeArc) {
        var last = Long.MIN_VALUE
        for (i in 0..200) {
            val time = arc.epochMillis(i / 200f)
            assertTrue(time > last)
            last = time
            assertEquals(i / 200f, arc.fraction(time), 1e-4f)
        }
        assertEquals(0f, arc.fraction(arc.start - 2 * 86_400_000), 0f)
        assertEquals(1f, arc.fraction(arc.end + 2 * 86_400_000), 0f)
    }

    @Test
    fun `nuit normale`() {
        val arc = arc("2027-01-15T21:30:00Z")
        assertRoundTrip(arc)
        assertEquals(arc.night.sunset!!.toEpochMilli(), arc.start)
        assertEquals(.5f, arc.fraction((arc.start + arc.end) / 2), 1e-4f)
        assertTrue(arc.fraction(arc.start) in .05f..<.2f)
        assertEquals(-.83f, arc.sunAltitude(arc.start), .01f)
        assertEquals(-12f, arc.sunAltitude(arc.night.nauticalDawn!!.toEpochMilli()), .01f)
        assertEquals(arc.night.lowestSun, arc.sunAltitude(arc.night.midnight.toEpochMilli()), .01f)
        assertTrue(arc.sunAltitude(arc.epochMillis(0f)) in -2f..2f)
    }

    @Test
    fun `de jour, la nuit a venir`() {
        val noon = Instant.parse("2027-06-15T12:00:00Z").toEpochMilli()
        val arc = timeArc(noon, Grenoble)
        assertTrue(arc.start > noon && arc.holds(noon, Grenoble))
        assertTrue(arc.fraction(noon) in .01f..<arc.fraction(arc.start))
        // À partir du lever, la nuit suivante prend la place.
        assertFalse(arc.holds(arc.end, Grenoble))
        assertTrue(timeArc(arc.end + 60_000, Grenoble).start > arc.end)
    }

    @Test
    fun `soleil de minuit et nuit polaire`() {
        val tromso = Place(69.65, 18.96)
        for (hour in 0..23) {
            val now = Instant.parse("2027-06-21T%02d:30:00Z".format(hour)).toEpochMilli()
            val arc = timeArc(now, tromso)
            assertEquals(NightKind.MIDNIGHT_SUN, arc.night.kind)
            assertTrue("$hour h", arc.holds(now, tromso))
            assertEquals(now.toDouble(), arc.epochMillis(arc.fraction(now)).toDouble(), 30_000.0)
        }
        assertRoundTrip(arc("2027-06-21T12:00:00Z", tromso))
        val winter = arc("2027-12-21T12:00:00Z", tromso)
        assertEquals(NightKind.POLAR_NIGHT, winter.night.kind)
        assertRoundTrip(winter)
    }

    @Test
    fun `la Lune est posee la ou elle est la plus haute`() {
        // Pleine lune du 22 janvier 2027 : elle culmine vers minuit.
        val full = arc("2027-01-22T21:00:00Z")
        val moon = full.moon!!
        assertTrue(moon.lit > .97f)
        assertTrue(abs(full.fraction(moon.epochMillis) - .5f) < .1f)
        // Croissant du soir : déjà en train de descendre au coucher du Soleil, il est posé à son coucher.
        val evening = arc("2027-02-09T18:00:00Z")
        val set = passage(SolarBody.MOON, Instant.ofEpochMilli(evening.start), Grenoble).set
        assertNotNull(set)
        assertEquals(set!!.toEpochMilli(), evening.moon!!.epochMillis)
        assertTrue(evening.moon!!.lit < .25f)
    }
}
