package com.karelisio.astre.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import com.karelisio.astre.astro.Course
import com.karelisio.astre.sky.GOLD
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.sky.textPaint
import com.karelisio.astre.ui.theme.LocalRedNight
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** L'étoile à quatre branches de l'icône, de rayon 1. */
internal fun brandStar() = brandPolygon().toPath().asComposePath()

internal fun brandPolygon() = RoundedPolygon.star(4, 1f, .3f, CornerRounding(.1f), CornerRounding(.35f))

/** Échelle du dessin : le temps en largeur, la hauteur dans le ciel de bas en haut. */
private class CurveScale(val course: Course, val size: Size, density: Density) {
    private val top = with(density) { 26.dp.toPx() }
    private val floor = size.height - with(density) { 38.dp.toPx() }
    private val highest = course.altitudes.max()

    /** Un astre jamais levé montre son trajet sous l'horizon : on voit ce qui lui manque. */
    val sunken = highest < 0
    val horizon = if (sunken) size.height * .36f else floor
    private val perDegree = if (sunken) (floor - horizon) / max(-2.5f * highest, 12f) else (horizon - top) / max(highest, 32f)
    val under = if (sunken) floor else horizon + with(density) { 14.dp.toPx() }

    fun x(epochMillis: Long) = course.fraction(epochMillis) * size.width
    fun y(altitude: Float) = horizon - altitude * perDegree
    fun point(epochMillis: Long) = Offset(x(epochMillis), y(course.altitude(epochMillis)))
}

/**
 * La nuit d'un astre d'un coup d'œil : sa hauteur heure par heure, au-dessus et au-dessous de l'horizon, sur les couleurs du
 * crépuscule. L'étoile dorée marque le meilleur moment, l'anneau l'instant affiché. Toujours sur fond sombre.
 */
@Composable
internal fun HeightCurve(state: SkyState, course: Course, tint: Color, modifier: Modifier) {
    val red = LocalRedNight.current
    val density = LocalDensity.current
    val ink = if (red) Color.Red else Color(0xFFF2F4FF)
    val gold = if (red) Color.Red else Color(GOLD or 0xFF000000.toInt())
    val color = if (red) Color.Red else tint
    val hours = remember(density, red) {
        density.textPaint(state.assets.font, 500, 12.sp).apply {
            textAlign = Paint.Align.CENTER
            this.color = ink.copy(alpha = .75f).toArgb()
        }
    }
    val star = remember { brandStar() }
    Box(modifier.clipToBounds()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {}.drawWithCache {
                val draw = drawCourse(CurveScale(course, size, this), star, hours, red, ink, gold, color)
                onDrawBehind { draw() }
            },
        )
        val cursor = remember(state, density, red) { CurveCursor(density, state, ink) }
        Canvas(Modifier.fillMaxSize()) {
            state.frameNanos
            with(cursor) { draw(state, course, color) }
        }
    }
}

private fun Density.drawCourse(
    scale: CurveScale, star: Path, hours: Paint, red: Boolean, ink: Color, gold: Color, color: Color,
): DrawScope.() -> Unit {
    val course = scale.course
    val (width, height) = scale.size
    val line = Path()
    course.altitudes.forEachIndexed { i, altitude ->
        val x = width * i / (course.altitudes.size - 1)
        if (i == 0) line.moveTo(x, scale.y(altitude)) else line.lineTo(x, scale.y(altitude))
    }
    val area = Path().apply {
        addPath(line)
        lineTo(width, height * 3)
        lineTo(0f, height * 3)
        close()
    }
    // Le ciel de l'heure : clair au crépuscule, presque rien au cœur de la nuit.
    val dusk = Brush.horizontalGradient(
        *Array(course.sun.size) {
            val sun = course.sun[it]
            it / (course.sun.size - 1f) to arcTint(sun, red).copy(alpha = .10f + .55f * ((sun + 18) / 18).coerceIn(0f, 1f))
        },
    )
    val rising = Brush.verticalGradient(0f to Color.Transparent, .35f to Color.Black.copy(alpha = .25f), 1f to Color.Black, endY = scale.horizon)
    val under = Brush.verticalGradient(listOf(color.copy(alpha = .42f), color.copy(alpha = .02f)), scale.y(course.altitudes.max()), scale.horizon)
    val ground = if (red) Color.Black else Color(0xFF060A18)
    // Un passage de l'ISS dure quelques minutes, une nuit des heures.
    val pass = course.pass
    val step = if (width / ((course.end - course.start) / 3_600_000f) < 30.dp.toPx()) 3 else 2
    val marks = (if (pass != null) (course.start / 60_000 + 1..course.end / 60_000).asSequence().filter { it % 2 == 0L }.map { (it * 60_000).asHour() to scale.x(it * 60_000) }
    else generateSequence(local(course.start).withMinute(0).withSecond(0).withNano(0).plusHours(1)) { it.plusHours(1) }
        .takeWhile { it.toInstant().toEpochMilli() < course.end }.filter { it.hour % step == 0 }
        .map { it.hour.toString() + " h" to scale.x(it.toInstant().toEpochMilli()) })
        .filter { it.second in 22.dp.toPx()..width - 22.dp.toPx() }.toList()
    val lit = pass?.sight?.run { scale.x(start.epochMillis)..scale.x(end.epochMillis) } ?: if (pass == null) 0f..width else 0f..0f
    val ends = listOfNotNull(course.passage.rise, course.passage.set).filter { pass == null }.map { it.toEpochMilli() }.filter { it in course.start..course.end }.map(scale::x)
    val best = course.best?.let { scale.point(it.instant.toEpochMilli()) }
    val halo = best?.let { Brush.radialGradient(listOf(gold.copy(alpha = .5f), Color.Transparent), it, 24.dp.toPx()) }
    return {
        drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, scale.size), androidx.compose.ui.graphics.Paint())
        drawRect(dusk, size = Size(width, scale.horizon))
        drawRect(rising, size = Size(width, scale.horizon), blendMode = BlendMode.DstIn)
        drawContext.canvas.restore()
        // Dans l'ombre de la Terre, l'ISS continue sans qu'on la voie.
        if (pass != null) clipRect(bottom = scale.horizon) { drawPath(line, color.copy(alpha = .3f), style = Stroke(1.5f.dp.toPx())) }
        clipRect(left = lit.start, right = lit.endInclusive, bottom = scale.horizon) {
            drawPath(area, under)
            drawPath(line, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        drawRect(ground.copy(alpha = .55f), Offset(0f, scale.horizon), Size(width, height))
        clipRect(top = scale.horizon, bottom = scale.under) {
            drawPath(line, color.copy(alpha = if (scale.sunken) .8f else .45f), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())), cap = StrokeCap.Round))
        }
        drawLine(ink.copy(alpha = .4f), Offset(0f, scale.horizon), Offset(width, scale.horizon), 1.dp.toPx())
        for ((label, x) in marks) {
            if (!scale.sunken) drawLine(ink.copy(alpha = .4f), Offset(x, scale.horizon), Offset(x, scale.horizon + 4.dp.toPx()), 1.dp.toPx())
            drawIntoCanvas { it.nativeCanvas.drawText(label, x, height - 12.dp.toPx(), hours) }
        }
        for (x in ends) {
            drawCircle(ground, 6.dp.toPx(), Offset(x, scale.horizon))
            drawCircle(color, 4.dp.toPx(), Offset(x, scale.horizon))
        }
        if (best != null && halo != null) {
            drawCircle(halo, 24.dp.toPx(), best)
            val radius = 11.dp.toPx()
            withTransform({
                translate(best.x, best.y)
                scale(radius, radius, Offset.Zero)
            }) {
                drawPath(star, ground, style = Stroke(.35f))
                drawPath(star, gold)
            }
        }
    }
}

/** L'instant affiché sur la courbe, avec la hauteur de l'astre. Redessiné à chaque image, sans allocation. */
private class CurveCursor(density: Density, state: SkyState, private val ink: Color) {
    private val dp = density.density
    private val text = density.textPaint(state.assets.font, 600, 15.sp).apply {
        color = ink.toArgb()
        setShadowLayer(4 * dp, 0f, 0f, 0xB0000000.toInt())
    }
    private val ring = Stroke(2 * dp)
    private val dashes = PathEffect.dashPathEffect(floatArrayOf(2 * dp, 4 * dp))
    private var course: Course? = null
    private var scale: CurveScale? = null
    private var best = Float.NaN
    private var shown = Int.MIN_VALUE
    private var label = ""

    fun DrawScope.draw(state: SkyState, course: Course, color: Color) {
        if (this@CurveCursor.course !== course || scale?.size != size) {
            this@CurveCursor.course = course
            scale = CurveScale(course, size, this)
            best = course.best?.instant?.toEpochMilli()?.let(scale!!::x) ?: Float.NaN
        }
        val scale = scale!!
        val now = state.epochMillis
        if (now !in course.start..course.end) return
        val altitude = course.altitude(now)
        val x = scale.x(now)
        val y = scale.y(altitude).coerceAtMost(scale.under)
        drawLine(ink.copy(alpha = .55f), Offset(x, y), Offset(x, scale.horizon), 1.2f * dp, pathEffect = dashes)
        if (abs(x - best) < 13 * dp) {
            // Le meilleur moment, c'est maintenant : l'anneau entoure l'étoile.
            drawCircle(ink, 16 * dp, Offset(best, y), style = ring)
        } else {
            drawCircle(Color.Black, 9 * dp, Offset(x, y), alpha = .5f)
            drawCircle(ink, 7.5f * dp, Offset(x, y), style = ring)
            drawCircle(color, 4 * dp, Offset(x, y))
        }
        if (altitude < 0) return
        if (altitude.roundToInt() != shown) {
            shown = altitude.roundToInt()
            label = "$shown°"
        }
        // Du côté libre : à gauche quand l'astre monte, à droite quand il descend.
        val width = text.measureText(label)
        val climbing = course.altitude(now + 60_000) > altitude
        val left = if (climbing && x - 18 * dp - width > 10 * dp || x + 18 * dp + width > size.width - 10 * dp) x - 18 * dp - width else x + 18 * dp
        drawIntoCanvas { it.nativeCanvas.drawText(label, left, y - 6 * dp, text) }
    }
}
