package com.karelisio.astre.sky

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.karelisio.astre.astro.Place

/** Orientation du téléphone par rapport au nord vrai. À utiliser sur le fil principal. */
class Compass(context: Context) : SensorEventListener {
    private val manager = context.getSystemService(SensorManager::class.java)
    private val sensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ?: manager.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
    val available get() = sensor != null

    /** Vrai quand la boussole a besoin d'un geste en huit. */
    var needsCalibration by mutableStateOf(false)
        private set

    private val filter = OrientationFilter()

    /** Voir [OrientationFilter.pace]. */
    var pace by filter::pace
    private val measure = FloatArray(4)
    private val screen = FloatArray(4)
    private val declination = floatArrayOf(0f, 0f, 0f, 1f)
    private var bad = false
    private var steadySince = 0L // début de l'état bon ou mauvais actuel
    private var shownSince = 0L // début de l'invitation, 0 tant que la boussole est bonne

    /** Corrige l'écart entre nord magnétique et nord vrai à cet endroit. */
    fun setPlace(place: Place) {
        val field = GeomagneticField(place.latitude.toFloat(), place.longitude.toFloat(), 0f, System.currentTimeMillis())
        declination.fill(0f)
        declination[3] = 1f
        // Azimut vrai = azimut magnétique + déclinaison, dans le sens des aiguilles d'une montre.
        turnBefore(declination, 2, -field.declination)
    }

    fun start() {
        // 5 ms : le plus rapide sans l'autorisation HIGH_SAMPLING_RATE_SENSORS.
        sensor?.let { manager.registerListener(this, it, 5000) }
        bad = false
        steadySince = 0
        shownSince = 0
    }

    fun stop() {
        manager.unregisterListener(this)
        needsCalibration = false
    }

    /**
     * Orientation lissée de l'écran dans le ciel, à lire une fois par image ; null avant la première mesure.
     * `rotation` : celle de l'affichage, de 0 à 3 quarts de tour.
     */
    fun orientation(seconds: Float, rotation: Int): FloatArray? {
        if (!filter.ready) return null
        filter.advance(seconds)
        multiply(declination, filter.value, screen)
        turnBefore(screen, 2, 90f * rotation)
        return screen
    }

    override fun onSensorChanged(event: SensorEvent) {
        event.values.copyInto(measure, 0, 0, 4)
        filter.sample(measure, event.timestamp)
        // Erreur de cap estimée, en radians ; négative ou absente si le capteur ne la donne pas.
        val error = if (event.values.size > 4) event.values[4] else -1f
        judge(event.accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW || error > .5f, event.timestamp)
    }

    /** L'invitation n'apparaît et ne disparaît que si l'état dure, et renonce au bout de 20 s : certaines boussoles restent mauvaises. */
    private fun judge(bad: Boolean, nanos: Long) {
        if (bad != this.bad) steadySince = nanos
        this.bad = bad
        if (nanos - steadySince > 1_200_000_000) {
            if (!bad) shownSince = 0 else if (shownSince == 0L) shownSince = nanos
            needsCalibration = shownSince != 0L
        }
        if (nanos - shownSince > 20_000_000_000) needsCalibration = false
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
}
