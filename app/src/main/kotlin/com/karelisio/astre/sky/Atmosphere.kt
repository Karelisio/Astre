package com.karelisio.astre.sky

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/** Valeur en x d'une ligne brisée qui passe par les points `x0, y0, x1, y1…`, constante au-delà des bouts. */
internal fun interpolate(x: Float, vararg points: Float): Float {
    if (x <= points[0]) return points[1]
    for (i in 2 until points.size step 2) {
        if (x < points[i]) return points[i - 1] + (x - points[i - 2]) / (points[i] - points[i - 2]) * (points[i + 1] - points[i - 1])
    }
    return points.last()
}

private const val GROUND = 6360.0 // rayon de la Terre, en km
private const val AIR = 100.0 // épaisseur de l'atmosphère, en km
private const val MIE_SCATTERING = 3.996e-3
private const val MIE_EXTINCTION = 8.4e-3

// Par km, pour les longueurs d'onde des primaires rouge, verte et bleue. L'ozone, un peu renforcé, donne l'heure bleue.
private val Rayleigh = doubleArrayOf(6.6e-3, 13.6e-3, 31e-3)
private val Ozone = doubleArrayOf(2.9e-3, 3.2e-3, .17e-3)

// Lumière ambiante : le ciel éclaire aussi l'air, d'où un zénith bleu quand le Soleil est déjà couché.
private val Ambient = doubleArrayOf(.05, .055, .063)
private val Dusk = doubleArrayOf(.42e-3, .72e-3, 1.2e-3)

/**
 * Lumière du Soleil diffusée par l'air : diffusion de Rayleigh et de Mie, absorption par l'ozone, ombre de la Terre. La diffusion
 * multiple est approchée. Les tables coûtent quelques dizaines de millisecondes à la création : hors du fil principal.
 */
class Atmosphere {
    // Transmittance vers l'espace, rangée par altitude (carré) puis par sinus de la hauteur (carré signé).
    private val table = FloatArray(3 * LEVELS * ANGLES).also { table ->
        for (level in 0 until LEVELS) for (angle in 0 until ANGLES) {
            val r = GROUND + .001 + AIR * (level / (LEVELS - 1.0)).pow(2)
            val u = LOWEST + (1 - LOWEST) * angle / (ANGLES - 1)
            val mu = u * abs(u)
            val step = distanceToSpace(r, mu) / STEPS
            var rayleigh = 0.0
            var mie = 0.0
            var ozone = 0.0
            for (i in 0 until STEPS) {
                val t = (i + .5) * step
                val h = (sqrt(r * r + t * t + 2 * r * t * mu) - GROUND).coerceAtLeast(0.0)
                rayleigh += exp(-h / 8)
                mie += exp(-h / 1.2)
                ozone += (1 - abs(h - 25) / 15).coerceAtLeast(0.0)
            }
            for (c in 0 until 3) {
                table[3 * (level * ANGLES + angle) + c] =
                    exp(-(rayleigh * Rayleigh[c] + mie * MIE_EXTINCTION + ozone * Ozone[c]) * step).toFloat()
            }
        }
    }

    /** Part de la lumière d'un astre, de hauteur `sine` (sinus), qui arrive à `h` km du sol ; nulle dans l'ombre de la Terre. */
    private fun transmittance(h: Double, sine: Double, out: DoubleArray) {
        val r = GROUND + h
        val limb = -sqrt(1 - (GROUND / r).pow(2))
        val lit = ((sine - limb) / .009 + .5).coerceIn(0.0, 1.0)
        val v = sqrt((h / AIR).coerceIn(0.0, 1.0)) * (LEVELS - 1)
        val u = ((sign(sine) * sqrt(abs(sine))).coerceIn(LOWEST, 1.0) - LOWEST) / (1 - LOWEST) * (ANGLES - 1)
        val i = v.toInt().coerceAtMost(LEVELS - 2)
        val j = u.toInt().coerceAtMost(ANGLES - 2)
        val a = v - i
        val b = u - j
        for (c in 0 until 3) {
            val k = 3 * (i * ANGLES + j) + c
            out[c] = lit * ((1 - b) * ((1 - a) * table[k] + a * table[k + 3 * ANGLES]) +
                b * ((1 - a) * table[k + 3] + a * table[k + 3 * ANGLES + 3]))
        }
    }

    /** Couleur (linéaire, maximum 1) que prend un astre blanc à cette hauteur, en degrés : rouge près de l'horizon. */
    fun tint(altitude: Float, out: FloatArray) {
        val color = DoubleArray(3)
        transmittance(.3, sin(altitude.coerceAtLeast(-.3f) * PI / 180), color)
        val max = color.max()
        for (c in 0 until 3) out[c] = (color[c] / max).toFloat()
    }

    /**
     * Remplit `out` de lumière rouge, verte, bleue (linéaire, déjà exposée) sur une grille : [WIDTH] azimuts, de 0° à 180° du
     * Soleil, par [HEIGHT] hauteurs, de l'horizon au zénith, serrées vers l'horizon (hauteur = 90° x (ligne / dernière)²).
     */
    fun fill(sunAltitude: Float, out: FloatArray) {
        val sunX = cos(sunAltitude * PI / 180)
        val sunZ = sin(sunAltitude * PI / 180)
        val r0 = GROUND + .3
        val sunlight = DoubleArray(3)
        val ambient = DoubleArray(3)
        val depth = DoubleArray(3)
        var total = 0.0
        var weights = 0.0
        for (row in 0 until HEIGHT) for (column in 0 until WIDTH) {
            val altitude = (row / (HEIGHT - 1.0)).pow(2) * PI / 2
            val z = sin(altitude)
            val cosine = cos(altitude) * cos(PI * column / (WIDTH - 1)) * sunX + z * sunZ
            val rayleighPhase = 3 / (16 * PI) * (1 + cosine * cosine)
            val miePhase = 3 / (8 * PI) * .36 * (1 + cosine * cosine) / (2.64 * (1.64 - 1.6 * cosine).pow(1.5)) // g = 0,8
            val length = distanceToSpace(r0, z)
            depth.fill(0.0)
            val at = 3 * (row * WIDTH + column)
            for (c in 0 until 3) out[at + c] = 0f
            for (i in 0 until SAMPLES) {
                val t = ((i + .5) / SAMPLES).pow(2) * length
                val step = length * (2 * i + 1) / (SAMPLES * SAMPLES)
                val r = sqrt(r0 * r0 + t * t + 2 * r0 * t * z)
                val h = r - GROUND
                val sunSine = (r0 * sunZ + t * cosine) / r
                val rayleigh = exp(-h / 8)
                val mie = exp(-h / 1.2)
                val ozone = (1 - abs(h - 25) / 15).coerceAtLeast(0.0)
                transmittance(h, sunSine, sunlight)
                transmittance(h + 12, sunSine + .02, ambient)
                val dusk = ((sunSine + .3) / .45).coerceIn(0.0, 1.0).pow(6)
                for (c in 0 until 3) {
                    val extinction = (rayleigh * Rayleigh[c] + mie * MIE_EXTINCTION + ozone * Ozone[c]) * step
                    val scattered = sunlight[c] * (rayleigh * Rayleigh[c] * rayleighPhase + mie * MIE_SCATTERING * miePhase) +
                        (rayleigh * Rayleigh[c] + mie * MIE_SCATTERING) * (ambient[c] * Ambient[c] + dusk * Dusk[c])
                    out[at + c] += (exp(-depth[c] - extinction / 2) * scattered * step).toFloat()
                    depth[c] += extinction
                }
            }
            val weight = .15 + .85 * row / (HEIGHT - 1)
            total += weight * luminance(out, at)
            weights += weight
        }
        // L'œil s'adapte : l'éclat moyen voulu dépend de la hauteur du Soleil, la répartition de la lumière vient du calcul.
        val exposure = interpolate(
            sunAltitude, -18f, 0f, -15f, .0012f, -12f, .005f, -9f, .018f, -7f, .036f, -5f, .068f, -3f, .12f, -1f, .18f, 1f, .24f,
            4f, .31f, 10f, .38f, 30f, .42f,
        ) / (total / weights).toFloat().coerceAtLeast(1e-20f)
        for (i in out.indices step 3) {
            val light = luminance(out, i)
            for (c in 0 until 3) out[i + c] = exposure * (light + SATURATION * (out[i + c] - light)).coerceAtLeast(0f)
        }
    }

    private fun luminance(rgb: FloatArray, i: Int) = .2126f * rgb[i] + .7152f * rgb[i + 1] + .0722f * rgb[i + 2]

    private fun distanceToSpace(r: Double, mu: Double) = -r * mu + sqrt((r * r * (mu * mu - 1) + (GROUND + AIR).pow(2)).coerceAtLeast(0.0))

    companion object {
        const val WIDTH = 64
        const val HEIGHT = 32
        private const val SAMPLES = 20
        private const val SATURATION = 1.25f
        private const val LEVELS = 48
        private const val ANGLES = 96
        private const val STEPS = 80
        private const val LOWEST = -.6
    }
}

/** Magnitude la plus faible visible au zénith à l'œil nu, selon la hauteur du Soleil. Cohérent avec `bestSighting`. */
internal fun faintestMagnitude(sunAltitude: Float): Float =
    interpolate(sunAltitude, -18f, 6.6f, -15f, 5.8f, -12f, 4.7f, -9f, 3.2f, -6f, 1.7f, -3f, -1.5f, -.8f, -3.4f, 5f, -4.6f)
