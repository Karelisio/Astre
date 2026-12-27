package com.karelisio.astre.astro

import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

const val SUN_TEMPERATURE = 5772f

/** Température en kelvins depuis l'indice B-V (Ballesteros 2012). Sous-estimée pour les étoiles les plus chaudes. */
fun starTemperature(colorIndex: Float): Float =
    4600 * (1 / (0.92f * colorIndex + 1.7f) + 1 / (0.92f * colorIndex + 0.62f))

/** Couleur sRGB opaque (ARGB) d'un corps noir, à pleine luminosité. Lieu de Planck selon Kim et al. (2002). */
fun blackbodyColor(kelvin: Float): Int {
    val t = kelvin.toDouble().coerceIn(1667.0, 25000.0)
    val x = if (t < 4000) {
        -0.2661239e9 / (t * t * t) - 0.2343589e6 / (t * t) + 0.8776956e3 / t + 0.179910
    } else {
        -3.0258469e9 / (t * t * t) + 2.1070379e6 / (t * t) + 0.2226347e3 / t + 0.240390
    }
    val y = when {
        t < 2222 -> ((-1.1063814 * x - 1.34811020) * x + 2.18555832) * x - 0.20219683
        t < 4000 -> ((-0.9549476 * x - 1.37418593) * x + 2.09137015) * x - 0.16748867
        else -> ((3.0817580 * x - 5.87338670) * x + 3.75112997) * x - 0.37001483
    }
    val z = 1 - x - y
    val r = (3.2406 * x - 1.5372 * y - 0.4986 * z).coerceAtLeast(0.0)
    val g = (-0.9689 * x + 1.8758 * y + 0.0415 * z).coerceAtLeast(0.0)
    val b = (0.0557 * x - 0.2040 * y + 1.0570 * z).coerceAtLeast(0.0)
    val max = maxOf(r, g, b)
    fun channel(linear: Double): Int {
        val v = linear / max
        return (255 * if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1 / 2.4) - 0.055).roundToInt()
    }
    return (0xFF shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
}

/** Correction bolométrique de Flower (1996), coefficients de Torres (2010) : la part de lumière que l'œil ne voit pas. */
private fun bolometricCorrection(kelvin: Float): Double {
    val x = log10(kelvin.toDouble())
    return when {
        x < 3.70 -> ((381.476328422343 * x - 4212.78819301717) * x + 15514.4866764412) * x - 19053.7291496456
        x < 3.90 -> (((-170.623810323864 * x + 2617.24637119416) * x - 15065.1486316025) * x + 38567.2629965804) * x - 37051.0203809015
        else -> ((((78.8731721804990 * x - 1705.87278406872) * x + 14741.2923562646) * x - 63623.3812100225) * x +
            137145.973583929) * x - 118115.450538963
    }
}

/** Rayon, en rayons solaires, depuis la luminosité visible (en luminosités solaires) et la température. Ordre de grandeur. */
fun starRadius(luminosity: Float, kelvin: Float): Float {
    val total = luminosity * 10.0.pow(-0.4 * (bolometricCorrection(kelvin) - bolometricCorrection(SUN_TEMPERATURE)))
    val ratio = SUN_TEMPERATURE / kelvin
    return sqrt(total).toFloat() * ratio * ratio
}
