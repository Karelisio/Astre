package com.karelisio.astre

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Orbit2024
import com.karelisio.astre.astro.nextSight
import com.karelisio.astre.data.Feel
import com.karelisio.astre.data.Layer
import com.karelisio.astre.data.Settings
import com.karelisio.astre.data.Spot
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.AboutScreen
import com.karelisio.astre.ui.Access
import com.karelisio.astre.ui.Accesses
import com.karelisio.astre.ui.AccessesScreen
import com.karelisio.astre.ui.FrameRate
import com.karelisio.astre.ui.Locating
import com.karelisio.astre.ui.NewsPanel
import com.karelisio.astre.ui.SettingsDoors
import com.karelisio.astre.ui.SettingsScreen
import com.karelisio.astre.ui.SkyContent
import com.karelisio.astre.ui.UpdateChoice
import com.karelisio.astre.ui.UpdatePanel
import com.karelisio.astre.ui.WELCOME_PAGES
import com.karelisio.astre.ui.WelcomePages
import com.karelisio.astre.ui.sample
import com.karelisio.astre.ui.theme.OverSkyTheme
import com.karelisio.astre.update.Answer
import com.karelisio.astre.update.Apk
import com.karelisio.astre.update.Release
import com.karelisio.astre.update.Stage
import com.karelisio.astre.update.Trouble
import com.karelisio.astre.update.Version
import java.time.Instant
import java.util.function.LongSupplier
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowBuild

/** Réglages, autorisations, accueil, mises à jour et « À propos ». */
class SettingsScreenTest : CaptureTest() {
    private val some = Accesses(setOf(Access.PLACE, Access.NOTIFICATIONS, Access.EXACT), setOf(Access.CAMERA)) {}
    private val release = Release(
        Version(0, 5, 0),
        """
        ### Nouveau
        - **Les pluies d'étoiles filantes** s'animent dans le ciel, chacune depuis son radiant.
        - Un tour guidé des constellations de la saison.

        ### Corrigé
        - Le widget suit mieux le changement d'heure.
        """.trimIndent(),
        Apk("https://github.com/Karelisio/Astre/releases/download/v0.5.0/astre.apk", 14_800_000, null),
    )

    @Test
    fun `reglages entiers`() {
        sample(TestAssets)
        RuntimeEnvironment.setQualifiers("w411dp-h2150dp")
        val settings = Settings(Spot("Grenoble", Grenoble, false), false, hidden = setOf(Layer.LINES, Layer.LAND), follow = Feel.CALM, drag = Feel.LIVELY)
        captureVariants("reglages") {
            SettingsScreen(TestAssets, settings, {}, 3, UpdateChoice("0.4.0", answer = Answer.UP_TO_DATE), SettingsDoors(), false, {}, Modifier.fillMaxSize())
        }
        RuntimeEnvironment.setQualifiers("w360dp-h780dp")
        captureVariants("reglages-360", Variant.DARK, Variant.LARGE) {
            SettingsScreen(TestAssets, Settings(null, false), {}, 3, UpdateChoice("0.4.0"), SettingsDoors(), false, {}, Modifier.fillMaxSize())
        }
    }

    @Test
    fun autorisations() {
        ShadowBuild.setManufacturer("HONOR")
        RuntimeEnvironment.setQualifiers("w411dp-h1500dp")
        captureVariants("autorisations") { AccessesScreen(some, false, {}, Modifier.fillMaxSize()) }
    }

    @Test
    fun accueil() {
        for (page in 0 until WELCOME_PAGES) {
            val granted = if (page == 2 || page == 4) Accesses(Access.entries.toSet(), emptySet()) {} else Accesses(emptySet(), if (page == 3) setOf(Access.CAMERA) else emptySet()) {}
            val look = listOf(Variant.LIGHT, Variant.RED, Variant.LARGE)[page % 3]
            captureVariants("accueil-$page", look, Variant.DARK) {
                OverSkyTheme { WelcomePages(rememberPagerState(page) { WELCOME_PAGES }, granted, if (page == 4) "Grenoble" else null, Locating.IDLE, false, {}, {}, {}, {}) }
            }
        }
        RuntimeEnvironment.setQualifiers("w360dp-h640dp")
        captureVariants("accueil-petit", Variant.LARGE) {
            OverSkyTheme { WelcomePages(rememberPagerState(1) { WELCOME_PAGES }, Accesses(emptySet(), emptySet()) {}, null, Locating.IDLE, false, {}, {}, {}, {}) }
        }
        RuntimeEnvironment.setQualifiers("w800dp-h360dp-land")
        captureVariants("accueil-paysage", Variant.DARK) {
            OverSkyTheme { WelcomePages(rememberPagerState(2) { WELCOME_PAGES }, Accesses(emptySet(), emptySet()) {}, null, Locating.IDLE, false, {}, {}, {}, {}) }
        }
    }

    /** Comme posé sur le bas de l'écran. */
    @Composable
    private fun Sheet(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.extraLarge) { content() }
    }

    private fun update(name: String, stage: Stage, variant: Variant, received: Long = 0) =
        captureVariants(name, variant) { Sheet { UpdatePanel(release, stage, { received }, false, {}, {}, {}, {}) } }

    @Test
    fun `mise a jour`() {
        for (variant in listOf(Variant.LIGHT, Variant.DARK, Variant.LARGE)) update("maj-proposee", Stage.Offered, variant)
        for (variant in listOf(Variant.DARK, Variant.RED)) update("maj-telechargement", Stage.Downloading, variant, 9_300_000)
        update("maj-echec", Stage.Failed(Trouble.OFFLINE), Variant.LIGHT)
        update("maj-echec", Stage.Failed(Trouble.FOREIGN), Variant.LARGE)
        update("maj-autorisation", Stage.Locked, Variant.DARK)
        update("maj-installation", Stage.Installing, Variant.LIGHT)
        captureVariants("maj-installee", Variant.LIGHT, Variant.RED) { Sheet { NewsPanel(release, false) {} } }
    }

    @Test
    fun `a propos`() {
        RuntimeEnvironment.setQualifiers("w411dp-h1700dp")
        captureVariants("a-propos") { AboutScreen("0.4.0", 42, {}, Modifier.fillMaxSize()) }
    }

    @Test
    fun `ciel aux couches coupees`() {
        val now = Orbit2024.nextSight(Grenoble, Instant.parse("2024-05-14T19:00:00Z").toEpochMilli())!!.sight!!.start.epochMillis + 150_000
        val state = SkyState(TestAssets, Grenoble, animate = false, clock = LongSupplier { now }).apply {
            view.resize(1233f, 2673f)
            pilot.look(200f, 30f)
            advance(16_000_000, null)
        }
        val rate = FrameRate().apply { for (i in 1L..100) drawn(i * 8_333_333) }
        captureVariants("ciel-couches", Variant.DARK, Variant.RED) {
            SkyContent(state, false, false, "Grenoble", {}, {}, {}, {}, layers = setOf(Layer.LINES, Layer.NAMES, Layer.MILKY_WAY, Layer.LAND, Layer.CARDINALS), frames = true, rate = rate)
        }
        captureVariants("ciel-compteur", Variant.LIGHT) { SkyContent(state, false, false, "Grenoble", {}, {}, {}, {}, frames = true, rate = rate) }
        RuntimeEnvironment.setQualifiers("w360dp-h780dp")
        captureVariants("barre-360", Variant.DARK, Variant.LARGE) { SkyContent(state, true, false, "Grenoble", {}, {}, {}, {}, frames = true, rate = rate) }
        RuntimeEnvironment.setQualifiers("w780dp-h360dp-land")
        captureVariants("barre-paysage", Variant.LARGE) { SkyContent(state, true, false, "Grenoble", {}, {}, {}, {}, frames = true, rate = rate) }
    }
}
