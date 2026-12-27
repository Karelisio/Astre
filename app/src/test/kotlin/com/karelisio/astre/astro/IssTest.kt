package com.karelisio.astre.astro

import java.time.Duration
import java.time.Instant
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Orbite des passages de référence : TLE de CelesTrak cité dans iss_passes.csv. L'époque 24127.82853009 est le 6 mai 2024. */
val Orbit2024 = Orbit(
    Instant.parse("2024-01-01T00:00:00Z").plusNanos((126.82853009 * 86400e9).toLong()), 15.50957674, .0003580, 51.6393, 160.4574, 140.6673, 205.7250, .27310e-3,
)

class IssTest {
    private class Row(val time: Long, val azimuth: Double, val altitude: Double, val range: Double, val lit: Boolean, val sun: Double)

    private fun rows(site: String, event: String) = reference("iss_passes.csv").filter { it[0] == site && it[1] == event }.map {
        Row(Instant.parse(it[2]).toEpochMilli(), it[3].toDouble(), it[4].toDouble(), it[5].toDouble(), it[6] == "1", it[7].toDouble())
    }

    @Test
    fun `passages de Skyfield, a cinq secondes et un dixieme de degre pres`() {
        val worst = Worst("ISS")
        val start = Instant.parse("2024-05-07T00:00:00Z")
        val iss = Glimpse()
        for (site in listOf("Grenoble", "Sydney", "Quito")) {
            val place = Places.getValue(site)
            // Skyfield ne rend que les événements des dix jours : un passage à cheval sur un bout n'y est pas entier.
            val passes = Orbit2024.passes(place, start.toEpochMilli()).filter { it.rise.epochMillis >= start.toEpochMilli() }
                .takeWhile { it.set.epochMillis < start.plus(Duration.ofDays(10)).toEpochMilli() }.toList()
            for ((event, ours) in listOf("rise" to passes.map { it.rise }, "top" to passes.map { it.top }, "set" to passes.map { it.set })) {
                val expected = rows(site, event).let { rows -> if (event == "rise") rows.take(passes.size) else rows.takeLast(passes.size) }
                assertEquals("$site $event", rows(site, event).size.toDouble(), ours.size.toDouble(), 1.0)
                for ((theirs, mine) in expected.zip(ours)) {
                    val case = "$site ${Instant.ofEpochMilli(theirs.time)}"
                    worst.add("heure (s)", abs(theirs.time - mine.epochMillis) / 1000.0, case)
                    worst.add("hauteur (°)", abs(theirs.altitude - mine.altitude), case)
                    // Près du zénith l'azimut s'affole : c'est l'écart vu sur le ciel qui compte. L'ISS y file à plus d'un degré par
                    // seconde : le sommet, trouvé à un dixième de seconde près de part et d'autre, y est moins sûr.
                    worst.add(if (theirs.altitude > 60) "azimut près du zénith (°)" else "azimut (°)", abs((theirs.azimuth - mine.azimuth + 540).mod(360.0) - 180) * cos(theirs.altitude * PI / 180), case)
                    iss.at(Orbit2024, mine.epochMillis, place)
                    worst.add("distance (km)", abs(theirs.range - iss.range), case)
                    worst.add("Soleil (°)", abs(theirs.sun - iss.sunAltitude), case)
                    if (theirs.lit != iss.lit) {
                        // Toléré seulement à la limite de l'ombre, à deux secondes près.
                        val border = listOf(-2000, 2000).any { iss.at(Orbit2024, mine.epochMillis + it, place) && iss.lit == theirs.lit }
                        println("ECART éclairement : $case, à la limite de l'ombre : $border")
                        assertTrue(case, border)
                    }
                }
            }
        }
        worst.print()
        for ((family, limit) in mapOf("heure (s)" to 5.0, "hauteur (°)" to .1, "azimut (°)" to .1, "azimut près du zénith (°)" to .15, "distance (km)" to 5.0, "Soleil (°)" to .05)) {
            assertTrue(family, worst.of(family) < limit)
        }
    }

    @Test
    fun `partie visible d'un passage`() {
        val passes = Orbit2024.passes(Grenoble, Instant.parse("2024-05-07T00:00:00Z").toEpochMilli()).takeWhile { it.rise.epochMillis < Instant.parse("2024-05-17T00:00:00Z").toEpochMilli() }.toList()
        val iss = Glimpse()
        for (pass in passes) {
            val sight = pass.sight ?: continue
            assertTrue(sight.start.epochMillis >= pass.rise.epochMillis && sight.end.epochMillis <= pass.set.epochMillis)
            assertTrue(sight.top.epochMillis in sight.start.epochMillis..sight.end.epochMillis)
            for (time in sight.start.epochMillis..sight.end.epochMillis step 1000) assertTrue(iss.at(Orbit2024, time, Grenoble) && iss.lit && iss.sunAltitude < -4)
            if (sight.fades) assertFalse(iss.at(Orbit2024, sight.end.epochMillis + 2000, Grenoble) && iss.lit)
            assertTrue("${sight.magnitude}", sight.magnitude in -4.6f..1.5f)
        }
        // Le premier passage sort de l'ombre ; le troisième se perd dans l'aube.
        assertTrue(passes[0].sight!!.start.epochMillis > passes[0].rise.epochMillis)
        assertNull(passes[2].sight)
        val course = issCourse(Orbit2024, Grenoble, passes[0].rise.epochMillis - 60_000)
        assertEquals(passes[0].sight!!.top.epochMillis / 1e3, course.best!!.instant.toEpochMilli() / 1e3, .2)
        assertTrue(passes.any { it.sight?.fades == true })
    }

    @Test
    fun `un passage commence reste annonce, une orbite perimee ne dit plus rien`() {
        val from = Instant.parse("2024-05-07T00:00:00Z").toEpochMilli()
        val first = Orbit2024.passes(Grenoble, from).first()
        assertEquals(first.top.epochMillis / 1e3, Orbit2024.passes(Grenoble, first.set.epochMillis - 1000).first().top.epochMillis / 1e3, .2)
        assertNotNull(first.sight)
        val late = Orbit2024.epoch.plus(Duration.ofDays(15))
        assertEquals(0, Orbit2024.passes(Grenoble, late.toEpochMilli()).count())
        assertFalse(Glimpse().at(Orbit2024, late.toEpochMilli(), Grenoble))
        // Jamais à dix degrés de hauteur près du pôle.
        assertEquals(0, Orbit2024.passes(Place(85.0, 0.0), from).count())
    }
}
