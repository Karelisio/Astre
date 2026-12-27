package com.karelisio.astre.sky

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.random.asJavaRandom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SENSOR_NANOS = 5_000_000L

class OrientationFilterTest {
    private val noise = Random(1).asJavaRandom()

    /** Téléphone tourné vers un azimut, comme le donne le capteur : bruit en degrés, signe au hasard. */
    private fun phone(azimuth: Float, jitter: Float = 0f) = floatArrayOf(0f, 0f, 0f, 1f).also {
        turnBefore(it, 2, -azimuth + jitter * noise.nextGaussian().toFloat())
        turnBefore(it, 0, 120f + jitter * noise.nextGaussian().toFloat())
        if (noise.nextBoolean()) for (i in 0..3) it[i] = -it[i]
    }

    private fun gap(a: FloatArray, b: FloatArray): Float =
        2 * acos(abs(a.indices.sumOf { (a[it] * b[it]).toDouble() }).coerceAtMost(1.0)).toFloat() * DEGREES

    /** Fait tourner le filtre `seconds` secondes à `rate` images par seconde ; `visit` reçoit le temps et l'orientation affichée. */
    private fun run(filter: OrientationFilter, seconds: Float, rate: Int, jitter: Float, azimuth: (Float) -> Float, visit: (Float, FloatArray) -> Unit) {
        var sample = 0L
        for (frame in 1..(seconds * rate).toInt()) {
            val time = frame / rate.toFloat()
            while (sample * SENSOR_NANOS / 1e9f <= time) {
                filter.sample(phone(azimuth(sample * SENSOR_NANOS / 1e9f), jitter), 1 + sample * SENSOR_NANOS)
                sample++
            }
            filter.advance(1f / rate)
            visit(time, filter.value)
        }
    }

    @Test
    fun `au repos, le tremblement disparait`() {
        val truth = phone(40f)
        var sum = 0.0
        var count = 0
        run(OrientationFilter(), 6f, 120, .15f, { 40f }) { time, q -> if (time > 2) gap(q, truth).let { sum += it * it; count++ } }
        val rest = sqrt(sum / count)
        println("LISSAGE au repos : bruit de 0,15° par axe ramené à %.4f°".format(rest))
        assertTrue("$rest", rest < .15 * sqrt(2.0) / 6)
    }

    @Test
    fun `en mouvement, le retard reste faible`() {
        for (speed in listOf(5f, 20f, 60f, 180f)) {
            var lag = 0f
            run(OrientationFilter(), 3f, 120, 0f, { 300 + speed * it }) { time, q -> if (time > 1) lag = maxOf(lag, gap(q, phone(300 + speed * time))) }
            println("LISSAGE à %.0f°/s : retard de %.2f°, soit %.0f ms".format(speed, lag, 1000 * lag / speed))
            assertTrue("$speed : $lag", lag < 1.5f)
        }
    }

    @Test
    fun `pas de saut au passage du nord ni entre q et -q`() {
        var previous: FloatArray? = null
        run(OrientationFilter(), 4f, 120, 0f, { 330 + 30 * it }) { _, q ->
            previous?.let { assertTrue(gap(it, q) < .6f) }
            previous = q.copyOf()
        }
    }

    @Test
    fun `meme resultat a 60 et 120 images par seconde`() {
        // Un départ brusque, le cas le plus sensible.
        val ends = listOf(60, 120).map { rate ->
            val filter = OrientationFilter()
            run(filter, 1f, rate, 0f, { if (it < .5f) 10f else 10 + 60 * (it - .5f) }) { _, _ -> }
            filter.value.copyOf()
        }
        assertEquals(0f, gap(ends[0], ends[1]), .3f)
    }

    @Test
    fun `reprend sans glisser apres une pause`() {
        val filter = OrientationFilter()
        filter.sample(phone(0f), 1)
        filter.sample(phone(90f), 60_000_000_000)
        assertEquals(0f, gap(filter.value, phone(90f)), .1f)
    }
}
