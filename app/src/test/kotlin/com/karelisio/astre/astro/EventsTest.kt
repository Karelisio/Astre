package com.karelisio.astre.astro

import java.time.Duration
import java.time.Instant
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val Tromso = Place(69.6492, 18.9553)
private val Summer = Instant.parse("2026-06-21T22:00:00Z")
private val Winter = Instant.parse("2026-12-27T19:30:00Z")

private fun minutes(a: Instant?, b: Instant?) = abs(Duration.between(a, b).toMillis()) / 60000.0

class EventsTest {
    @Test
    fun `levers, culminations et couchers conformes a JPL Horizons`() {
        val worst = Worst("lever, culmination, coucher (minutes)")
        val margin = Duration.ofMinutes(10)
        // « e » : hauteur maximale, quand elle diffère du passage au méridien (Lune surtout). Ce n'est pas un passage : ignorée.
        val rows = reference("horizons_rts.csv").filter { it[3] != "e" }
        assertEquals(215, rows.size)
        for ((site, name, date, event) in rows) {
            val expected = utc(date)
            val place = Places.getValue(site)
            val found = when (event) {
                "r" -> passage(body(name), expected + margin, place).rise
                "s" -> passage(body(name), expected - margin, place).set
                else -> passage(body(name), expected, place).culmination
            }
            assertNotNull("$site $name $date $event", found)
            for (family in listOf(name, site, date.take(10), "évènement $event")) worst.add(family, minutes(found, expected), "$site $name $date $event")
        }
        worst.print()
        assertTrue(worst.max() < 2)
    }

    @Test
    fun `un astre est leve exactement entre son lever et son coucher`() {
        for (place in Places.values + Tromso + Place(85.0, 0.0)) for (hour in 0L until 800 step 7) {
            val instant = Summer + Duration.ofHours(hour)
            val sky = Sky(instant, place)
            fun check(what: String, altitude: Double, passage: Passage) {
                val case = "$what $place $instant"
                passage.rise?.let { assertTrue(case, it < passage.culmination) }
                passage.set?.let { assertTrue(case, it > passage.culmination) }
                if (abs(altitude - HORIZON) < 0.05) return // trop juste pour trancher
                val between = passage.rise?.let { it <= instant } != false && passage.set?.let { it >= instant } != false
                assertEquals(case, altitude > HORIZON, passage.kind != PassageKind.NEVER_UP && between)
            }
            for (body in SolarBody.entries) {
                val radius = if (body == SolarBody.SUN || body == SolarBody.MOON) sky.diameter[body.ordinal] / 2.0 else 0.0
                check(body.label, sky.altitude(sky.directions, body.ordinal) + radius, passage(body, instant, place))
            }
            for (star in 0 until 200 step 9) {
                check("étoile $star", sky.altitude(TestCatalog.directions, star).toDouble(), passage(TestCatalog.directions, star, instant, place))
            }
        }
    }

    @Test
    fun `toujours leve et jamais leve`() {
        fun kind(star: String, place: String) = passage(TestCatalog.directions, star(star), Winter, Places.getValue(place)).kind
        assertEquals(PassageKind.ALWAYS_UP, kind("Étoile polaire", "Grenoble"))
        assertEquals(PassageKind.NEVER_UP, kind("Étoile polaire", "Sydney"))
        assertEquals(PassageKind.NEVER_UP, kind("Canopus", "Grenoble"))
        assertEquals(PassageKind.ALWAYS_UP, kind("Atria", "Sydney"))
        assertEquals(PassageKind.RISES_AND_SETS, kind("Sirius", "Grenoble"))
        assertEquals(PassageKind.ALWAYS_UP, passage(SolarBody.SUN, Summer, Tromso).kind)
        assertEquals(PassageKind.NEVER_UP, passage(SolarBody.SUN, Winter, Tromso).kind)
    }

    @Test
    fun `crepuscules conformes a JPL Horizons`() {
        val worst = Worst("crépuscules (minutes)")
        for ((site, rows) in reference("horizons_twilight.csv").groupBy { it[0] }) {
            val first = Instant.parse(rows.minOf { it[1] })
            // De jour, on obtient la nuit qui vient ; de nuit, la nuit en cours, avant comme après minuit.
            for (hours in listOf(-4L, 1L, 6L, 11L)) {
                val night = night(first + Duration.ofHours(hours), Places.getValue(site))
                assertEquals(NightKind.NORMAL, night.kind)
                for ((_, date, altitude, way) in rows) {
                    val found = when (altitude + way) {
                        "-6descend" -> night.civilDusk
                        "-12descend" -> night.nauticalDusk
                        "-18descend" -> night.astronomicalDusk
                        "-18monte" -> night.astronomicalDawn
                        "-12monte" -> night.nauticalDawn
                        else -> night.civilDawn
                    }
                    worst.add(site, minutes(found, Instant.parse(date)), "$altitude $way")
                }
            }
        }
        worst.print()
        assertTrue(worst.max() < 0.5)
    }

    @Test
    fun `nuit de Grenoble, coucher et lever de JPL Horizons`() {
        val night = night(Instant.parse("2026-12-27T01:00:00Z"), Grenoble)
        assertTrue(minutes(night.sunrise, utc("2026-12-27T07:16Z")) < 2)
        assertTrue(minutes(night(Winter, Grenoble).sunset, utc("2026-12-27T16:02Z")) < 2)
    }

    @Test
    fun `en juin a Reykjavik le soleil se couche mais la nuit ne vient pas`() {
        val night = night(Summer, Reykjavik)
        assertEquals(NightKind.NORMAL, night.kind)
        val sunset = utc(reference("horizons_rts.csv").first { it[0] == "Reykjavik" && it[1] == "Sun" && it[3] == "s" }[2])
        assertTrue(minutes(night(sunset, Reykjavik).sunset, sunset) < 2)
        assertTrue(night.sunset!! < night.midnight && night.midnight < night.sunrise!!)
        assertEquals(-2.42f, night.lowestSun, 0.02f) // minimum de la table Horizons
        listOf(night.civilDusk, night.nauticalDusk, night.astronomicalDusk, night.astronomicalDawn, night.nauticalDawn, night.civilDawn)
            .forEach { assertNull(it) }
        val vega = star("Véga")
        assertNull(bestSighting(TestCatalog.directions, vega, TestCatalog.magnitude[vega], night))
    }

    @Test
    fun `soleil de minuit et nuit polaire`() {
        val summer = night(Summer, Tromso)
        assertEquals(NightKind.MIDNIGHT_SUN, summer.kind)
        assertTrue(summer.lowestSun > 0)
        assertNull(summer.sunset)
        assertNull(bestSighting(SolarBody.VENUS, summer))

        val winter = night(Winter, Tromso)
        assertEquals(NightKind.POLAR_NIGHT, winter.kind)
        assertNull(winter.sunset)
        assertNotNull(winter.civilDusk) // à midi, il fait encore clair
        assertNotNull(bestSighting(SolarBody.JUPITER, winter))
    }

    @Test
    fun `meilleure heure`() {
        // Jupiter culmine en pleine nuit : c'est l'heure de Horizons.
        val transit = utc(reference("horizons_rts.csv").first { it[0] == "Grenoble" && it[1] == "Jupiter" && it[2].startsWith("2026-12-27") && it[3] == "t" }[2])
        val night = night(transit, Grenoble)
        assertTrue(minutes(bestSighting(SolarBody.JUPITER, night)!!.instant, transit) < 2)
        // Vénus, étoile du matin, monte jusqu'au lever du jour.
        val venus = bestSighting(SolarBody.VENUS, night)!!
        assertTrue(minutes(venus.instant, night.sunrise) < 10)
        assertNull(bestSighting(SolarBody.SUN, night))
        fun best(name: String) = star(name).let { bestSighting(TestCatalog.directions, it, TestCatalog.magnitude[it], night) }
        assertNull(best("Canopus"))
        val sirius = best("Sirius")!!
        assertEquals(180f, sirius.azimuth, 0.5f)
        assertEquals(90 - 45.19f - 16.75f, sirius.altitude, 0.1f)
    }

    @Test
    fun `phases de la Lune conformes a JPL Horizons`() {
        var from = Instant.parse("2026-06-01T00:00:00Z")
        for ((date, angle) in reference("horizons_phases.csv")) {
            val (phase, instant) = nextMoonPhase(from)
            assertEquals(MoonPhase.entries[angle.toInt() / 45], phase)
            assertTrue("$date $instant", minutes(instant, Instant.parse(date)) < 1)
            assertEquals(phase, moonPhase(Sky(instant, Grenoble).moonElongation))
            from = instant + Duration.ofDays(1)
        }
        assertEquals("Premier croissant", moonPhase(40f).label)
        assertEquals("Gibbeuse croissante", moonPhase(120f).label)
        assertEquals("Gibbeuse décroissante", moonPhase(200f).label)
        assertEquals("Dernier croissant", moonPhase(350f).label)
        assertEquals(MoonPhase.NEW, moonPhase(355f))
    }

    @Test
    fun `direction en clair`() {
        assertEquals("plein sud, à mi-hauteur", describeDirection(182f, 45f))
        assertEquals("plein nord, assez bas", describeDirection(358f, 20f))
        assertEquals("au nord, assez bas", describeDirection(345f, 20f))
        assertEquals("au nord-est, au ras de l'horizon", describeDirection(45f, 3f))
        assertEquals("à l'est, haut dans le ciel", describeDirection(100f, 60f))
        assertEquals("plein ouest, à mi-hauteur", describeDirection(270f, 40f))
        assertEquals("à l'ouest, à mi-hauteur", describeDirection(280f, 40f))
        assertEquals("presque au zénith", describeDirection(12f, 80f))
        assertEquals("sous l'horizon", describeDirection(12f, -1f))
        assertEquals("plein nord, au ras de l'horizon", describeDirection(0f, -0.5f)) // la réfraction le relève
    }
}
