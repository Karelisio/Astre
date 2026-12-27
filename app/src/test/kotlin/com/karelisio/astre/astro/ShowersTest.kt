package com.karelisio.astre.astro

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShowersTest {
    private val start = Instant.parse("2027-01-10T00:00:00Z").toEpochMilli()
    private fun peak(shower: Shower) = nextShowers(Grenoble, start).first { it.shower == shower }

    /** Heure publiée dans le calendrier 2027 de l'IMO. */
    @Test
    fun `les Lyrides culminent a l'heure de l'IMO`() {
        val gap = Duration.between(Instant.parse("2027-04-23T01:41:00Z"), Instant.ofEpochMilli(peak(Shower.LYRIDS).epochMillis))
        println("ECART Lyrides 2027 : ${gap.toMinutes()} min")
        assertTrue("$gap", gap.abs().toMinutes() <= 30)
    }

    @Test
    fun `les maximums tombent aux dates connues`() {
        fun day(shower: Shower) = Instant.ofEpochMilli(peak(shower).epochMillis).toString().substring(5, 10)
        assertTrue(day(Shower.PERSEIDS), day(Shower.PERSEIDS) in listOf("08-12", "08-13"))
        assertTrue(day(Shower.GEMINIDS), day(Shower.GEMINIDS) in listOf("12-13", "12-14"))
        assertTrue(day(Shower.QUADRANTIDS), day(Shower.QUADRANTIDS) in listOf("01-03", "01-04"))
        val all = nextShowers(Grenoble, start)
        assertEquals(Shower.entries.size, all.size)
        assertTrue(all.zipWithNext().all { (a, b) -> a.epochMillis <= b.epochMillis })
    }

    @Test
    fun `le meilleur moment et la gene de la Lune`() {
        // Le radiant des Perséides monte jusqu'à l'aube.
        val perseids = peak(Shower.PERSEIDS)
        assertTrue(Instant.ofEpochMilli(perseids.best!!).toString(), Instant.ofEpochMilli(perseids.best).atOffset(java.time.ZoneOffset.UTC).hour in 1..3)
        assertTrue("${perseids.hourly}", perseids.hourly in 25f..70f)
        // Géminides 2027 : pleine lune le 13 décembre. Perséides 2026 : nouvelle lune le 12 août.
        assertEquals(MoonGlare.STRONG, peak(Shower.GEMINIDS).moon)
        val dark = nextShowers(Grenoble, Instant.parse("2026-08-10T00:00:00Z").toEpochMilli(), 1).single()
        assertEquals(Shower.PERSEIDS, dark.shower)
        assertEquals(MoonGlare.NONE, dark.moon)
        // Les Ursides ne se lèvent pas à Sydney.
        assertNull(nextShowers(Place(-33.87, 151.21), start).first { it.shower == Shower.URSIDS }.best)
    }

    @Test
    fun `la pluie de la nuit`() {
        fun on(date: String) = showerOf(night(Instant.parse(date), Grenoble))
        assertEquals(Shower.PERSEIDS, on("2026-08-12T18:00:00Z")?.shower)
        assertNull(on("2027-03-10T18:00:00Z"))
    }
}
