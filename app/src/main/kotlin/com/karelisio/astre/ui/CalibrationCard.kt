package com.karelisio.astre.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.karelisio.astre.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Invitation à étalonner la boussole : un téléphone parcourt un huit. */
@Composable
internal fun CalibrationCard(animate: Boolean) {
    // Point de départ choisi pour rester lisible à l'arrêt.
    val turn = if (animate) {
        rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)))
    } else {
        null
    }
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.widthIn(max = 480.dp).semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainerHigh,
    ) {
        Row(Modifier.padding(20.dp), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
            Canvas(Modifier.size(112.dp, 72.dp)) {
                val now = (turn?.value ?: 0f) + .12f
                for (i in 0 until STEPS) {
                    drawLine(colors.outlineVariant, eight(i / STEPS.toFloat()), eight((i + 1f) / STEPS), 3.dp.toPx(), StrokeCap.Round)
                }
                for (i in 0 until TRAIL) {
                    drawLine(
                        colors.primary.copy(alpha = (i + 1f) / TRAIL), eight(now - (TRAIL - i) / 60f), eight(now - (TRAIL - i - 1) / 60f),
                        3.dp.toPx(),
                    )
                }
                val at = eight(now)
                val body = Size(17.dp.toPx(), 30.dp.toPx())
                rotate(38 * sin(2 * PI * now).toFloat(), at) {
                    val corner = at - Offset(body.width, body.height) / 2f
                    drawRoundRect(colors.surfaceContainerHigh, corner, body, CornerRadius(4.dp.toPx()))
                    drawRoundRect(colors.primary, corner, body, CornerRadius(4.dp.toPx()), Stroke(2.5.dp.toPx()))
                    drawCircle(colors.primary, 1.5.dp.toPx(), corner + Offset(body.width / 2, body.height - 6.dp.toPx()))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.calibration_title), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.calibration_text), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private const val STEPS = 48
private const val TRAIL = 18

/** Point du huit couché à la fraction `t` du tour. */
private fun DrawScope.eight(t: Float): Offset {
    val angle = 2 * PI * t
    return center + Offset(size.width * .4f * sin(angle).toFloat(), size.height * .55f * (sin(angle) * cos(angle)).toFloat())
}
