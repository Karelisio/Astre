package com.karelisio.astre

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.SkyContent
import java.time.Instant
import java.util.function.LongSupplier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.robolectric.RuntimeEnvironment

/** Le ciel de Grenoble, figé à des moments choisis. */
class SkyScreenTest : CaptureTest() {
    private fun sky(date: String, azimuth: Float, altitude: Float, field: Float, roll: Float = 0f, place: Place = Grenoble): SkyState {
        val now = Instant.parse(date).toEpochMilli()
        return SkyState(TestAssets, place, animate = false, clock = LongSupplier { now }).apply {
            pilot.look(azimuth, altitude, roll)
            view.field = field
            updateAim()
        }
    }

    private fun capture(
        name: String, state: SkyState, vararg variants: Variant = arrayOf(Variant.DARK), calibrate: Boolean = false, follow: Boolean = true,
        place: String? = "Grenoble",
    ) {
        if (follow) state.pilot.follow()
        captureVariants(name, *variants) { SkyContent(state, true, calibrate, place, {}, {}, {}, {}) }
    }

    /** Décale le temps comme le ferait le doigt, éphéméride et arc compris. */
    private fun SkyState.shiftTo(date: String) = apply {
        travelTo(Instant.parse(date).toEpochMilli())
        runBlocking {
            val refresh = launch { refresh() }
            val before = ephemeris
            while (ephemeris === before) delay(1)
            refresh.cancel()
        }
        updateAim()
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
    fun `pleine lune`() = capture("ciel-pleine-lune", sky("2027-02-20T20:00:00Z", 0f, 0f, 4f).apply {
        val moon = SolarBody.MOON.ordinal
        pilot.look(ephemeris.sky.azimuth(ephemeris.sky.directions, moon), ephemeris.sky.altitude(ephemeris.sky.directions, moon))
        updateAim()
    })

    @Test
    fun etalonnage() = capture("ciel-etalonnage", sky("2027-08-04T21:30:00Z", 95f, 30f, 75f), Variant.LIGHT, Variant.RED, Variant.LARGE, calibrate = true)

    @Test
    fun `heure decalee`() = capture(
        "ciel-decale", sky("2027-01-15T17:40:00Z", 180f, 32f, 78f).shiftTo("2027-01-16T02:20:00Z"), Variant.DARK, Variant.RED, Variant.LARGE, follow = false,
    )

    @Test
    fun `matin, lecture acceleree et lieu manquant`() = capture(
        "ciel-lecture", sky("2027-09-25T05:35:00Z", 85f, 22f, 80f).apply { play(600) }, place = null,
    )

    @Test
    fun `soleil de minuit`() = capture("ciel-soleil-de-minuit", sky("2027-06-21T21:30:00Z", 340f, 15f, 80f, place = Place(69.65, 18.96)), place = "Tromsø")

    /** Le plus long nom, dans la plus grande police, sur un petit écran : rien ne doit être coupé. */
    @Test
    fun `grande police, petit ecran`() {
        RuntimeEnvironment.setQualifiers("w360dp-h780dp")
        val state = sky("2027-05-01T21:00:00Z", 180f, 45f, 60f)
        val sky = state.ephemeris.sky
        val figure = TestAssets.catalog.constellations.indexOfFirst { it.name == "Chevelure de Bérénice" }
        state.pilot.look(sky.azimuth(TestAssets.catalog.centers, figure), sky.altitude(TestAssets.catalog.centers, figure))
        state.updateAim()
        captureVariants("ciel-police-2", Variant.DARK) {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) { SkyContent(state, true, false, "Grenoble", {}, {}, {}, {}) }
        }
    }

    @Test
    fun paysage() {
        RuntimeEnvironment.setQualifiers("w891dp-h411dp-land-xxhdpi")
        capture("ciel-paysage", sky("2027-08-04T21:30:00Z", 60f, 24f, 90f), follow = false)
        capture("ciel-paysage-decale", sky("2027-06-15T15:00:00Z", 245f, 32f, 85f).shiftTo("2027-06-15T19:40:00Z"), follow = false)
    }
}
