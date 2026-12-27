package com.karelisio.astre.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import com.karelisio.astre.ui.theme.LocalRedNight
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private typealias Stars = List<Triple<Offset, Float, Float>>

/** L'image d'une autorisation, dans une forme à elle. Une fois accordée, elle change d'état. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AccessArt(access: Access, granted: Boolean, animate: Boolean, modifier: Modifier) {
    val red = LocalRedNight.current
    val stars = remember { nightStars() }
    val done by animateFloatAsState(if (granted) 1f else 0f, if (animate) MaterialTheme.motionScheme.slowSpatialSpec() else snap())
    val clock = if (animate) rememberInfiniteTransition() else null
    // Un va-et-vient, et une chute qui recommence.
    val sway = clock?.animateFloat(0f, 1f, infiniteRepeatable(tween(2100, easing = FastOutSlowInEasing), RepeatMode.Reverse))
    val fall = clock?.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)))
    val shape = when (access) {
        Access.PLACE -> MaterialShapes.Cookie12Sided
        Access.NOTIFICATIONS -> MaterialShapes.Cookie9Sided
        Access.CAMERA -> MaterialShapes.Square
        Access.EXACT -> MaterialShapes.Sunny
        Access.BATTERY -> MaterialShapes.Clover8Leaf
        Access.INSTALL -> MaterialShapes.Cookie7Sided
    }.toShape()
    Canvas(modifier.clip(shape)) {
        val t = sway?.value ?: .5f
        when (access) {
            Access.PLACE -> missingPlace(red, t * (1 - done), stars)
            Access.NOTIFICATIONS -> bell(red, t, done, stars)
            Access.CAMERA -> shutPhone(red, t, done, stars)
            Access.EXACT -> alarmClock(red, t, done, stars)
            Access.BATTERY -> battery(red, t, done, stars)
            Access.INSTALL -> arrival(red, fall?.value ?: .62f, done, stars)
        }
    }
}

private fun tint(red: Boolean, color: Long, level: Float) = if (red) Color(level, 0f, 0f) else Color(color)

/** L'or des repères, éclairé d'en haut à gauche. */
private fun gilded(red: Boolean, from: Offset, to: Offset) = Brush.linearGradient(listOf(tint(red, 0xFFFFF0C2, 1f), tint(red, 0xFFF0B541, .8f)), from, to)

private fun DrawScope.halo(color: Color, at: Offset, radius: Float) = drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), at, radius), radius, at)

/** L'ISS file au-dessus d'une cloche qui sonne. */
private fun DrawScope.bell(red: Boolean, t: Float, done: Float, stars: Stars) {
    val s = size.width
    nightLand(red, stars)
    val gold = tint(red, 0xFFF5BE4F, 1f)
    fun track(u: Float) = Offset(s * (-.04f + 1.08f * u), s * (.50f - 1.52f * u * (1 - u)))
    for (i in 0 until 40) drawLine(gold.copy(alpha = .28f), track(i / 40f), track((i + .5f) / 40f), s * .006f, StrokeCap.Round)
    val u = .30f + .42f * t
    for (i in 0 until 24) drawLine(gold.copy(alpha = .9f * (i + 1) / 24), track(u - .24f * (24 - i) / 24), track(u - .24f * (23 - i) / 24), s * .013f, StrokeCap.Round)
    val at = track(u)
    halo(tint(red, 0xFFFFF0C2, 1f).copy(alpha = .55f), at, s * .10f)
    val slope = track(u + .01f) - track(u - .01f)
    rotate(atan2(slope.y, slope.x) * 180 / PI.toFloat(), at) {
        val ink = tint(red, 0xFFFFF8E4, 1f)
        drawLine(ink, at - Offset(s * .048f, 0f), at + Offset(s * .048f, 0f), s * .009f)
        for (x in floatArrayOf(-.05f, -.027f, .027f, .05f)) drawLine(ink, at + Offset(s * x, -s * .03f), at + Offset(s * x, s * .03f), s * .014f)
        drawCircle(ink, s * .014f, at)
    }
    // La cloche se balance sous son anneau.
    val hang = Offset(.5f * s, .40f * s)
    val r = s * .17f
    halo(gold.copy(alpha = .30f), hang + Offset(0f, 1.1f * r), 2.6f * r)
    for (side in intArrayOf(-1, 1)) for (k in 0..1) {
        val far = r * (1.35f + .38f * k)
        val on = ((if (side < 0) 1 - t else t) + .35f * done).coerceIn(.15f, 1f)
        drawArc(
            gold.copy(alpha = on * (.85f - .35f * k)), if (side < 0) 150f else -30f, 60f, false, hang + Offset(-far, 1.1f * r - far), Size(2 * far, 2 * far),
            style = Stroke(s * .013f, cap = StrokeCap.Round),
        )
    }
    rotate((t - .5f) * (16 + 14 * done), hang) {
        translate(hang.x, hang.y + 1.1f * r) {
            val body = Path().apply {
                moveTo(-.98f * r, .66f * r)
                cubicTo(-.60f * r, .32f * r, -.72f * r, -.10f * r, -.62f * r, -.42f * r)
                cubicTo(-.52f * r, -.84f * r, -.26f * r, -1.02f * r, 0f, -1.02f * r)
                cubicTo(.26f * r, -1.02f * r, .52f * r, -.84f * r, .62f * r, -.42f * r)
                cubicTo(.72f * r, -.10f * r, .60f * r, .32f * r, .98f * r, .66f * r)
                close()
            }
            val metal = gilded(red, Offset(-r, -r), Offset(r, r))
            drawCircle(metal, .24f * r, Offset(0f, .72f * r))
            drawCircle(gold, .15f * r, Offset(0f, -1.12f * r), style = Stroke(.09f * r))
            drawPath(body, metal)
            drawPath(body, metal, style = Stroke(.16f * r, join = StrokeJoin.Round))
            drawPath(sparkle(Offset(0f, -.12f * r), .46f * r), tint(red, 0xFF101A44, 0f))
        }
    }
}

/** Un cadran de nuit : les dix dernières minutes avant le passage. */
private fun DrawScope.alarmClock(red: Boolean, t: Float, done: Float, stars: Stars) {
    val s = size.width
    nightLand(red, stars)
    val gold = tint(red, 0xFFF5BE4F, 1f)
    val at = Offset(.5f * s, .52f * s)
    val r = .29f * s
    val turn = -150 + 60 * (t + (1 - t) * done)
    halo(gold.copy(alpha = .22f), at, 1.7f * r)
    drawCircle(tint(red, 0xFF0B1024, 0f).copy(alpha = .86f), r, at)
    drawArc(gold.copy(alpha = .13f), -150f, 60f, true, at - Offset(r, r), Size(2 * r, 2 * r))
    drawArc(gold.copy(alpha = .38f), -150f, turn + 150, true, at - Offset(r, r), Size(2 * r, 2 * r))
    fun on(angle: Float, far: Float) = at + Offset(cos(angle * PI.toFloat() / 180), sin(angle * PI.toFloat() / 180)) * far
    for (i in 0 until 12) drawLine(tint(red, 0xFFB9C3FE, .75f), on(30f * i, r * if (i % 3 == 0) .74f else .82f), on(30f * i, r * .89f), s * if (i % 3 == 0) .012f else .007f, StrokeCap.Round)
    drawCircle(gilded(red, at - Offset(r, r), at + Offset(r, r)), r, at, style = Stroke(s * .02f))
    drawLine(tint(red, 0xFFDDE1FF, .85f), at, on(-62f + (turn + 90) / 12, r * .46f), s * .024f, StrokeCap.Round)
    drawLine(tint(red, 0xFFFFF0C2, 1f), at, on(turn, r * .70f), s * .015f, StrokeCap.Round)
    drawCircle(gold, s * .022f, at)
    // L'heure dite s'allume quand l'aiguille l'atteint.
    val near = ((turn + 110) / 20).coerceIn(0f, 1f)
    val top = on(-90f, r)
    halo(tint(red, 0xFFFFF0C2, 1f).copy(alpha = .3f + .5f * near), top, s * (.08f + .08f * near))
    drawPath(sparkle(top, s * (.06f + .035f * near)), tint(red, 0xFFFFF0C2, 1f))
}

/** Une pile garde une étoile allumée dans la nuit. */
private fun DrawScope.battery(red: Boolean, t: Float, done: Float, stars: Stars) {
    val s = size.width
    nightLand(red, stars)
    val gold = tint(red, 0xFFF5BE4F, 1f)
    val at = Offset(.5f * s, .53f * s)
    val half = Size(.155f * s, .235f * s)
    for (k in 0..2) {
        val far = s * (.30f + .085f * k + .02f * t)
        drawCircle(gold.copy(alpha = (.24f - .07f * k) * (.5f + .5f * t)), far, at, style = Stroke(s * .007f))
    }
    halo(gold.copy(alpha = .30f + .15f * done), at, .42f * s)
    val box = Rect(at.x - half.width, at.y - half.height, at.x + half.width, at.y + half.height)
    val shell = Path().apply { addRoundRect(RoundRect(box, CornerRadius(.06f * s))) }
    val metal = gilded(red, box.topLeft, box.bottomRight)
    drawRoundRect(metal, Offset(at.x - .06f * s, box.top - .045f * s), Size(.12f * s, .07f * s), CornerRadius(.02f * s))
    drawPath(shell, tint(red, 0xFF0B1024, 0f))
    clipPath(shell) {
        val level = box.bottom - 2 * half.height * (.34f + .06f * t + .52f * done)
        val wave = Path().apply {
            moveTo(box.left, box.bottom)
            for (i in 0..24) lineTo(box.left + box.width * i / 24, level + s * .012f * sin(i / 24f * 2 * PI.toFloat() + 6.28f * t))
            lineTo(box.right, box.bottom)
            close()
        }
        drawPath(wave, Brush.verticalGradient(listOf(tint(red, 0xFFF5BE4F, .75f), tint(red, 0xFFB4687A, .35f)), level, box.bottom))
    }
    drawPath(shell, metal, style = Stroke(s * .02f))
    val star = at - Offset(0f, .02f * s)
    halo(tint(red, 0xFFFFF0C2, 1f).copy(alpha = .75f), star, s * (.12f + .03f * t))
    drawPath(sparkle(star, s * (.085f + .015f * t)), tint(red, 0xFFFFFAEC, 1f))
}

/** Une étoile filante tombe dans le téléphone. `fall` : de 0, en haut, à 1, reçue. */
internal fun DrawScope.arrival(red: Boolean, fall: Float, done: Float, stars: Stars) {
    val s = size.width
    nightLand(red, stars)
    val gold = tint(red, 0xFFF5BE4F, 1f)
    val pale = tint(red, 0xFFFFF0C2, 1f)
    val home = Offset(.47f * s, .60f * s)
    rotate(-7f, home) {
        val frame = RoundRect(Rect(home.x - .175f * s, home.y - .31f * s, home.x + .175f * s, home.y + .31f * s), CornerRadius(.055f * s))
        val phone = Path().apply { addRoundRect(frame) }
        halo(gold.copy(alpha = .20f), home, .46f * s)
        drawPath(phone, Brush.verticalGradient(listOf(tint(red, 0xFF0B1024, 0f), tint(red, 0xFF1D2657, .10f)), frame.top, frame.bottom))
        // Le socle, puis ce qui est déjà arrivé.
        val low = home.y + .19f * s
        drawLine(tint(red, 0xFFB9C3FE, .5f).copy(alpha = .4f), Offset(home.x - .09f * s, low), Offset(home.x + .09f * s, low), s * .018f, StrokeCap.Round)
        val part = maxOf(done, (fall * 1.25f).coerceAtMost(1f))
        drawLine(gold, Offset(home.x - .09f * s, low), Offset(home.x + (-.09f + .18f * part) * s, low), s * .018f, StrokeCap.Round)
        drawPath(phone, gilded(red, Offset(frame.left, frame.top), Offset(frame.right, frame.bottom)), style = Stroke(s * .02f))
        drawCircle(gold.copy(alpha = .5f), .028f * s, home, style = Stroke(s * .006f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(s * .012f, s * .012f))))
    }
    fun path(u: Float) = Offset(home.x + .50f * s * (1 - u) * (1 - u) + .12f * s * (1 - u), home.y - .72f * s * (1 - u))
    val u = maxOf(done, (fall * 1.25f).coerceAtMost(1f).let { it * it * (3 - 2 * it) })
    val fade = 1 - done
    for (i in 0 until 26) {
        val from = path((u - .5f * (26 - i) / 26).coerceAtLeast(-.3f))
        val to = path((u - .5f * (25 - i) / 26).coerceAtLeast(-.3f))
        drawLine(gold.copy(alpha = fade * .85f * (i + 1) / 26), from, to, s * (.004f + .020f * i / 26), StrokeCap.Round)
    }
    val at = path(u)
    halo(pale.copy(alpha = .8f), at, s * (.10f + .05f * done))
    drawPath(sparkle(at, s * (.058f + .035f * done)), tint(red, 0xFFFFFAEC, 1f))
}

/** La coche d'une autorisation accordée : elle éclôt, puis se trace. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GrantedMark(granted: Boolean, animate: Boolean, modifier: Modifier) {
    val done = animateFloatAsState(if (granted) 1f else 0f, if (animate) MaterialTheme.motionScheme.slowSpatialSpec() else snap())
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.graphicsLayer {
            scaleX = done.value
            scaleY = done.value
            rotationZ = -70 * (1 - done.value)
        },
    ) {
        Canvas(Modifier.fillMaxSize().clip(MaterialShapes.Cookie9Sided.toShape())) {
            if (done.value <= 0) return@Canvas
            drawRect(colors.tertiary)
            val tick = Path().apply {
                moveTo(.29f * size.width, .52f * size.height)
                lineTo(.44f * size.width, .66f * size.height)
                lineTo(.71f * size.width, .37f * size.height)
            }
            val measure = PathMeasure().apply { setPath(tick, false) }
            val part = Path()
            measure.getSegment(0f, measure.length * ((done.value - .3f) / .7f).coerceIn(0f, 1f), part)
            drawPath(part, colors.onTertiary, style = Stroke(.09f * size.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
