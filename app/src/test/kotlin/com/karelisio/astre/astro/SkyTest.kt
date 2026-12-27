package com.karelisio.astre.astro

import java.time.Duration
import java.time.Instant
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private fun rad(degrees: Double) = Math.toRadians(degrees)

/** Séparation en degrés entre deux directions azimut, hauteur. */
private fun separation(az1: Double, alt1: Double, az2: Double, alt2: Double): Double {
    val dAz = sin(rad(az2 - az1) / 2)
    val dAlt = sin(rad(alt2 - alt1) / 2)
    val h = dAlt * dAlt + cos(rad(alt1)) * cos(rad(alt2)) * dAz * dAz
    return Math.toDegrees(2 * atan2(sqrt(h), sqrt(1 - h)))
}

/** Écart entre deux angles en degrés, de 0 à 180. */
private fun turn(a: Double, b: Double) = abs((a - b + 540).mod(360.0) - 180)

class SkyTest {
    @Test
    fun `positions des astres conformes a JPL Horizons`() {
        val rows = reference("horizons_positions.csv")
        assertEquals(144, rows.size)
        val angle = Worst("position (degrés)")
        val light = Worst("magnitude")
        val lit = Worst("fraction éclairée (points de %)")
        val range = Worst("distance (relatif)")
        for (row in rows) {
            val (site, name, date) = row
            val (az, alt, mag, illuminated, au) = row.drop(5)
            val sky = Sky(utc(date), Places.getValue(site))
            val i = body(name).ordinal
            val gap = separation(
                sky.azimuth(sky.directions, i).toDouble(), sky.altitude(sky.directions, i).toDouble(), az.toDouble(), alt.toDouble(),
            )
            for (family in listOf(name, site, date)) angle.add(family, gap, "$site $name $date")
            light.add(name, abs(sky.magnitude[i] - mag.toDouble()), "$site $date : ${sky.magnitude[i]} pour $mag")
            lit.add(name, abs(sky.illumination[i] * 100 - illuminated.toDouble()), "$site $date")
            range.add(name, abs(sky.distance[i] / au.toDouble() - 1), "$site $date")
        }
        listOf(angle, light, lit, range).forEach(Worst::print)
        assertTrue(angle.max() < 0.1)
        // Formules simples de l'Astronomy Engine : bien moins que l'œil ne distingue (0,2 environ).
        assertTrue(light.max() < 0.15)
        assertTrue(lit.max() < 0.1)
        assertTrue(range.max() < 1e-3)
    }

    @Test
    fun `positions des etoiles conformes a SOFA`() {
        val names = mapOf("Vega" to "Véga", "Polaris" to "Étoile polaire", "Betelgeuse" to "Bételgeuse")
        val worst = Worst("étoile (degrés)")
        val rows = reference("stars.csv")
        assertEquals(96, rows.size)
        for ((site, name, date, az, alt) in rows) {
            val sky = Sky(utc(date), Places.getValue(site))
            val i = star(names[name] ?: name)
            val gap = separation(
                sky.azimuth(TestCatalog.directions, i).toDouble(), sky.altitude(TestCatalog.directions, i).toDouble(), az.toDouble(), alt.toDouble(),
            )
            for (family in listOf(name, site, date)) worst.add(family, gap, "$site $name $date")
        }
        worst.print()
        assertTrue(worst.max() < 0.1)
    }

    @Test
    fun `diametre, constellation, limbe et anneaux conformes a JPL Horizons`() {
        val size = Worst("diamètre (relatif)")
        val limb = Worst("limbe éclairé de la Lune (degrés)")
        val rings = Worst("anneaux (degrés)")
        for (row in reference("horizons_aspect.csv")) {
            val (site, name, date) = row
            val (arcseconds, subLatitude, limbAngle, constellation) = row.drop(3)
            val place = Places.getValue(site)
            val sky = Sky(utc(date), place)
            val body = body(name)
            val i = body.ordinal
            size.add(name, abs(sky.diameter[i] * 3600 / arcseconds.toDouble() - 1), "$site $date")
            assertEquals("$name $date", constellation, sky.constellation[i])
            if (body == SolarBody.SATURN) {
                // De planétographique à planétocentrique, avec l'aplatissement de Saturne.
                val tilt = Math.toDegrees(atan(tan(rad(subLatitude.toDouble())) * (1 - 0.09796).pow(2)))
                rings.add(name, abs(sky.ringTilt - tilt), "$site $date : ${sky.ringTilt} pour $tilt")
            }
            // Le 8 avril 2024, la Lune frôle le Soleil : l'angle n'y a plus de sens utile.
            if (body == SolarBody.MOON && !date.startsWith("2024")) {
                val (az, alt) = reference("horizons_positions.csv").first { it[0] == site && it[1] == name && it[2] == date }.slice(5..6).map { rad(it.toDouble()) }
                val latitude = rad(place.latitude)
                // Angle au centre de la Lune entre le pôle céleste et le zénith (angle parallactique).
                val parallactic = atan2(-sin(az) * cos(latitude), sin(latitude) * cos(alt) - cos(latitude) * sin(alt) * cos(az))
                val expected = -(limbAngle.toDouble() - Math.toDegrees(parallactic))
                limb.add(site, turn(sky.moonLimbAngle().toDouble(), expected), "$date : ${sky.moonLimbAngle()} pour $expected")
            }
        }
        listOf(size, limb, rings).forEach(Worst::print)
        assertTrue(size.max() < 1e-3)
        assertTrue(limb.max() < 0.1)
        assertTrue(rings.max() < 0.1)
    }

    @Test
    fun `le repere n'est pas un miroir`() {
        val sky = Sky(Instant.parse("2026-12-27T19:30:00Z"), Grenoble)
        val (e, n, u) = sky.matrix.toList().chunked(3)
        val cross = floatArrayOf(e[1] * n[2] - e[2] * n[1], e[2] * n[0] - e[0] * n[2], e[0] * n[1] - e[1] * n[0])
        assertArrayEquals(u.toFloatArray(), cross, 1e-5f)

        val polaris = star("Étoile polaire")
        assertTrue(turn(sky.azimuth(TestCatalog.directions, polaris).toDouble(), 0.0) < 1)
        assertEquals(Grenoble.latitude, sky.altitude(TestCatalog.directions, polaris).toDouble(), 0.8)

        // Sirius se lève : il est à l'est, et monte.
        val sirius = star("Sirius")
        val before = sky.altitude(TestCatalog.directions, sirius)
        assertTrue(sky.azimuth(TestCatalog.directions, sirius) in 45f..135f)
        sky.compute(Instant.parse("2026-12-27T19:40:00Z"), Grenoble)
        assertTrue(sky.altitude(TestCatalog.directions, sirius) > before)
    }

    @Test
    fun `orienter donne la meme matrice que tout recalculer`() {
        val start = Instant.parse("2026-06-21T22:00:00Z")
        for (days in listOf(-180L, 0L, 1L, 180L)) {
            val moved = Sky(start, Grenoble)
            val then = start + Duration.ofDays(days) + Duration.ofMinutes(77)
            moved.orient(then.toEpochMilli(), Reykjavik)
            assertArrayEquals(Sky(then, Reykjavik).matrix, moved.matrix, 3e-4f) // 0,02°
        }
    }

    @Test
    fun `temps de calcul`() {
        val sky = Sky(Instant.EPOCH, Grenoble)
        val start = Instant.parse("2026-12-27T19:30:00Z")
        fun measure(name: String, runs: Int, block: (Int) -> Unit) {
            repeat(2) { round ->
                val before = System.nanoTime()
                repeat(runs, block)
                if (round == 1) println("TEMPS $name : %.2f µs".format((System.nanoTime() - before) / 1e3 / runs))
            }
        }
        measure("Sky.compute", 3000) { sky.compute(start.plusSeconds(it * 60L), Grenoble) }
        measure("Sky.orient", 300_000) { sky.orient(start.toEpochMilli() + it, Grenoble) }
        measure("night", 300) { night(start.plusSeconds(it * 3600L), Grenoble) }
        measure("passage de la Lune", 300) { passage(SolarBody.MOON, start.plusSeconds(it * 3600L), Grenoble) }
        measure("bestSighting de Jupiter", 300) { bestSighting(SolarBody.JUPITER, night(start, Grenoble)) }
        measure("Catalog", 20) { Catalog { name -> java.io.File("src/main/assets/$name").inputStream() } }
    }
}
