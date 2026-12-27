package com.karelisio.astre.astro

import io.github.cosinekitty.astronomy.libration
import java.time.Instant
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TargetTest {
    private val catalog = TestCatalog
    private fun kind(name: String) = Target.Star(star(name)).kind(catalog)

    @Test
    fun `types d'etoiles`() {
        for ((name, kind) in listOf(
            "Bételgeuse" to "étoile supergéante rouge", "Antarès" to "étoile supergéante rouge", "Rigel" to "étoile supergéante bleue",
            "Déneb" to "étoile supergéante blanche", "Arcturus" to "étoile géante orange", "Véga" to "étoile blanche", "Sirius" to "étoile blanche",
            "Régulus" to "étoile bleue", "61 Cygni" to "étoile naine orange", "Alpha du Centaure" to "étoile jaune",
        )) assertEquals(name, kind, kind(name))
        assertEquals("étoile", starKind(Float.NaN, 5f))
        assertEquals("étoile rouge", starKind(3500f, Float.NaN))
    }

    @Test
    fun `distances et eclat en clair`() {
        assertEquals("384 400 km", solarDistance(384400 / 149_597_870.7f).replace('\u202f', ' ').replace('\u00a0', ' '))
        assertEquals("635 millions de km", solarDistance(4.2447f))
        assertEquals("1,43 milliard de km", solarDistance(9.56f))
        assertEquals("8,6 années-lumière", starDistance(catalog.distance[0]))
        assertTrue(starDistance(catalog.distance[star("Bételgeuse")])!!.startsWith("environ "))
        assertNull(starDistance(Float.NaN))
        assertEquals("−2,4", magnitudeText(-2.4f))
        assertEquals("0,0", magnitudeText(-.04f))
        assertEquals("Visible aux jumelles", visibility(7.8f))
        assertEquals("640", rounded(643.0))
        assertEquals("3", rounded(3.2))
    }

    @Test
    fun `les constellations d'hiver culminent en hiver`() {
        assertEquals("janvier", eveningMonth(5.6)) // Orion
        assertEquals("juillet", eveningMonth(16.9)) // Scorpion
        assertEquals("octobre", eveningMonth(23.0)) // Pégase
    }

    /** Point du sol lunaire (degrés) sur le disque : droite, haut, vers l'œil. */
    private fun Sky.onMoon(latitude: Double, longitude: Double): List<Float> {
        val frame = FloatArray(9)
        pose(SolarBody.MOON, frame, FloatArray(3))
        val p = listOf(cos(latitude * PI / 180) * cos(longitude * PI / 180), cos(latitude * PI / 180) * sin(longitude * PI / 180), sin(latitude * PI / 180))
        return (0 until 3).map { c -> (0 until 3).sumOf { row -> frame[3 * row + c] * p[row] }.toFloat() }
    }

    @Test
    fun `la Lune a l'endroit, mers et terminateur`() {
        val culmination = passage(SolarBody.MOON, Instant.parse("2027-02-14T12:00:00Z"), Grenoble).culmination
        val sky = Sky(culmination, Grenoble)
        // Mer des Crises en haut à droite, Tycho en bas, face à nous.
        val (right, up, near) = sky.onMoon(17.0, 59.0)
        assertTrue("$right $up $near", right > .6f && up > 0 && near > .2f)
        assertTrue(sky.onMoon(-43.0, -11.0)[1] < -.4f)
        // Vue de Sydney, tout est à l'envers.
        val south = Places.getValue("Sydney")
        assertTrue(Sky(passage(SolarBody.MOON, Instant.parse("2027-02-14T12:00:00Z"), south).culmination, south).onMoon(17.0, 59.0)[0] < -.6f)

        // Le Soleil éclaire le côté droit d'une Lune croissante, dans l'axe donné par moonLimbAngle, avec la bonne phase.
        val light = FloatArray(3)
        sky.pose(SolarBody.MOON, FloatArray(9), light)
        assertTrue(light[0] > .5f)
        assertEquals(sky.moonLimbAngle(), (atan2(light[0], light[1]) * 180 / PI).toFloat(), .3f)
        assertEquals(sky.illumination[SolarBody.MOON.ordinal], (1 + light[2]) / 2, .003f)
    }

    @Test
    fun `la Lune montre la face que donne la libration`() {
        for (day in 0 until 27 step 3) {
            val instant = Instant.parse("2027-03-01T00:00:00Z").plusSeconds(day * 86400L)
            val sky = Sky(instant, Grenoble)
            val frame = FloatArray(9)
            sky.pose(SolarBody.MOON, frame, FloatArray(3))
            val expected = libration(instant.toTime())
            // Vue de Grenoble et non du centre de la Terre : jusqu'à un degré d'écart.
            assertEquals(expected.elat, asin(frame[8].toDouble()) * 180 / PI, 1.3)
            assertEquals(expected.elon, atan2(frame[5].toDouble(), frame[2].toDouble()) * 180 / PI, 1.3)
        }
    }

    @Test
    fun `Saturne montre la bonne face de ses anneaux`() {
        val sky = Sky(Instant.parse("2027-10-01T00:00:00Z"), Grenoble)
        val frame = FloatArray(9)
        sky.pose(SolarBody.SATURN, frame, FloatArray(3))
        assertEquals(sky.ringTilt, (asin(frame[8].toDouble()) * 180 / PI).toFloat(), .5f)
    }

    private val arc = timeArc(Instant.parse("2027-01-15T21:30:00Z").toEpochMilli(), Grenoble)

    private fun standing(target: Target, at: String, arc: TimeArc = this.arc): Standing {
        val instant = Instant.parse(at)
        val sky = Sky(instant, Grenoble)
        val vectors = target.vectors(catalog, sky)
        return standing(
            course(target, catalog, arc, instant.toEpochMilli()), target.magnitude(catalog, sky), instant.toEpochMilli(),
            sky.altitude(vectors, target.index), sky.altitude(sky.directions, 0),
        )
    }

    @Test
    fun `ou en est un astre dans la nuit`() {
        val sirius = Target.Star(0)
        assertEquals(Standing.RISES, standing(sirius, "2027-01-15T17:00:00Z"))
        assertEquals(Standing.VISIBLE, standing(sirius, "2027-01-15T22:00:00Z"))
        assertEquals(Standing.GONE, standing(sirius, "2027-01-16T06:00:00Z"))
        assertEquals(Standing.NEVER, standing(Target.Star(star("Canopus")), "2027-01-15T22:00:00Z"))
        assertEquals(Standing.TOO_BRIGHT, standing(Target.Star(star("Capella")), "2027-01-15T16:25:00Z"))
        assertEquals(Standing.RISES, standing(Target.Star(star("Antarès")), "2027-01-15T22:00:00Z"))
        assertEquals(Standing.VISIBLE, standing(Target.Body(SolarBody.SUN), "2027-01-15T12:00:00Z"))
        assertEquals(Standing.RISES, standing(Target.Body(SolarBody.SUN), "2027-01-15T22:00:00Z"))
        // Encore levé, à 2°, en pleine nuit : l'aube n'y est pour rien.
        assertEquals(Standing.VISIBLE, standing(sirius, "2027-02-15T01:20:00Z", timeArc(Instant.parse("2027-02-15T01:20:00Z").toEpochMilli(), Grenoble)))
        // La Lune du matin est encore là : elle ne « se lève » pas.
        assertEquals(Standing.TOO_BRIGHT, standing(Target.Body(SolarBody.MOON), "2027-01-27T08:30:00Z", timeArc(Instant.parse("2027-01-27T08:30:00Z").toEpochMilli(), Grenoble)))
    }

    @Test
    fun `la courbe passe par le lever et la culmination`() {
        val course = course(Target.Body(SolarBody.JUPITER), catalog, arc, 0)
        val passage = course.passage
        assertEquals(0f, course.altitude(passage.rise!!.toEpochMilli()), 1f)
        assertEquals(passage.altitude, course.altitude(passage.culmination.toEpochMilli()), .3f)
        assertEquals(course.altitudes.max(), course.best!!.altitude, .3f)
        assertEquals(31, latitudeToSee(-49f, 45.0))
        assertNull(latitudeToSee(-16f, 45.0))
    }

    @Test
    fun `a voir maintenant`() {
        val night = highlights(catalog, Sky(Instant.parse("2027-01-15T21:30:00Z"), Grenoble), 9)
        assertTrue(Target.Star(0) in night)
        assertTrue("$night", night.any { it is Target.Figure } && night.any { it is Target.Body })
        assertTrue(highlights(catalog, Sky(Instant.parse("2027-06-15T12:00:00Z"), Grenoble), 9).all { it is Target.Body })
    }
}
