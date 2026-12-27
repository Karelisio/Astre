package com.karelisio.astre.ui

import android.graphics.Canvas
import android.graphics.Path as AndroidPath
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.withClip
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import com.karelisio.astre.astro.TimeArc
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.sky.textPaint
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max

/** L'astre que l'on glisse sur l'arc : l'étoile de l'icône la nuit, un soleil le jour. Redessiné à chaque image, sans allocation. */
internal class ArcCursor(density: Density, private val ink: Color, private val gold: Color, private val dark: Color) {
    private val dp = density.density
    private val morph = Morph(
        brandPolygon(),
        RoundedPolygon.star(8, .92f, .7f, CornerRounding(.12f), CornerRounding(.12f)),
    )
    private val path = AndroidPath()
    private val shape = path.asComposePath()
    private var sunny = -1f
    private val ring = Stroke(1.8f * dp)
    private val rim = Stroke(.3f)
    private val halo = Brush.radialGradient(listOf(gold.copy(alpha = .55f), gold.copy(alpha = .16f), Color.Transparent), Offset.Zero, 26 * dp)

    // Quand une nuit remplace l'autre, l'astre glisse vers sa nouvelle place au lieu de sauter.
    private var arc: TimeArc? = null
    private var fraction = 0f
    private var slip = 0f
    private var lastNanos = 0L

    fun DrawScope.draw(state: SkyState, curve: ArcShape, held: Float) {
        val seconds = ((state.frameNanos - lastNanos) / 1e9f).coerceIn(0f, .1f)
        lastNanos = state.frameNanos
        val now = state.arc.fraction(state.clockMillis)
        if (arc != null && arc !== state.arc && state.animate) slip = fraction - now
        arc = state.arc
        slip = if (abs(slip) < .001f) 0f else slip * exp(-seconds / .13f)
        fraction = now + slip

        val altitude = state.arc.sunAltitude(state.clockMillis)
        val day = ((altitude + 4) / 5).coerceIn(0f, 1f)
        if (day != sunny) {
            sunny = day
            path.rewind()
            morph.toPath(day, path)
        }
        if (state.shift != 0L && state.arc.holds(state.now, state.place)) {
            // Une épingle au-dessus de la courbe : elle ne cache ni la Lune ni les heures de lever et de coucher.
            val present = state.arc.fraction(state.now)
            val foot = if (state.arc.moon.let { it != null && abs(state.arc.fraction(it.epochMillis) - present) < .05f }) 11 * dp else 0f
            drawLine(ink, curve.point(present, foot), curve.point(present, 15 * dp), 1.6f * dp)
            drawCircle(dark, 6 * dp, curve.point(present, 17 * dp))
            drawCircle(ink, 4.2f * dp, curve.point(present, 17 * dp), style = ring)
        }
        val at = curve.point(fraction)
        val size = dp * (13 - 3 * day + 4 * held)
        withTransform({
            translate(at.x, at.y)
            scale(1 + .35f * held, 1 + .35f * held, Offset.Zero)
        }) { drawCircle(halo, 26 * dp, Offset.Zero) }
        withTransform({
            translate(at.x, at.y)
            scale(size, size, Offset.Zero)
        }) {
            drawPath(shape, dark, style = rim)
            drawPath(shape, gold)
        }
    }
}

/** L'heure en grand : quatre rouleaux de chiffres, chacun dans une case de largeur fixe. Sans allocation. */
internal class ClockFace(density: Density, state: SkyState) {
    private val text = density.textPaint(state.assets.font, 500, 46.sp)
    private val digits = Array(10) { it.toString() }
    private val widths = FloatArray(10) { text.measureText(digits[it]) }
    private val cell = widths.max() * 1.02f
    private val colon = text.measureText(":") * 1.3f
    val width = 4 * cell + colon
    val height = text.textSize * .92f
    private val baseline = height * .84f
    private val shown = FloatArray(4) { -1f }
    private var lastNanos = 0L
    private val zone = ZoneId.systemDefault().rules
    private var offsetMinute = Long.MIN_VALUE
    private var offset = 0

    fun draw(canvas: Canvas, state: SkyState, color: Int) {
        val seconds = ((state.frameNanos - lastNanos) / 1e9f).coerceIn(0f, .1f)
        lastNanos = state.frameNanos
        val ease = if (state.animate) 1 - exp(-seconds / .07f) else 1f
        if (state.minute != offsetMinute) {
            offsetMinute = state.minute
            offset = zone.getOffset(java.time.Instant.ofEpochMilli(state.minute * 60_000)).totalSeconds / 60
        }
        val minutes = (state.clockMillis.floorDiv(60_000L) + offset).mod(1440)
        canvas.withClip(0f, 0f, width, height) {
            for (i in 0 until 4) {
                val digit = when (i) {
                    0 -> minutes / 600
                    1 -> minutes / 60 % 10
                    2 -> minutes % 60 / 10
                    else -> minutes % 10
                }
                if (shown[i] < 0) shown[i] = digit.toFloat()
                // Par le plus court chemin : de 9 à 0, le rouleau avance d'un cran.
                val gap = (digit - shown[i] + 15).mod(10f) - 5
                shown[i] = if (abs(gap) < .01f) digit.toFloat() else (shown[i] + gap * ease).mod(10f)
                val low = floor(shown[i])
                val roll = shown[i] - low
                val left = i * cell + if (i > 1) colon else 0f
                drawDigit(canvas, low.toInt() % 10, left, -roll, color)
                if (roll > 0) drawDigit(canvas, (low.toInt() + 1) % 10, left, 1 - roll, color)
            }
            text.color = color
            text.alpha = 200
            canvas.drawText(":", 2 * cell + (colon - text.measureText(":")) / 2, baseline - text.textSize * .05f, text)
        }
    }

    private fun drawDigit(canvas: Canvas, digit: Int, left: Float, turn: Float, color: Int) {
        text.color = color
        text.alpha = (255 * max(0f, 1 - 1.2f * abs(turn))).toInt()
        canvas.drawText(digits[digit], left + (cell - widths[digit]) / 2, baseline + turn * height, text)
    }
}
