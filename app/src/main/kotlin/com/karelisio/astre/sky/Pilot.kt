package com.karelisio.astre.sky

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/** Qui tient la vue : le téléphone ([following]) ou les doigts. [advance] la met à jour à chaque image. */
class Pilot(private val view: Viewpoint, animate: Boolean = true) {
    /** Faux quand le téléphone demande de réduire les animations. */
    var animate by mutableStateOf(animate)

    /** Vrai quand la vue suit le téléphone, y compris pendant le retour vers lui. */
    var following by mutableStateOf(false)
        private set

    /** Chemin du ciel pour celui du doigt : à 1, le ciel reste sous le doigt. */
    var reach = 1f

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

    /** Vrai tant que la vue vole vers un astre ou le garde, par [chase] ; le doigt la reprend. Le remettre à vrai relance le vol. */
    var chasing = false
        set(value) {
            field = value
            chasedY = Float.NaN
            if (!value) return
            // Un élan en cours reprendrait la main sur le vol.
            speedX = 0f
            speedY = 0f
        }
    private var chasedY = Float.NaN
    private var gapAzimuth = 0f
    private var gapAltitude = 0f
    private var gapAzimuthSpeed = 0f
    private var gapAltitudeSpeed = 0f

    // Correction posée au doigt sur l'orientation du téléphone, en degrés.
    private var offsetAzimuth = 0f
    private var offsetAltitude = 0f
    private var realigning = false
    private val aligned = FloatArray(4)
    private val turning = FloatArray(4)

    /** Vrai quand [align] a décalé le ciel par rapport à ce que mesure le téléphone. */
    var corrected by mutableStateOf(false)
        private set

    private val orientation = FloatArray(4)
    private val touched = FloatArray(3)

    init {
        look(azimuth, altitude)
    }

    /** Vise une direction, en degrés, et quitte le suivi. */
    fun look(azimuth: Float, altitude: Float, roll: Float = 0f) {
        following = false
        chasing = false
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
        chasing = false
        following = true
    }

    /** Amène sous (x, y) ce qui était sous (fromX, fromY), à [reach] près, et multiplie le grossissement par `zoom`. L'horizon se redresse. */
    fun drag(fromX: Float, fromY: Float, x: Float, y: Float, zoom: Float = 1f) {
        // Un pincement garde le ciel entre les doigts.
        val reach = if (zoom == 1f) reach else 1f
        if (following) look(view.azimuth, view.altitude, view.roll)
        speedX = 0f
        speedY = 0f
        chasing = false
        view.unproject(fromX, fromY, touched)
        view.field /= zoom
        // Le même point sur un écran déjà redressé.
        val c = cos(roll / DEGREES)
        val s = sin(roll / DEGREES)
        val dx = fromX + reach * (x - fromX) - view.centerX
        val dy = fromY + reach * (y - fromY) - view.centerY
        val levelX = view.centerX + dx * c + dy * s
        val levelY = view.centerY + dy * c - dx * s
        altitude = view.altitudeToPlace(asin(touched[2].coerceIn(-1f, 1f)) * DEGREES, levelX, levelY).coerceIn(-89f, 89f)
        azimuth = atan2(touched[0], touched[1]) * DEGREES - view.azimuthOffset(altitude, levelX, levelY)
        orientManually()
    }

    /**
     * Amène sous (x, y) ce qui était sous (fromX, fromY) en corrigeant l'azimut et la hauteur que donne le téléphone, sans quitter le
     * suivi. La boussole se trompe autant avec ou sans appareil photo : la correction vaut pour tout le suivi.
     */
    fun align(fromX: Float, fromY: Float, x: Float, y: Float) {
        view.unproject(fromX, fromY, touched)
        val azimuth = atan2(touched[0], touched[1]) * DEGREES
        val altitude = asin(touched[2].coerceIn(-1f, 1f)) * DEGREES
        view.unproject(x, y, touched)
        // Au zénith, un petit geste ferait le tour de l'horizon.
        offsetAzimuth = turn(offsetAzimuth + turn(azimuth - atan2(touched[0], touched[1]) * DEGREES).coerceIn(-8f, 8f))
        offsetAltitude = (offsetAltitude + altitude - asin(touched[2].coerceIn(-1f, 1f)) * DEGREES).coerceIn(-MAX_LIFT, MAX_LIFT)
        realigning = false
        corrected = true
    }

    /** Oublie la correction de [align] : le ciel revient en douceur là où le téléphone le dit. */
    fun realign() {
        realigning = true
        corrected = false
    }

    private fun correct(phone: FloatArray): FloatArray {
        if (offsetAzimuth == 0f && offsetAltitude == 0f) return phone
        val (x, y, z, w) = phone
        val east = -2 * (x * z + y * w)
        val north = -2 * (y * z - x * w)
        val flat = hypot(east, north).coerceAtLeast(1e-4f)
        // Autour de l'horizontale de l'écran ; au zénith, elle n'existe plus et la correction s'efface.
        val lift = offsetAltitude * (4 * flat).coerceAtMost(1f) / DEGREES / 2
        turning[0] = north / flat * sin(lift)
        turning[1] = -east / flat * sin(lift)
        turning[2] = 0f
        turning[3] = cos(lift)
        multiply(turning, phone, aligned)
        turning[0] = 0f
        turning[1] = 0f
        turning[2] = -sin(offsetAzimuth / DEGREES / 2)
        turning[3] = cos(offsetAzimuth / DEGREES / 2)
        multiply(turning, aligned, aligned)
        return aligned
    }

    /**
     * Vole jusqu'à une direction du ciel, en degrés, puis la garde au milieu de l'écran, à la hauteur `y` en pixels. À appeler à
     * chaque image tant que [chasing] ; `y` et la direction peuvent bouger en route.
     */
    fun chase(azimuth: Float, altitude: Float, y: Float, seconds: Float) {
        val aim = view.altitudeToPlace(altitude, view.centerX, y).coerceIn(-89f, 89f)
        if (y != chasedY) {
            if (chasedY.isNaN()) {
                gapAzimuthSpeed = 0f
                gapAltitudeSpeed = 0f
            }
            chasedY = y
            gapAzimuth = if (animate) turn(this.azimuth - azimuth) else 0f
            gapAltitude = if (animate) this.altitude - aim else 0f
            speedX = 0f
            speedY = 0f
        }
        // Même ressort que le retour vers le téléphone, sur chaque angle : l'horizon reste droit en route.
        val decay = exp(-FLIGHT * seconds)
        val azimuthPush = (gapAzimuthSpeed + FLIGHT * gapAzimuth) * seconds
        gapAzimuthSpeed = (gapAzimuthSpeed - FLIGHT * azimuthPush) * decay
        gapAzimuth = (gapAzimuth + azimuthPush) * decay
        val altitudePush = (gapAltitudeSpeed + FLIGHT * gapAltitude) * seconds
        gapAltitudeSpeed = (gapAltitudeSpeed - FLIGHT * altitudePush) * decay
        gapAltitude = (gapAltitude + altitudePush) * decay
        this.azimuth = azimuth + gapAzimuth
        this.altitude = aim + gapAltitude
        orientManually()
    }

    fun fling(speedX: Float, speedY: Float) {
        if (following || !animate) return
        this.speedX = speedX
        this.speedY = speedY
    }

    /** `phone` : orientation de l'écran dans le ciel, ou null sans capteur. */
    fun advance(seconds: Float, phone: FloatArray?) {
        if (realigning) {
            val rest = if (animate) exp(-6 * seconds) else 0f
            offsetAzimuth *= rest
            offsetAltitude *= rest
            if (hypot(offsetAzimuth, offsetAltitude) < .01f) {
                offsetAzimuth = 0f
                offsetAltitude = 0f
                realigning = false
            }
        }
        if (following && phone != null) {
            // Ressort à amortissement critique, intégré exactement.
            val push = (blendSpeed + SPRING * blend) * seconds
            val decay = exp(-SPRING * seconds)
            blendSpeed = (blendSpeed - SPRING * push) * decay
            blend = (blend + push) * decay
            slerp(correct(phone), departure, blend, orientation)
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
        const val MAX_LIFT = 45f
        const val FLIGHT = 4.5f
        const val GLIDE_SECONDS = .32f
        const val LEVEL_SECONDS = .09f
    }
}
