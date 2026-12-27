package com.karelisio.astre

import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.sky.SkyAssets
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.SkyContent
import java.time.Instant
import java.util.function.LongSupplier
import org.junit.Test
import org.robolectric.RuntimeEnvironment

/** Le ciel de Grenoble, figé à des moments choisis. */
class SkyScreenTest : CaptureTest() {
    private fun sky(date: String, azimuth: Float, altitude: Float, field: Float, roll: Float = 0f): SkyState {
        val now = Instant.parse(date).toEpochMilli()
        return SkyState(Assets, Grenoble, animate = false, clock = LongSupplier { now }).apply {
            pilot.look(azimuth, altitude, roll)
            view.field = field
            updateAim()
        }
    }

    private fun capture(name: String, state: SkyState, vararg variants: Variant = arrayOf(Variant.DARK), calibrate: Boolean = false, follow: Boolean = true) {
        if (follow) state.pilot.follow()
        captureVariants(name, *variants) { SkyContent(state, canFollow = true, needsCalibration = calibrate) }
    }

    @Test
    fun orion() = capture("ciel-orion", sky("2027-01-15T21:30:00Z", 180f, 32f, 78f), Variant.DARK, Variant.RED, Variant.LARGE)

    @Test
    fun `grande ourse`() = capture("ciel-grande-ourse", sky("2027-09-25T20:30:00Z", 345f, 32f, 90f))

    @Test
    fun `voie lactee`() = capture("ciel-voie-lactee", sky("2027-08-04T21:30:00Z", 178f, 38f, 100f))

    @Test
    fun crepuscule() = capture("ciel-crepuscule", sky("2027-02-09T17:02:00Z", 248f, 20f, 75f))

    @Test
    fun jour() = capture("ciel-jour", sky("2027-06-15T15:00:00Z", 245f, 32f, 85f))

    @Test
    fun zoom() = capture("ciel-zoom", sky("2027-01-15T21:30:00Z", 180f, 45f, 30f))

    @Test
    fun croissant() = capture("ciel-croissant", sky("2027-02-09T18:10:00Z", 0f, 0f, 12f).apply {
        val moon = SolarBody.MOON.ordinal
        pilot.look(ephemeris.sky.azimuth(ephemeris.sky.directions, moon), ephemeris.sky.altitude(ephemeris.sky.directions, moon) + 1.5f)
        updateAim()
    })

    @Test
    fun etalonnage() = capture("ciel-etalonnage", sky("2027-08-04T21:30:00Z", 95f, 30f, 75f), Variant.LIGHT, Variant.RED, Variant.LARGE, calibrate = true, follow = false)

    @Test
    fun paysage() {
        RuntimeEnvironment.setQualifiers("w891dp-h411dp-land-xxhdpi")
        capture("ciel-paysage", sky("2027-08-04T21:30:00Z", 60f, 24f, 90f), follow = false)
    }

    private companion object {
        val Assets by lazy { SkyAssets(RuntimeEnvironment.getApplication()) }
    }
}
