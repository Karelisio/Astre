package com.karelisio.astre

import androidx.compose.runtime.Composable
import com.karelisio.astre.astro.Clouds
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.Orbit2024
import com.karelisio.astre.astro.Place
import com.karelisio.astre.data.Received
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.AlertChoice
import com.karelisio.astre.ui.TonightPage
import com.karelisio.astre.ui.tonightData
import java.time.Instant
import java.util.function.LongSupplier
import kotlin.math.cos
import org.junit.Test
import org.robolectric.RuntimeEnvironment

private const val HOUR = 3_600_000L

/** « Ce soir », en entier : l'écran est assez haut pour toute la page. */
class TonightScreenTest : CaptureTest() {
    private fun page(
        name: String, at: String, place: Place = Grenoble, orbit: Orbit? = Orbit2024, alerts: Boolean = false, age: Long = 0, height: Int = 3000, loading: Boolean = false, vararg variants: Variant,
        cover: ((Int) -> Int)? = null,
    ) {
        val now = Instant.parse(at).toEpochMilli()
        val state = SkyState(TestAssets, place, animate = false, clock = LongSupplier { now })
        state.orbit = orbit
        if (cover != null) state.clouds = Received(Clouds(LongArray(240) { now / HOUR * HOUR + (it - 6) * HOUR }, IntArray(240) { cover(it - 6).coerceIn(0, 100) }), now - age)
        val data = if (loading) null else tonightData(state, orbit)
        RuntimeEnvironment.setQualifiers("w411dp-h${height}dp")
        val content: @Composable () -> Unit = { TonightPage(state, data, AlertChoice(alerts, 40, {}, {}), { _, _ -> }, {}) }
        captureVariants("soir-$name", *variants, content = content)
    }

    @Test
    fun `belle nuit avec l'ISS`() =
        page("normal", "2024-05-14T20:40:00Z", alerts = true, variants = arrayOf(Variant.DARK, Variant.RED, Variant.LIGHT)) { (18 + 16 * cos(it / 2f)).toInt() }

    @Test
    fun couvert() = page("couvert", "2024-05-14T16:00:00Z", height = 3000, variants = arrayOf(Variant.DARK)) { if (it < 60) 92 + it % 9 else 10 }

    @Test
    fun `aucun passage, pluie de meteores`() = page("aucun-passage", "2026-08-12T17:00:00Z", orbit = null, height = 2900, variants = arrayOf(Variant.LARGE)) { 55 - 3 * it }

    @Test
    fun `soleil de minuit`() = page("soleil-de-minuit", "2024-06-12T16:00:00Z", Place(69.65, 18.96), height = 2200, age = 8 * HOUR, variants = arrayOf(Variant.LIGHT)) { 30 }

    @Test
    fun chargement() = page("chargement", "2024-05-14T16:00:00Z", height = 700, loading = true, variants = arrayOf(Variant.DARK))
}
