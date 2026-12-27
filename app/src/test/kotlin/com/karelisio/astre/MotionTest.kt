package com.karelisio.astre

import android.graphics.Picture
import android.widget.ImageView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.sky.Lens
import com.karelisio.astre.sky.SkyPainter
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.Sight
import com.karelisio.astre.ui.Spark
import com.karelisio.astre.ui.kindle
import com.karelisio.astre.ui.theme.LocalRedNight
import java.time.Instant
import java.util.function.LongSupplier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.robolectric.annotation.Config

private const val NIGHT = "2027-01-15T21:30:00Z"
private const val HOUR = 3_600_000L
private const val WIDTH = 616
private const val HEIGHT = 1336

/** Les grands gestes de l'appli, arrêtés à des instants choisis : le ciel avance image par image, à l'horloge du test. Demi-définition : assez pour juger, quatre fois moins à peindre. */
@Config(qualifiers = HALF)
class MotionTest : CaptureTest() {
    private fun sky(azimuth: Float, altitude: Float, field: Float, date: String = NIGHT, camera: Boolean = false): SkyState {
        val now = Instant.parse(date).toEpochMilli()
        return SkyState(TestAssets, Grenoble, clock = LongSupplier { now }).apply {
            view.resize(WIDTH.toFloat(), HEIGHT.toFloat())
            pilot.look(azimuth, altitude)
            view.field = field
            if (camera) {
                immersion.lens = Lens(6.81f, 9.8f, 4080, 4080, 3072, 1920, 1080, 1f..10f)
                repeat(400) { advance(8_000_000L * it, null) }
            }
            updateAim()
        }
    }

    /**
     * Joue la scène en images de 16 ms et montre la dernière. `refresh` : recalculer la lumière à la fin, comme l'appli ; `each` reçoit
     * les secondes écoulées avant chaque image.
     */
    @Composable
    private fun Film(seconds: Float, sight: Boolean = false, refresh: Boolean = false, scene: () -> Pair<SkyState, (Float) -> Unit>) {
        val density = LocalDensity.current
        val red = LocalRedNight.current
        // Joué à part : le ciel change les états qu'il lit, la composition n'en finirait pas.
        val (last, filming) = remember {
            Snapshot.withoutReadObservation {
                val (state, each) = scene()
                val painter = SkyPainter(state.assets, density, red, true)
                val viewfinder = Sight(density, red)
                val picture = Picture()
                val frames = (seconds / .016f).toInt()
                val from = state.frameNanos
                for (i in 1..frames) {
                    each(i * .016f)
                    state.advance(from + 16_000_000L * i, null)
                    if (refresh && i == frames) state.refreshOnce()
                    val canvas = picture.beginRecording(WIDTH, HEIGHT)
                    painter.draw(canvas, state)
                    if (sight) viewfinder.draw(canvas, WIDTH / 2f, HEIGHT / 2f, state)
                    picture.endRecording()
                }
                picture to (state.immersion.amount > 0)
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            if (filming) drawRect(Brush.verticalGradient(listOf(Color(0xFF07090F), Color(0xFF161A26), Color(0xFF4A3A2C)).map { if (red) Color(it.red, 0f, 0f) else it }))
            drawIntoCanvas { it.nativeCanvas.drawPicture(last) }
        }
    }

    private fun still(state: SkyState): Pair<SkyState, (Float) -> Unit> = state to {}

    private fun SkyState.refreshOnce() = runBlocking {
        val before = ephemeris
        val job = launch { refresh() }
        while (ephemeris === before) delay(1)
        job.cancel()
    }

    @Test
    fun `le ciel se peuple`() {
        fun scene(name: String, seconds: Float, vararg variants: Variant) = captureVariants("mouvement-lever-$name", *variants) {
          Box(Modifier.fillMaxSize()) {
            Film(seconds) { still(sky(180f, 35f, 80f).apply { rise() }) }
            val red = LocalRedNight.current
            // L'icône du démarrage, telle que le système la pose : 288 dp au centre.
            AndroidView({ context -> ImageView(context).apply { setImageResource(if (red) R.drawable.ic_splash_red else R.drawable.ic_splash) } }, Modifier.align(Alignment.Center).size(288.dp)) { it.kindle(seconds / .9f) }
            AndroidView({ context -> Spark(context, red, 144 * context.resources.displayMetrics.density, WIDTH / 2f, HEIGHT / 2f).apply { time = seconds / .9f } }, Modifier.fillMaxSize())
          }
        }
        scene("1", .25f, Variant.DARK, Variant.RED)
        scene("2", .55f, Variant.DARK)
        scene("3", 1.0f, Variant.DARK)
        scene("4", 2.1f, Variant.DARK)
    }

    @Test
    fun `une constellation se trace`() {
        // Un court arrêt, puis une seconde et demie de tracé.
        for ((percent, seconds) in listOf(30 to .85f, 70 to 1.4f, 100 to 2.6f)) {
            captureVariants("mouvement-trace-$percent", Variant.DARK) { Film(seconds) { still(sky(180f, 44f, 78f)) } }
        }
        captureVariants("mouvement-trace-70", Variant.RED) { Film(1.4f) { still(sky(180f, 44f, 78f)) } }
        captureVariants("mouvement-trace-camera", Variant.DARK) { Film(1.4f) { still(sky(180f, 44f, 70f, camera = true)) } }
    }

    /** Posés du côté le plus libre, les noms ne sont barrés par aucun trait : au besoin, il s'interrompt. */
    @Test
    fun `les noms degages`() = captureVariants("mouvement-noms", Variant.DARK, Variant.LARGE) { Film(3f) { still(sky(181f, 41f, 30f)) } }

    /** Glisse vers Jupiter à vitesse constante, puis s'arrête dessus. */
    private fun hunt(from: Float, camera: Boolean = false): Pair<SkyState, (Float) -> Unit> {
        val state = sky(180f, 30f, 70f, camera = camera)
        val sky = state.ephemeris.sky
        val jupiter = SolarBody.JUPITER.ordinal
        val azimuth = sky.azimuth(sky.directions, jupiter)
        val altitude = sky.altitude(sky.directions, jupiter)
        state.select(Target.Body(SolarBody.JUPITER))
        state.guide()
        state.pilot.chasing = false
        return state to { t: Float -> state.pilot.look(azimuth - (from * (1 - t / .8f)).coerceAtLeast(.4f), altitude - .3f * (from * (1 - t / .8f)).coerceAtLeast(.4f)) }
    }

    @Test
    fun `le viseur se resserre, puis l'onde part`() {
        for ((name, from, seconds) in listOf(Triple("loin", 62f, .1f), Triple("milieu", 40f, .25f), Triple("proche", 40f, .62f), Triple("prise", 40f, .84f), Triple("onde-1", 40f, 1.0f), Triple("onde-2", 40f, 1.3f), Triple("onde-3", 40f, 1.8f), Triple("trouve", 40f, 3.4f))) {
            captureVariants("mouvement-guidage-$name", Variant.DARK) { Film(seconds, sight = true) { hunt(from) } }
        }
        captureVariants("mouvement-guidage-onde-2", Variant.RED) { Film(1.15f, sight = true) { hunt(40f) } }
        captureVariants("mouvement-guidage-onde-camera", Variant.DARK) { Film(1.15f, sight = true) { hunt(40f, true) } }
    }

    @Test
    fun `le ciel file jusqu'a l'heure voulue`() {
        fun voyage(name: String, hours: Long, seconds: Float, vararg variants: Variant = arrayOf(Variant.DARK), azimuth: Float = 0f, altitude: Float = 34f, camera: Boolean = false) =
            captureVariants("mouvement-voyage-$name", *variants) {
                Film(seconds, refresh = true) { still(sky(azimuth, altitude, 95f, camera = camera).apply { travelTo(now + hours * HOUR) }) }
            }
        voyage("une-heure", 1, .7f)
        voyage("nuit", 7, 1.1f, Variant.DARK, Variant.RED)
        voyage("nuit-sud", 7, 1.1f, azimuth = 180f, altitude = 30f)
        voyage("nuit-freinage", 7, 1.85f)
        voyage("mois", 24 * 60, 1.6f)
        voyage("mois-aube", 24 * 60, 1.1f, azimuth = 90f, altitude = 25f)
        voyage("camera", 7, 1.1f, camera = true)
    }
}
