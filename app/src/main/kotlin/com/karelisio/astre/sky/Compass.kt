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
class Compass(context: Context, place: Place) : SensorEventListener {
    private val manager = context.getSystemService(SensorManager::class.java)
    private val sensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ?: manager.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
    val available get() = sensor != null

    /** Vrai quand la boussole a besoin d'un geste en huit. */
    var needsCalibration by mutableStateOf(false)
        private set

    private val filter = OrientationFilter()
    private val measure = FloatArray(4)
    private val screen = FloatArray(4)
    private val declination = floatArrayOf(0f, 0f, 0f, 1f).also {
        // Azimut vrai = azimut magnétique + déclinaison, dans le sens des aiguilles d'une montre.
        val field = GeomagneticField(place.latitude.toFloat(), place.longitude.toFloat(), 0f, System.currentTimeMillis())
        turnBefore(it, 2, -field.declination)
    }
    private var steadySince = 0L
    private var shownSince = 0L

    fun start() {
        // 5 ms : le plus rapide sans l'autorisation HIGH_SAMPLING_RATE_SENSORS.
        sensor?.let { manager.registerListener(this, it, 5000) }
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
        if (steadySince == 0L || bad == needsCalibration) steadySince = nanos
        val gaveUp = shownSince != 0L && nanos - shownSince > 20_000_000_000
        if (needsCalibration && gaveUp) {
            needsCalibration = false
        } else if (nanos - steadySince > 1_200_000_000 && !(bad && gaveUp)) {
            needsCalibration = bad
            if (bad && shownSince == 0L) shownSince = nanos
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
}
