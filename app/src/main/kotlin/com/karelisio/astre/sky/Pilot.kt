package com.karelisio.astre.sky

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** Qui tient la vue : le téléphone ([following]) ou les doigts. [advance] la met à jour à chaque image. */
class Pilot(private val view: Viewpoint, animate: Boolean = true) {
    /** Faux quand le téléphone demande de réduire les animations. */
    var animate by mutableStateOf(animate)

    /** Vrai quand la vue suit le téléphone, y compris pendant le retour vers lui. */
    var following by mutableStateOf(false)
        private set

    // Visée manuelle, en degrés.
    private var azimuth = 180f
    private var altitude = 25f
    private var roll = 0f

    // Élan en pixels par seconde après le lâcher.
    private var speedX = 0f
    private var speedY = 0f

    // Retour vers le téléphone : part de `departure` (blend = 1), arrive par un ressort amorti.
    private val departure = FloatArray(4)
    private var blend = 0f
    private var blendSpeed = 0f

    private val orientation = FloatArray(4)
    private val touched = FloatArray(3)

    init {
        look(azimuth, altitude)
    }

    /** Vise une direction, en degrés, et quitte le suivi. */
    fun look(azimuth: Float, altitude: Float, roll: Float = 0f) {
        following = false
        this.azimuth = azimuth
        this.altitude = altitude
        this.roll = roll
        speedX = 0f
        speedY = 0f
        orientManually()
    }

    /** Reprend le suivi du téléphone depuis la vue actuelle. */
    fun follow() {
        if (following) return
        orientation.copyInto(departure)
        blend = if (animate) 1f else 0f
        blendSpeed = 0f
        following = true
    }

    /** Amène sous (x, y) ce qui était sous (fromX, fromY), et multiplie le grossissement par `zoom`. L'horizon se redresse. */
    fun drag(fromX: Float, fromY: Float, x: Float, y: Float, zoom: Float = 1f) {
        if (following) look(view.azimuth, view.altitude, view.roll)
        speedX = 0f
        speedY = 0f
        view.unproject(fromX, fromY, touched)
        view.field /= zoom
        // Le même point sur un écran déjà redressé.
        val c = cos(roll / DEGREES)
        val s = sin(roll / DEGREES)
        val dx = x - view.centerX
        val dy = y - view.centerY
        val levelX = view.centerX + dx * c + dy * s
        val levelY = view.centerY + dy * c - dx * s
        altitude = view.altitudeToPlace(asin(touched[2].coerceIn(-1f, 1f)) * DEGREES, levelX, levelY).coerceIn(-89f, 89f)
        azimuth = atan2(touched[0], touched[1]) * DEGREES - view.azimuthOffset(altitude, levelX, levelY)
        orientManually()
    }

    fun fling(speedX: Float, speedY: Float) {
        if (following || !animate) return
        this.speedX = speedX
        this.speedY = speedY
    }

    /** `phone` : orientation de l'écran dans le ciel, ou null sans capteur. */
    fun advance(seconds: Float, phone: FloatArray?) {
        if (following && phone != null) {
            // Ressort à amortissement critique, intégré exactement.
            val push = (blendSpeed + SPRING * blend) * seconds
            val decay = exp(-SPRING * seconds)
            blendSpeed = (blendSpeed - SPRING * push) * decay
            blend = (blend + push) * decay
            slerp(phone, departure, blend, orientation)
            view.orient(orientation)
        } else if (!following) {
            if (speedX * speedX + speedY * speedY > 100) {
                val dx = speedX * seconds
                val dy = speedY * seconds
                val decay = exp(-seconds / GLIDE_SECONDS)
                val nextX = speedX * decay
                val nextY = speedY * decay
                drag(view.centerX, view.centerY, view.centerX + dx, view.centerY + dy)
                speedX = nextX
                speedY = nextY
            }
            if (roll != 0f) {
                roll *= if (animate) exp(-seconds / LEVEL_SECONDS) else 0f
                if (abs(roll) < .02f) roll = 0f
                orientManually()
            }
        }
    }

    private fun orientManually() {
        orientation.fill(0f)
        orientation[3] = 1f
        turnBefore(orientation, 2, -azimuth)
        turnBefore(orientation, 0, 90 + altitude)
        turnBefore(orientation, 2, roll)
        view.orient(orientation)
    }

    private companion object {
        const val SPRING = 7f
        const val GLIDE_SECONDS = .32f
        const val LEVEL_SECONDS = .09f
    }
}
