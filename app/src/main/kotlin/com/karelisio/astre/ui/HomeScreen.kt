package com.karelisio.astre.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import com.karelisio.astre.R
import com.karelisio.astre.ui.theme.LocalRedNight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private class Sky(val gradient: List<Color>, val ink: Color, val star: Color, val gold: Color)

private val Dusk = Sky(
    listOf(Color(0xFF14225C), Color(0xFF22397F), Color(0xFF4A5A9E), Color(0xFF6A5A88)),
    Color.White, Color(0xFFE3EAFF), Color(0xFFFFD27A),
)
private val Night = Sky(
    listOf(Color(0xFF050818), Color(0xFF0B1230), Color(0xFF16225A), Color(0xFF0D1538)),
    Color(0xFFEEF1FF), Color(0xFFC9D6FF), Color(0xFFF5BE4F),
)
private val RedNight = Sky(
    listOf(Color.Black, Color.Black, Color(0xFF1A0000), Color.Black),
    Color.Red, Color(0xFFC80000), Color.Red,
)

// Tracés de constellations du ciel d'été boréal : ascension droite (h), déclinaison (°), magnitude.
private val Constellations = listOf(
    // Cygne
    listOf(20.69, 45.3, 1.25, 20.37, 40.3, 2.2, 19.94, 35.1, 3.9, 19.51, 28.0, 3.1),
    listOf(19.50, 51.7, 3.8, 19.75, 45.1, 2.9, 20.37, 40.3, 2.2, 20.77, 34.0, 2.5, 21.22, 30.2, 3.2),
    // Dragon
    listOf(
        17.94, 51.5, 2.2, 17.51, 52.3, 2.8, 17.54, 55.2, 4.9, 17.89, 56.9, 3.7, 17.94, 51.5, 2.2,
    ),
    listOf(
        17.89, 56.9, 3.7, 19.21, 67.7, 3.1, 19.80, 70.3, 3.8, 18.35, 72.7, 3.6, 17.15, 65.7, 3.2,
        16.40, 61.5, 2.7, 16.03, 58.6, 4.0, 15.42, 59.0, 3.3, 14.07, 64.4, 3.7, 12.56, 69.8, 3.9, 11.52, 69.3, 3.8,
    ),
    // Petite Ourse
    listOf(
        2.53, 89.3, 2.0, 17.54, 86.6, 4.4, 16.77, 82.0, 4.2, 15.73, 77.8, 4.3, 14.85, 74.2, 2.1,
        15.35, 71.8, 3.0, 16.29, 75.8, 5.0, 15.73, 77.8, 4.3,
    ),
    // Céphée
    listOf(21.31, 62.6, 2.5, 21.48, 70.6, 3.2, 23.66, 77.6, 3.2, 22.83, 66.2, 3.5, 22.18, 58.2, 3.4, 21.31, 62.6, 2.5),
    // Hercule
    listOf(16.69, 31.6, 2.8, 16.71, 38.9, 3.5, 17.25, 36.8, 3.2, 17.00, 30.9, 3.9, 16.69, 31.6, 2.8, 16.50, 21.5, 2.8),
    listOf(17.00, 30.9, 3.9, 17.25, 24.8, 3.1, 17.24, 14.4, 3.1),
    // Couronne boréale
    listOf(15.55, 31.4, 4.1, 15.46, 29.1, 3.7, 15.58, 26.7, 2.2, 15.71, 26.3, 3.8, 15.96, 26.9, 4.1),
    // Aigle
    listOf(19.77, 10.6, 2.7, 19.85, 8.9, 0.8, 19.92, 6.4, 3.7),
)
private const val VEGA_RA = 18.62
private const val VEGA_DEC = 38.8

/** Accueil provisoire : Véga, étoile de l'icône, sur le cercle qu'elle décrit autour du pôle céleste. */
@Composable
fun HomeScreen() {
    val sky = if (LocalRedNight.current) RedNight else if (isSystemInDarkTheme()) Night else Dusk
    val measurer = rememberTextMeasurer()
    val vegaLabel = measurer.measure(stringResource(R.string.star_vega), MaterialTheme.typography.labelLarge)

    Column(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val background = Brush.verticalGradient(sky.gradient)
                val vega = Offset(size.width * .46f, size.height * .36f)
                val degree = min(size.width, size.height) / 54f
                // Projection polaire équidistante ; le pôle est en bas à droite, comme le centre de l'arc de l'icône.
                val orbit = (90 - VEGA_DEC.toFloat()) * degree
                val pole = vega + Offset(orbit * cos(PI / 3).toFloat(), orbit * sin(PI / 3).toFloat())
                fun project(ra: Double, dec: Double): Offset {
                    val angle = PI * 4 / 3 + (ra - VEGA_RA) * PI / 12
                    return pole + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * ((90 - dec.toFloat()) * degree)
                }
                val lines = Path()
                val stars = Constellations.flatMap { figure ->
                    figure.chunked(3).mapIndexed { i, (ra, dec, magnitude) ->
                        val at = project(ra, dec)
                        if (i == 0) lines.moveTo(at.x, at.y) else lines.lineTo(at.x, at.y)
                        at to 3.4.dp.toPx() * 10.0.pow(-.13 * magnitude).toFloat()
                    }
                }.distinct()
                val reach = 74.dp.toPx()
                val star = starPath(vega, reach)
                val starFill = Brush.linearGradient(
                    listOf(lerp(sky.gold, sky.ink, .6f), sky.gold), vega - Offset(reach, reach) * .5f, vega + Offset(reach, reach) * .5f,
                )
                val halo = Brush.radialGradient(
                    0f to sky.gold.copy(alpha = .5f),
                    .3f to sky.gold.copy(alpha = .2f),
                    .6f to sky.gold.copy(alpha = .06f),
                    1f to sky.gold.copy(alpha = 0f),
                    center = vega,
                    radius = 210.dp.toPx(),
                )
                // S'efface vers le bas (150°) pour ne pas traverser le texte.
                val orbitFade = Brush.sweepGradient(
                    .42f to sky.gold.copy(alpha = 0f), .6f to sky.gold, 1f to sky.gold, center = pole,
                )
                val hairline = Stroke(1.dp.toPx())

                onDrawBehind {
                    drawRect(background)
                    for (declination in 0..80 step 10) {
                        drawCircle(sky.star.copy(alpha = .1f), (90 - declination) * degree, pole, style = hairline)
                    }
                    drawPath(lines, sky.star.copy(alpha = .32f), style = hairline)
                    for ((at, radius) in stars) {
                        drawCircle(sky.star.copy(alpha = .14f), radius * 2.6f, at)
                        drawCircle(sky.star, radius, at)
                    }
                    drawRect(halo, blendMode = BlendMode.Plus)
                    drawOrbit(orbitFade, pole, orbit)
                    drawPath(star, starFill)
                    drawText(vegaLabel, sky.gold, vega + Offset(26.dp.toPx(), 30.dp.toPx()))
                }
            }
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom),
    ) {
        Text(stringResource(R.string.app_name), color = sky.ink, style = MaterialTheme.typography.displayLargeEmphasized)
        Text(
            stringResource(R.string.home_tagline),
            color = sky.ink,
            style = MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading),
        )
    }
}

/** Même étoile que ic_launcher_foreground, [reach] = longueur de la branche verticale. */
private fun starPath(center: Offset, reach: Float) = Path().apply {
    val (x, y) = center
    val wide = reach * .786f
    val near = reach * .064f
    val far = reach * .357f
    moveTo(x, y - reach)
    cubicTo(x + near, y - far, x + far, y - near, x + wide, y)
    cubicTo(x + far, y + near, x + near, y + far, x, y + reach)
    cubicTo(x - near, y + far, x - far, y + near, x - wide, y)
    cubicTo(x - far, y - near, x - near, y - far, x, y - reach)
    close()
}

/** Cercle diurne doré, interrompu autour de l'étoile (à 240° du pôle). */
private fun DrawScope.drawOrbit(brush: Brush, pole: Offset, radius: Float) {
    val gap = 6.5f
    drawArc(
        brush, 240 + gap, 360 - 2 * gap, false, pole - Offset(radius, radius), Size(radius, radius) * 2f,
        style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round),
    )
}
