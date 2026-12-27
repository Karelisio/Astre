package com.karelisio.astre

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Orbit2024
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.nextSight
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.SkyContent
import com.karelisio.astre.ui.TargetSheet
import com.karelisio.astre.ui.rememberPortraitPainter
import java.time.Instant
import java.util.function.LongSupplier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.robolectric.RuntimeEnvironment

/** L'ISS dans le ciel, sur l'arc et dans sa fiche, avec l'orbite des tests. */
class IssScreenTest : CaptureTest() {
    private val pass = Orbit2024.nextSight(Grenoble, Instant.parse("2024-05-14T19:00:00Z").toEpochMilli())!!

    /** Le ciel à `seconds` du début du passage, l'orbite reçue et les passages calculés. */
    private fun sky(seconds: Int, select: Boolean): SkyState {
        val now = pass.sight!!.start.epochMillis + seconds * 1000
        return SkyState(TestAssets, Grenoble, animate = false, clock = LongSupplier { now }).apply {
            view.resize(1233f, 2673f)
            orbit = Orbit2024
            if (select) select(Target.Iss)
            runBlocking {
                val work = launch { launch { refresh() }; refreshCourse() }
                while (passes.isEmpty() || select && course == null) delay(1)
                work.cancel()
            }
            advance(16_000_000, null)
        }
    }

    @Test
    fun `dans le ciel`() {
        val state = sky(150, false).apply {
            pilot.look(ephemeris.sky.iss.azimuth.toFloat() + 14, 40f)
            view.field = 105f
            updateAim()
        }
        captureVariants("iss-ciel", Variant.DARK, Variant.RED) { SkyContent(state, false, false, "Grenoble", {}, {}, {}, {}) }
    }

    @Test
    fun fiche() {
        val state = sky(-3600, true)
        captureVariants("iss-fiche", Variant.DARK) { SkyContent(state, false, false, "Grenoble", {}, {}, {}, {}) }
        RuntimeEnvironment.setQualifiers("w411dp-h1200dp")
        captureVariants("iss-fiche-entiere", Variant.LIGHT, Variant.LARGE) {
            Surface(color = MaterialTheme.colorScheme.surface) { TargetSheet(state, Target.Iss, rememberPortraitPainter(state), {}, {}) }
        }
    }
}
