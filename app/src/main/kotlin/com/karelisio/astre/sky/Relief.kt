package com.karelisio.astre.sky

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.random.Random

/** Montagnes à l'horizon, inventées mais toujours les mêmes : trois plans, du plus lointain au plus proche. */
class Relief {
    /** Hauteurs en radians, à la suite : lointain, moyen, proche, puis l'azimut suivant. La case 0 est au nord. */
    val heights = FloatArray(3 * SIZE)

    init {
        val random = Random(38) // le numéro de l'Isère
        for ((plane, shape) in Planes.withIndex()) {
            val seeds = List(OCTAVES) { octave -> FloatArray(shape.peaks shl octave) { random.nextFloat() } }
            val broad = FloatArray(shape.peaks / 3) { random.nextFloat() }
            for (i in 0 until SIZE) {
                val turn = i / SIZE.toFloat()
                var height = 0f
                var amplitude = .5f
                var weight = 1f
                for (seed in seeds) {
                    // Arêtes vives : le bruit replié. Les détails s'effacent dans les creux.
                    val crest = 1 - abs(2 * noise(seed, turn, false) - 1)
                    height += amplitude * crest * weight
                    weight = (.3f + crest).coerceAtMost(1f)
                    amplitude *= shape.roughness
                }
                heights[3 * i + plane] = (shape.base + shape.relief * height * (.35f + .9f * noise(broad, turn, true))) / DEGREES
            }
        }
    }

    /** Hauteur de la crête la plus haute, en radians, à cet azimut en radians. */
    fun ridge(azimuth: Float): Float {
        val i = 3 * (azimuth * DEGREES / 360 * SIZE).toInt().mod(SIZE)
        return max(heights[i], max(heights[i + 1], heights[i + 2]))
    }

    private fun noise(seed: FloatArray, turn: Float, smooth: Boolean): Float {
        val x = turn * seed.size
        val i = floor(x).toInt()
        val t = x - i
        val k = if (smooth) t * t * (3 - 2 * t) else t
        return seed[i % seed.size] * (1 - k) + seed[(i + 1) % seed.size] * k
    }

    private class Plane(val peaks: Int, val base: Float, val relief: Float, val roughness: Float)

    companion object {
        const val SIZE = 4096
        /** Rien ne dépasse cette hauteur, en radians. */
        const val HIGHEST = .16f
        private const val OCTAVES = 7
        private val Planes = listOf(Plane(17, 1.6f, 6.2f, .5f), Plane(23, .7f, 4f, .47f), Plane(31, .3f, 2.1f, .4f))
    }
}
