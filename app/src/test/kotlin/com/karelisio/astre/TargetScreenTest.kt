package com.karelisio.astre

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.data.SkySearch
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.Answer
import com.karelisio.astre.ui.SearchPanel
import com.karelisio.astre.ui.SkyContent
import com.karelisio.astre.ui.TargetSheet
import com.karelisio.astre.ui.find
import com.karelisio.astre.ui.rememberPortraitPainter
import com.karelisio.astre.ui.suggest
import java.time.Instant
import java.util.function.LongSupplier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.robolectric.RuntimeEnvironment

/** Fiches, recherche et guidage, figés à des moments choisis. */
class TargetScreenTest : CaptureTest() {
    private val catalog get() = TestAssets.catalog
    private fun star(name: String) = Target.Star(catalog.magnitude.indices.first { catalog.properName(it) == name })
    private fun figure(name: String) = Target.Figure(catalog.constellations.indexOfFirst { it.name == name })

    private fun sky(date: String, target: Target? = null, place: Place = Grenoble): SkyState {
        val now = Instant.parse(date).toEpochMilli()
        return SkyState(TestAssets, place, animate = false, clock = LongSupplier { now }).apply {
            view.resize(1233f, 2673f)
            holdAt = .33f
            view.field = 60f
            if (target == null) return@apply
            select(target)
            runBlocking {
                val refresh = launch { refreshCourse() }
                while (course == null) delay(1)
                refresh.cancel()
            }
            updateAim()
        }
    }

    /** La fiche posée sur le ciel, puis tout entière. */
    private fun card(name: String, state: SkyState, vararg variants: Variant = Variant.entries.toTypedArray()) {
        captureVariants("fiche-$name", *variants) { SkyContent(state, true, false, "Grenoble", {}, {}, {}, {}) }
        RuntimeEnvironment.setQualifiers("w411dp-h1700dp")
        captureVariants("fiche-$name-entiere", *variants) {
            Surface(color = MaterialTheme.colorScheme.surface) { TargetSheet(state, state.selection!!, rememberPortraitPainter(state), {}, {}) }
        }
    }

    @Test
    fun jupiter() = card("jupiter", sky(NIGHT, Target.Body(SolarBody.JUPITER)))

    @Test
    fun lune() = card("lune", sky(NIGHT, Target.Body(SolarBody.MOON)), Variant.LIGHT, Variant.RED)

    @Test
    fun betelgeuse() = card("betelgeuse", sky(NIGHT, star("Bételgeuse")), Variant.DARK, Variant.LARGE)

    @Test
    fun orion() = card("orion", sky(NIGHT, figure("Orion")), Variant.LIGHT, Variant.RED)

    @Test
    fun `jamais leve`() = card("jamais-levee", sky(NIGHT, star("Canopus")), Variant.DARK, Variant.LARGE)

    @Test
    fun `soleil, de jour`() = card("soleil", sky("2027-06-15T15:00:00Z", Target.Body(SolarBody.SUN)), Variant.LIGHT)

    @Test
    fun `circumpolaire, paysage`() {
        RuntimeEnvironment.setQualifiers("w891dp-h411dp-land-xxhdpi")
        val state = sky(NIGHT, star("Étoile polaire")).apply {
            view.resize(2673f, 1233f)
            select(selection)
        }
        captureVariants("fiche-paysage", Variant.DARK) { SkyContent(state, true, false, "Grenoble", {}, {}, {}, {}) }
    }

    private fun search(name: String, date: String, query: String, vararg variants: Variant) {
        val state = sky(date)
        val found = if (query.isBlank()) null else Answer(query, find(state, SkySearch(catalog), query))
        val suggestions = suggest(state)
        captureVariants("recherche-$name", *variants) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                SearchPanel(state, query, {}, found, suggestions, rememberPortraitPainter(state)) {}
            }
        }
    }

    @Test
    fun `recherche, ciel du moment`() = search("vide", NIGHT, "", Variant.LIGHT, Variant.DARK, Variant.RED, Variant.LARGE)

    @Test
    fun `recherche de jour`() = search("vide-jour", "2027-06-15T12:00:00Z", "", Variant.LIGHT)

    @Test
    fun `recherche, resultats`() = search("resultats", NIGHT, "ve", Variant.LIGHT, Variant.RED, Variant.LARGE)

    @Test
    fun `recherche sans resultat`() = search("rien", NIGHT, "zzxqk", Variant.LIGHT, Variant.RED, Variant.LARGE)

    /** Le téléphone vise à `dAzimuth` et `dAltitude` de l'astre. */
    private fun guide(name: String, target: Target, dAzimuth: Float, dAltitude: Float, vararg variants: Variant) {
        val state = sky(NIGHT, target).apply {
            val azimuth = view.azimuth
            holdAt = .5f
            select(selection)
            val altitude = view.altitude
            pilot.follow()
            pilot.look(azimuth + dAzimuth, altitude + dAltitude)
            pilot.follow()
            guide()
            // Une image, pour le verrouillage.
            advance(16_000_000, null)
            updateAim()
        }
        captureVariants("guidage-$name", *variants) { SkyContent(state, true, false, "Grenoble", {}, {}, {}, {}) }
    }

    @Test
    fun `guidage loin`() = guide("loin", Target.Body(SolarBody.JUPITER), 95f, 8f, Variant.DARK, Variant.RED, Variant.LARGE)

    @Test
    fun `guidage proche`() = guide("proche", star("Bételgeuse"), 9f, -6f, Variant.DARK)

    @Test
    fun `guidage verrouille`() = guide("verrouille", Target.Body(SolarBody.JUPITER), .3f, .2f, Variant.DARK, Variant.RED)

    @Test
    fun `guidage sous l'horizon`() = guide("sous-horizon", star("Véga"), 40f, 25f, Variant.DARK, Variant.LARGE)

    private companion object {
        const val NIGHT = "2027-01-15T21:30:00Z"
    }
}
