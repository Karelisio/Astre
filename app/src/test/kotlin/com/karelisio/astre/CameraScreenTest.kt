package com.karelisio.astre

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.sky.Lens
import com.karelisio.astre.sky.Pilot
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.sky.Viewpoint
import com.karelisio.astre.ui.CameraChoice
import com.karelisio.astre.ui.CameraPanel
import com.karelisio.astre.ui.CameraTrouble
import com.karelisio.astre.ui.SkyContent
import java.time.Instant
import java.util.Random
import java.util.function.LongSupplier
import kotlin.math.pow
import kotlin.math.sin
import org.junit.Test

/** La vue caméra, sur une fausse image : un paysage où les vrais astres sont placés par un objectif à part, décalé ou non. */
class CameraScreenTest : CaptureTest() {
    private val lens = Lens(6.81f, 9.8f, 4080, 4080, 3072, 1920, 1080, 1f..10f)

    private fun sky(date: String, azimuth: Float, altitude: Float, zoom: Float = 1f): SkyState {
        val now = Instant.parse(date).toEpochMilli()
        return SkyState(TestAssets, Grenoble, animate = false, clock = LongSupplier { now }).apply {
            pilot.look(azimuth, altitude)
            // La taille des captures.
            view.resize(1233f, 2673f)
            immersion.lens = lens
            immersion.pinch(zoom)
            advance(1, null)
            immersion.pinch(zoom)
            advance(2, null)
            pilot.follow()
            updateAim()
        }
    }

    /** Ce que verrait l'appareil photo. `drift` : erreur de la boussole, en degrés. */
    private fun DrawScope.photo(state: SkyState, day: Boolean, drift: Float) {
        val real = Viewpoint().apply {
            Pilot(this).look(state.view.azimuth + drift, state.view.altitude - drift * .6f)
            resize(size.width, size.height)
            bend = 0f
            field = lens.field(size.width, size.height, state.immersion.zoom)
        }
        val sky = state.ephemeris.sky
        fun horizon(azimuth: Float): Float {
            real.project(sin(azimuth / 57.29578f), kotlin.math.cos(azimuth / 57.29578f), 0f)
            return real.y
        }
        val ground = horizon(real.azimuth)
        if (day) drawRect(Brush.verticalGradient(listOf(Color(0xFF2F6FC4), Color(0xFF6FA8E2), Color(0xFFD5E6F3)), 0f, ground))
        else drawRect(Brush.verticalGradient(listOf(Color(0xFF07090F), Color(0xFF10131C), Color(0xFF4A3A2C)), 0f, ground))
        val random = Random(3)
        drawIntoCanvas { canvas ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            if (day) {
                // Des cumulus.
                paint.maskFilter = BlurMaskFilter(38f, BlurMaskFilter.Blur.NORMAL)
                for (c in 0..5) {
                    val x = size.width * (.1f + .19f * c)
                    val y = size.height * floatArrayOf(.30f, .16f, .40f, .24f, .47f, .36f)[c]
                    repeat(16) {
                        val low = random.nextFloat()
                        paint.color = Color(.82f + .18f * (1 - low), .86f + .14f * (1 - low), .92f + .08f * (1 - low), .75f).run { android.graphics.Color.argb(alpha, red, green, blue) }
                        canvas.nativeCanvas.drawCircle(x + 270 * (random.nextFloat() - .5f), y + 70 * (low - .5f), 34 + 46 * random.nextFloat(), paint)
                    }
                }
            } else {
                paint.maskFilter = BlurMaskFilter(2.5f, BlurMaskFilter.Blur.NORMAL)
                for (i in 0 until 160) if (real.project(sky, TestAssets.catalog.directions, i)) {
                    paint.color = Color(1f, .96f, .9f, (1.1f - .22f * TestAssets.catalog.magnitude[i]).coerceIn(.12f, 1f)).run { android.graphics.Color.argb(alpha, red, green, blue) }
                    canvas.nativeCanvas.drawCircle(real.x, real.y, 2.5f + 2 * 1.6f.pow(-TestAssets.catalog.magnitude[i]), paint)
                }
            }
            paint.maskFilter = BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL)
            for (body in listOf(SolarBody.MOON, SolarBody.JUPITER)) if (real.project(sky, sky.directions, body.ordinal)) {
                paint.color = if (day) 0xB0FFFFFF.toInt() else 0xFFFFF6E0.toInt()
                if (body == SolarBody.MOON || !day) canvas.nativeCanvas.drawCircle(real.x, real.y, if (body == SolarBody.MOON) .26f * real.pixelsPerDegree else 6f, paint)
            }
        }
        // Des toits et des arbres.
        val roofs = Path().apply {
            moveTo(0f, size.height)
            var x = 0f
            while (x < size.width) {
                val wide = 90 + 170 * random.nextFloat()
                val high = 60 + 170 * random.nextFloat()
                lineTo(x, ground + 40 - high * .6f)
                lineTo(x + wide / 2, ground + 40 - high)
                lineTo(x + wide, ground + 40 - high * .6f)
                x += wide
            }
            lineTo(size.width, size.height)
        }
        drawPath(roofs, if (day) Color(0xFF7C6A5C) else Color(0xFF0C0B0D))
        repeat(if (day) 0 else 26) { drawRect(Color(0xFFFFC46B), Offset(size.width * random.nextFloat(), ground + 60 + 500 * random.nextFloat()), Size(16f, 22f), .8f) }
    }

    private fun capture(name: String, state: SkyState, day: Boolean, vararg variants: Variant, drift: Float = 0f, hint: Boolean = false) =
        captureVariants("camera-$name", *variants) {
            SkyContent(
                state, true, false, "Grenoble", {}, {}, {}, {},
                camera = CameraChoice(true, hint) { Canvas(Modifier.fillMaxSize()) { photo(state, day, drift) } },
            )
        }

    @Test
    fun nuit() = capture("nuit", sky("2027-01-15T21:30:00Z", 180f, 28f), false, Variant.DARK, Variant.RED, Variant.LARGE)

    @Test
    fun jour() = capture("jour", sky("2027-06-12T16:00:00Z", 140f, 12f), true, Variant.DARK, Variant.LARGE)

    @Test
    fun zoom() = capture("zoom", sky("2027-01-15T21:30:00Z", 178f, 34f, 2f), false, Variant.DARK)

    @Test
    fun `aide du recalage`() = capture("aide", sky("2027-01-15T21:30:00Z", 180f, 28f), false, Variant.DARK, Variant.RED, Variant.LARGE, drift = 4f, hint = true)

    @Test
    fun `recale, au passe et guide`() {
        val state = sky("2027-01-15T21:30:00Z", 180f, 28f)
        state.pilot.align(500f, 900f, 530f, 890f)
        state.travelTo(Instant.parse("2027-01-15T22:10:00Z").toEpochMilli())
        capture("recale", state, false, Variant.DARK, Variant.LARGE)
        val guided = sky("2027-01-15T21:30:00Z", 205f, 28f)
        guided.select(Target.Body(SolarBody.JUPITER))
        guided.guide()
        guided.advance(3, null)
        capture("guidage", guided, false, Variant.DARK)
    }

    @Test
    fun paysage() {
        org.robolectric.RuntimeEnvironment.setQualifiers("w891dp-h411dp-land-xxhdpi")
        lens.turned = false
        val state = sky("2027-01-15T21:30:00Z", 180f, 28f)
        state.view.resize(2673f, 1233f)
        state.advance(3, null)
        capture("paysage", state, false, Variant.DARK, hint = true)
    }

    @Composable
    private fun Panel(trouble: CameraTrouble) = Surface { Box(Modifier.padding(top = 24.dp)) { CameraPanel(trouble, false, {}, {}) } }

    @Test
    fun refus() {
        captureVariants("camera-refus") { Panel(CameraTrouble.REFUSED) }
        captureVariants("camera-refus-definitif", Variant.LIGHT) { Panel(CameraTrouble.BLOCKED) }
        captureVariants("camera-occupee", Variant.DARK) { Panel(CameraTrouble.BUSY) }
        captureVariants("camera-absente", Variant.LIGHT) { Panel(CameraTrouble.MISSING) }
    }
}
