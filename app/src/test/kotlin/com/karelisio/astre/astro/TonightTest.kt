package com.karelisio.astre.astro

import java.io.File
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val HOUR = 3_600_000L

class TonightTest {
    private val catalog = Catalog { File("src/main/assets/$it").inputStream() }

    private fun ms(date: String) = Instant.parse(date).toEpochMilli()

    /** Une prévision de dix jours dès `from` ; `cover` reçoit le rang de l'heure. */
    private fun clouds(from: String, cover: (Int) -> Int) = Clouds(LongArray(240) { ms(from) + it * HOUR }, IntArray(240, cover))

    private fun of(date: String, clouds: Clouds? = null, place: Place = Grenoble, orbit: Orbit? = null) = tonight(catalog, place, ms(date), orbit, clouds)

    @Test
    fun `belle nuit, Jupiter domine`() {
        val night = of("2027-01-15T15:00:00Z", clouds("2027-01-15T00:00:00Z") { 10 })
        assertEquals(SkyQuality.CLEAR, night.outlook.quality)
        assertEquals(Target.Body(SolarBody.JUPITER), night.outlook.star)
        assertNull(night.outlook.nextClear)
        assertTrue(night.events.any { it is NightEvent.Best && it.target == Target.Body(SolarBody.JUPITER) })
        assertTrue(night.events.zipWithNext().all { (a, b) -> a.epochMillis <= b.epochMillis })
        println("INFO " + night.events.joinToString { Instant.ofEpochMilli(it.epochMillis).toString().substring(11, 16) + " " + ((it as? NightEvent.Best)?.target?.name(catalog) ?: it::class.simpleName) })
    }

    @Test
    fun `nuages, eclaircie et prochaine nuit degagee`() {
        // Couvert, puis dégagé à partir du surlendemain.
        val overcast = of("2027-01-15T15:00:00Z", clouds("2027-01-15T00:00:00Z") { if (it < 60) 100 else 5 }).outlook
        assertEquals(SkyQuality.OVERCAST, overcast.quality)
        assertTrue(overcast.nextClear!! in ms("2027-01-17T20:00:00Z")..ms("2027-01-18T02:00:00Z"))
        // Dégagé de 22 h à 2 h TU.
        val gap = of("2027-01-15T15:00:00Z", clouds("2027-01-15T00:00:00Z") { if (it in 22..26) 0 else 100 }).outlook
        assertEquals(SkyQuality.BREAK, gap.quality)
        assertTrue(gap.from >= ms("2027-01-15T21:30:00Z") && gap.until <= ms("2027-01-16T02:30:00Z"))
        assertEquals(SkyQuality.PARTLY, of("2027-01-15T15:00:00Z", clouds("2027-01-15T00:00:00Z") { 60 }).outlook.quality)
    }

    @Test
    fun `sans prevision, rien n'est promis`() {
        assertEquals(SkyQuality.UNKNOWN, of("2027-01-15T15:00:00Z").outlook.quality)
        // Une prévision qui s'arrête en pleine nuit ne suffit pas.
        val short = Clouds(LongArray(6) { ms("2027-01-15T15:00:00Z") + it * HOUR }, IntArray(6))
        assertEquals(SkyQuality.UNKNOWN, of("2027-01-15T15:00:00Z", short).outlook.quality)
    }

    @Test
    fun `soleil de minuit et nuit polaire`() {
        val tromso = Place(69.65, 18.96)
        val summer = of("2027-06-20T18:00:00Z", clouds("2027-06-20T00:00:00Z") { 0 }, tromso)
        assertEquals(SkyQuality.BRIGHT, summer.outlook.quality)
        assertTrue(summer.events.none { it is NightEvent.Best && it.target !is Target.Body })
        val winter = of("2027-12-20T11:00:00Z", clouds("2027-12-20T00:00:00Z") { 0 }, tromso)
        assertEquals(SkyQuality.CLEAR, winter.outlook.quality)
        assertNotNull(winter.outlook.star)
    }

    @Test
    fun `passages de l'ISS de cette nuit et des dix jours`() {
        val time = System.nanoTime()
        val night = of("2024-05-14T15:00:00Z", orbit = Orbit2024)
        println("TEMPS nuit complète : ${(System.nanoTime() - time) / 1_000_000} ms")
        assertTrue(night.events.any { it is NightEvent.Station })
        assertTrue(night.passes.size > 5)
        assertTrue(night.passes.all { it.sight!!.end.epochMillis > night.now })
        // En pleine nuit, ce qui est passé reste sur la frise mais plus dans la liste.
        val late = of("2024-05-14T23:30:00Z", orbit = Orbit2024)
        assertEquals(night.events.count { it is NightEvent.Station }, late.events.count { it is NightEvent.Station })
        assertTrue(late.passes.size < night.passes.size)
    }

    @Test
    fun `une nuit civile de moins d'une demi-heure`() {
        for ((date, place) in listOf("2027-06-04T12:00:00Z" to Place(61.5, 24.0), "2027-06-25T12:00:00Z" to Place(65.8, 24.0))) {
            val night = of(date, clouds(date.take(11) + "00:00:00Z") { 0 }, place)
            assertTrue(night.outlook.quality.name, night.outlook.from <= night.outlook.until)
        }
    }

    @Test
    fun `l'orbite ne couvre que quatorze jours`() {
        assertEquals(10, of("2024-05-07T15:00:00Z", orbit = Orbit2024).days)
        // Époque le 6 mai au soir : il reste cinq jours et des heures.
        val late = of("2024-05-14T20:00:00Z", orbit = Orbit2024)
        assertEquals(5, late.days)
        assertTrue(late.reached && late.passes.all { it.top.epochMillis < late.now + 6 * 24 * HOUR })
        // À Tromsø, l'ISS reste au ras de l'horizon.
        val tromso = of("2024-05-07T15:00:00Z", place = Place(69.65, 18.96), orbit = Orbit2024)
        assertTrue(!tromso.reached && tromso.passes.isEmpty())
    }
}
