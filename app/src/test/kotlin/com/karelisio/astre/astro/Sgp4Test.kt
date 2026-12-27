package com.karelisio.astre.astro

import java.io.File
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.pow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vecteurs de vérification publiés par David Vallado avec « Revisiting Spacetrack Report #3 » (AIAA 2006-6753), en WGS-72. */
class Sgp4Test {
    private fun lines(name: String) = File("src/test/resources/$name").readLines()

    /** Numéro du satellite, modèle, pas demandé en minutes et dernière minute demandée. */
    private class Case(val number: Int, val model: () -> Sgp4, val step: Double, val stop: Double)

    private val cases = lines("SGP4-VER.TLE").filter { it.startsWith("1 ") || it.startsWith("2 ") }.chunked(2).map { (one, two) ->
        fun angle(from: Int, to: Int) = two.substring(from, to).trim().toDouble() * PI / 180
        // « -11606-4 » : virgule sous-entendue, puissance de dix à la fin.
        val drag = one.substring(53, 61).let { "${it[0]}.${it.substring(1, 6)}".trim().toDouble() * 10.0.pow(it.substring(6).trim().toInt()) }
        val end = two.substring(69).trim().split(Regex(" +"))
        Case(one.substring(2, 7).trim().toInt(), {
            Sgp4(two.substring(52, 63).trim().toDouble() * 2 * PI / 1440, "0.${two.substring(26, 33)}".toDouble(), angle(8, 16), angle(17, 25), angle(34, 42), angle(43, 51), drag)
        }, end[2].toDouble(), end[1].toDouble())
    }.associateBy { it.number }

    /** Pour chaque satellite : minute, x, y, z en km. */
    private val expected = buildMap<Int, MutableList<List<Double>>> {
        var rows = mutableListOf<List<Double>>()
        for (line in lines("tcppver.out")) {
            if (line.endsWith("xx")) rows = mutableListOf<List<Double>>().also { put(line.substringBefore(" ").toInt(), it) }
            else rows += line.trim().split(Regex(" +")).take(4).map { it.toDouble() }
        }
    }

    @Test
    fun `orbites basses, a moins d'un metre des vecteurs de Vallado`() {
        val worst = Worst("SGP4 (mètres)")
        val out = DoubleArray(3)
        for (number in listOf(5, 6251, 22312, 28057, 28350, 28872, 29141, 29238, 88888)) {
            val case = cases.getValue(number)
            val model = case.model()
            val rows = expected.getValue(number)
            for ((minute, x, y, z) in rows) {
                assertTrue("$number à $minute min", model.position(minute, out))
                worst.add("$number", 1000 * hypot(hypot(out[0] - x, out[1] - y), out[2] - z), "$minute min")
            }
            // Là où la référence s'arrête avant l'heure, le satellite est retombé : ici aussi.
            val next = rows.last()[0] + case.step
            if (next < case.stop) assertFalse("$number à $next min", model.position(next, out))
        }
        worst.print()
        assertTrue(worst.max() < 1)
        assertTrue(expected.getValue(28872).last()[0] < 60 && expected.getValue(29141).last()[0] < 440)
    }

    @Test
    fun `l'espace profond est refuse`() {
        val deep = listOf(8195, 14128, 24208, 25954, 28129).map(cases::getValue)
        for (case in deep) assertThrows("${case.number}", IllegalArgumentException::class.java) { case.model().position(0.0, DoubleArray(3)) }
    }
}
