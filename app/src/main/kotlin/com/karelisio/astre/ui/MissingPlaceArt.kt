package com.karelisio.astre.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import com.karelisio.astre.ui.theme.LocalRedNight
import kotlin.random.Random

/** Un paysage de nuit sans repère : l'épingle flotte au-dessus de sa place, encore vide. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MissingPlaceArt(animate: Boolean, modifier: Modifier) {
    val red = LocalRedNight.current
    val lift = if (animate) {
        rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse))
    } else {
        null
    }
    val stars = remember { nightStars() }
    Canvas(modifier.clip(MaterialShapes.Cookie12Sided.toShape())) { missingPlace(red, lift?.value ?: .5f, stars) }
}

/** L'épingle, de sa place (0) au plus haut (1). Aussi pour le widget. */
internal fun DrawScope.missingPlace(red: Boolean, up: Float, stars: List<Triple<Offset, Float, Float>>) {
    fun tint(color: Long, redLevel: Float) = if (red) Color(redLevel, 0f, 0f) else Color(color)
    val s = size.width
    nightLand(red, stars)
    val gold = tint(0xFFF5BE4F, 1f)
    val ground = Offset(.5f * s, .83f * s)
    // La place vide, qui s'élargit quand l'épingle descend.
    val ring = s * (.115f - .025f * up)
    drawOval(gold.copy(alpha = .16f), ground - Offset(ring, ring * .34f), Size(2 * ring, .68f * ring))
    drawOval(
        gold.copy(alpha = .8f), ground - Offset(ring, ring * .34f), Size(2 * ring, .68f * ring),
        style = Stroke(s * .009f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(s * .022f, s * .026f))),
    )
    translate(ground.x, ground.y - s * (.05f + .055f * up)) {
        val r = s * .125f
        val head = Offset(0f, -2.35f * r)
        val pin = Path().apply {
            moveTo(0f, 0f)
            cubicTo(-.25f * r, -.7f * r, -r, -1.35f * r, -r, head.y)
            arcTo(Rect(head, r), 180f, 180f, false)
            cubicTo(r, -1.35f * r, .25f * r, -.7f * r, 0f, 0f)
            close()
        }
        drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = .35f), Color.Transparent), head, 2.6f * r), 2.6f * r, head)
        drawPath(pin, Brush.linearGradient(listOf(tint(0xFFFFF0C2, 1f), tint(0xFFF0B541, .8f)), Offset(-r, -3.3f * r), Offset(r, 0f)))
        drawPath(sparkle(head, .62f * r), tint(0xFF101A44, 0f))
    }
}

/** Place, rayon et opacité des étoiles de [nightLand]. */
internal fun nightStars() = Random(7).run { List(46) { Triple(Offset(nextFloat(), nextFloat() * .62f), .6f + 1.5f * nextFloat() * nextFloat(), .35f + .65f * nextFloat()) } }

/** Un ciel de nuit sur des collines, fond commun des écrans d'état. */
internal fun DrawScope.nightLand(red: Boolean, stars: List<Triple<Offset, Float, Float>>) {
    fun tint(color: Long, redLevel: Float) = if (red) Color(redLevel, 0f, 0f) else Color(color)
    val s = size.width
    drawRect(Brush.verticalGradient(0f to tint(0xFF0B1230, 0f), .55f to tint(0xFF24377C, .14f), .8f to tint(0xFF7F6DB4, .34f), 1f to tint(0xFFE79A72, .5f)))
    // Traînées autour du pôle.
    for (i in 0..5) {
        val r = s * (.2f + .12f * i)
        drawArc(
            tint(0xFFB9C3FE, .5f).copy(alpha = .16f), 200f + 23 * i, 62f + 9 * (i % 3), false,
            Offset(.68f * s - r, .26f * s - r), Size(2 * r, 2 * r), style = Stroke(s * .005f, cap = StrokeCap.Round),
        )
    }
    for ((at, radius, alpha) in stars) drawCircle(tint(0xFFF2F4FF, 1f), radius * s / 230, Offset(at.x * s, at.y * s), alpha)
    hills(tint(0xFF39407F, .2f), .70f, .67f, .74f, .64f, .72f)
    hills(tint(0xFF1D2657, .1f), .80f, .76f, .72f, .79f, .74f)
    hills(tint(0xFF0B1230, .035f), .84f, .87f, .82f, .85f, .90f)
}

/** Une crête douce qui passe par les hauteurs données, en fraction de la taille. */
private fun DrawScope.hills(color: Color, vararg heights: Float) {
    val step = size.width / (heights.size - 1)
    drawPath(
        Path().apply {
            moveTo(0f, heights[0] * size.height)
            for (i in 1 until heights.size) {
                val x = i * step
                cubicTo(x - step / 2, heights[i - 1] * size.height, x - step / 2, heights[i] * size.height, x, heights[i] * size.height)
            }
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        },
        color,
    )
}

/** L'étoile à quatre branches de l'icône. */
internal fun sparkle(at: Offset, r: Float) = Path().apply {
    val k = .24f * r
    val m = .07f * r
    moveTo(at.x, at.y - r)
    cubicTo(at.x + m, at.y - k, at.x + k, at.y - m, at.x + r, at.y)
    cubicTo(at.x + k, at.y + m, at.x + m, at.y + k, at.x, at.y + r)
    cubicTo(at.x - m, at.y + k, at.x - k, at.y + m, at.x - r, at.y)
    cubicTo(at.x - k, at.y - m, at.x - m, at.y - k, at.x, at.y - r)
    close()
}
