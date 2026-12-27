package com.karelisio.astre

import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.compose.setContent
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.sky.Compass
import com.karelisio.astre.sky.SkyAssets
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.sky.turnBefore
import com.karelisio.astre.ui.SkyScreen
import com.karelisio.astre.ui.theme.AstreTheme
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowSensor

/** L'écran vivant : boussole, doigts, bouton de suivi et cycle de vie. */
class SkyInteractionTest : CaptureTest() {
    private val app = RuntimeEnvironment.getApplication()
    private val sensors = shadowOf(app.getSystemService(SensorManager::class.java))
    private val sensor = ShadowSensor.newInstance(Sensor.TYPE_ROTATION_VECTOR)
    private var nanos = 1L

    private fun idle(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    /** Le téléphone vise un azimut magnétique, à 10° de hauteur, pendant une durée. */
    private fun hold(azimuth: Float, millis: Int, accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_HIGH) {
        val q = floatArrayOf(0f, 0f, 0f, 1f, .1f)
        turnBefore(q, 2, -azimuth)
        turnBefore(q, 0, 100f)
        repeat(millis / 10) {
            nanos += 10_000_000
            sensors.sendSensorEventToListeners(
                SensorEventBuilder.newBuilder().setSensor(sensor).setValues(q).setTimestamp(nanos).setAccuracy(accuracy).build(),
            )
            idle(10)
        }
    }

    @Test
    fun `suit le telephone, puis le doigt, puis revient`() {
        // Des images toutes les 8 ms de temps simulé ; sinon l'horloge avance d'elle-même et la boucle d'images ne rend jamais la main.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(8))
        sensors.addSensor(sensor)
        val state = SkyState(SkyAssets(app), Grenoble)
        val compass = Compass(app, Grenoble)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup()
        val window = activity.get().window.decorView
        fun touch(action: Int, x: Float, y: Float) {
            val now = SystemClock.uptimeMillis()
            MotionEvent.obtain(now, now, action, x, y, 0).let(window::dispatchTouchEvent)
            idle(16)
        }
        activity.get().setContent { AstreTheme { SkyScreen(state, compass) } }
        idle(100)
        assertTrue(sensors.hasListener(compass))

        hold(270f, 2500)
        // Déclinaison d'environ 3° est à Grenoble : azimut vrai = azimut magnétique + 3°.
        assertEquals(273f, state.view.azimuth, 1f)
        assertEquals(10f, state.view.altitude, .2f)
        // La direction affichée suit l'horloge réelle (delay), pas le temps simulé : on lui laisse le temps d'arriver.
        val limit = System.nanoTime() + 10_000_000_000
        while (state.aim.direction != "Plein ouest" && System.nanoTime() < limit) {
            Thread.sleep(10)
            idle(0)
        }
        assertEquals("Plein ouest", state.aim.direction)
        assertFalse(compass.needsCalibration)

        hold(270f, 2000, SensorManager.SENSOR_STATUS_UNRELIABLE)
        assertTrue(compass.needsCalibration)
        hold(270f, 2000)
        assertFalse(compass.needsCalibration)

        touch(MotionEvent.ACTION_DOWN, 300f, 1000f)
        for (i in 1..10) touch(MotionEvent.ACTION_MOVE, 300f + 40 * i, 1000f)
        touch(MotionEvent.ACTION_UP, 700f, 1000f)
        assertFalse(state.pilot.following)
        hold(270f, 1500)
        // Le ciel suit le doigt vers la droite : la visée part vers la gauche.
        assertTrue("${state.view.azimuth}", state.view.azimuth < 268)
        assertEquals(0f, state.view.roll, .1f)

        val x = window.width / 2f
        val y = window.height - 44 * window.resources.displayMetrics.density
        touch(MotionEvent.ACTION_DOWN, x, y)
        touch(MotionEvent.ACTION_UP, x, y)
        assertTrue(state.pilot.following)
        hold(270f, 2500)
        assertEquals(273f, state.view.azimuth, 1f)

        activity.pause().stop()
        assertFalse(sensors.hasListener(compass))
    }
}
