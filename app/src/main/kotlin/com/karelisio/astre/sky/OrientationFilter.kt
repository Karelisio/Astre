package com.karelisio.astre.sky

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sqrt

/** Mesure qui précède de plus que ça : capteur coupé entre-temps, on repart de zéro. */
private const val STALE_NANOS = 500_000_000L

/**
 * Lissage adaptatif des orientations du capteur. La constante de temps suit la vitesse angulaire : longue au repos, où elle
 * efface le tremblement, très courte dès que le téléphone tourne. [advance] ne dépend pas du nombre d'images par seconde.
 */
class OrientationFilter {
    /** Orientation lissée, valable quand [ready]. */
    val value = FloatArray(4)
    var ready = false
        private set

    /** Vivacité : au-dessus de 1, le ciel colle au téléphone ; en dessous, il glisse derrière lui. */
    var pace = 1f

    private val target = FloatArray(4)
    private var lastNanos = 0L

    // Vitesse de rotation moyenne en degrés par seconde, par axe : le bruit s'y annule, pas le mouvement.
    private var speedX = 0f
    private var speedY = 0f
    private var speedZ = 0f

    /** Nouvelle mesure du capteur, quaternion x, y, z, w (seules les 4 premières cases comptent). */
    fun sample(measure: FloatArray, nanos: Long) {
        val dt = (nanos - lastNanos) / 1e9f
        if (!ready || nanos - lastNanos !in 0..STALE_NANOS) {
            measure.copyInto(target, 0, 0, 4)
            target.copyInto(value)
            speedX = 0f
            speedY = 0f
            speedZ = 0f
            ready = true
        } else if (dt > 0) {
            // Partie vectorielle de inverse(précédent) x mesure : l'axe fois le demi-angle.
            val (x, y, z, w) = target
            val (mx, my, mz, mw) = measure
            val sign = if (x * mx + y * my + z * mz + w * mw < 0) -1 else 1
            val degrees = sign * 2 * 180 / PI.toFloat() / dt
            val k = 1 - exp(-dt / SPEED_SECONDS)
            speedX += k * (degrees * (w * mx - x * mw - y * mz + z * my) - speedX)
            speedY += k * (degrees * (w * my + x * mz - y * mw - z * mx) - speedY)
            speedZ += k * (degrees * (w * mz - x * my + y * mx - z * mw) - speedZ)
            measure.copyInto(target, 0, 0, 4)
        }
        lastNanos = nanos
    }

    /** Rapproche [value] de la dernière mesure. À appeler à chaque image. */
    fun advance(seconds: Float) {
        if (!ready) return
        val speed = sqrt(speedX * speedX + speedY * speedY + speedZ * speedZ)
        val cutoff = pace * (REST_HERTZ + HERTZ_PER_SPEED * (speed - QUIET_SPEED).coerceAtLeast(0f))
        slerp(value, target, 1 - exp(-2 * PI.toFloat() * cutoff * seconds), value)
    }

    private companion object {
        const val SPEED_SECONDS = .1f
        const val QUIET_SPEED = 2.2f // degrés par seconde : le bruit d'un capteur posé
        const val REST_HERTZ = .45f
        const val HERTZ_PER_SPEED = .35f
    }
}
