package com.karelisio.astre.widget

import android.graphics.Bitmap
import android.graphics.Picture
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.toPath
import com.karelisio.astre.astro.NightEvent
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.Tonight
import com.karelisio.astre.sky.GOLD
import com.karelisio.astre.sky.PortraitPainter
import com.karelisio.astre.sky.STATION
import com.karelisio.astre.sky.drawDome
import com.karelisio.astre.ui.brandStar
import com.karelisio.astre.ui.isOver
import com.karelisio.astre.ui.missingPlace
import com.karelisio.astre.ui.nightBand
import com.karelisio.astre.ui.nightStars
import com.karelisio.astre.ui.portraitShare
import com.karelisio.astre.ui.target
import java.time.Instant
import java.util.Random
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Au-delà, une image est rendue moins fine : 2,4 Mo, quand le système en accepte une quinzaine pour tout le widget. */
private const val MOST_PIXELS = 600_000f

/** Un dessin de `width` sur `height` dp, tel que le widget peut l'afficher. Demande la carte graphique, mais pas de fenêtre. */
internal fun picture(width: Float, height: Float, density: Float, draw: DrawScope.() -> Unit): Bitmap {
    val sharp = min(density, sqrt(MOST_PIXELS / (width * height)))
    val pixels = Size((width * sharp).coerceAtLeast(1f), (height * sharp).coerceAtLeast(1f))
    val picture = Picture()
    CanvasDrawScope().draw(Density(sharp), LayoutDirection.Ltr, Canvas(picture.beginRecording(pixels.width.toInt(), pixels.height.toInt())), pixels, draw)
    picture.endRecording()
    return Bitmap.createBitmap(picture, picture.width, picture.height, Bitmap.Config.ARGB_8888)
}

private fun night(red: Boolean) = if (red) Color(0xFF140000) else Color(0xFF0E1530)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun DrawScope.cookie(draw: DrawScope.() -> Unit) {
    val shape = MaterialShapes.Cookie12Sided.toPath().asComposePath()
    shape.transform(Matrix().apply { scale(size.width, size.height) })
    clipPath(shape) { draw() }
}

/** La Lune de cette nuit et sa vraie phase, dans un hublot. */
internal fun DrawScope.moonArt(painter: PortraitPainter, sky: Sky, red: Boolean) = cookie {
    drawRect(if (red) Brush.verticalGradient(listOf(Color(0xFF0A0000), Color(0xFF260000))) else Brush.verticalGradient(listOf(Color(0xFF0B1230), Color(0xFF24377C))))
    val random = Random(11)
    repeat(34) {
        drawCircle(if (red) Color.Red else Color.White, size.width * (.002f + .006f * random.nextFloat()), Offset(size.width * random.nextFloat(), size.height * random.nextFloat()), alpha = .25f + .5f * random.nextFloat())
    }
    val side = size.width * .76f
    val glow = if (red) Color(0xFF6A0000) else Color(0xFFB9C3FE)
    drawCircle(Brush.radialGradient(.5f to glow.copy(alpha = .28f), 1f to Color.Transparent, radius = size.width * .56f), size.width * .56f)
    portrait(painter, Target.Body(SolarBody.MOON), sky, center, side)
}

internal fun DrawScope.placeArt(red: Boolean) = cookie { missingPlace(red, .5f, nightStars()) }

private fun DrawScope.portrait(painter: PortraitPainter, target: Target, sky: Sky, at: Offset, side: Float) = drawIntoCanvas {
    painter.draw(it.nativeCanvas, target, sky, at.x - side / 2, at.y - side / 2, side, PortraitPainter.STILL)
}

/** Un astre dans son rond de nuit, ou le chemin de l'ISS sur la voûte. */
internal fun DrawScope.eventArt(event: NightEvent, tonight: Tonight, painter: PortraitPainter, red: Boolean) {
    if (event is NightEvent.Station) {
        drawRoundRect(night(red), cornerRadius = CornerRadius(12.dp.toPx()))
        val radius = min(size.width / 2.3f, size.height - 12.dp.toPx())
        drawIntoCanvas {
            drawDome(it.nativeCanvas, event.pass, size.width / 2, size.height - 6.dp.toPx(), radius, .8f * density, if (red) Color.Red.toArgb() else STATION or 0xFF000000.toInt(), (if (red) Color.Red else Color.White).copy(alpha = .28f).toArgb())
        }
    } else pearl(event, tonight, painter, red, center, size.minDimension, false)
}

private fun DrawScope.pearl(event: NightEvent, tonight: Tonight, painter: PortraitPainter, red: Boolean, at: Offset, side: Float, over: Boolean) {
    drawCircle(night(red), side / 2, at)
    drawCircle((if (red) Color.Red else Color.White).copy(alpha = .22f), side / 2, at, style = Stroke(1.dp.toPx()))
    val target = event.target(painter.catalog)
    portrait(painter, target, Sky(Instant.ofEpochMilli(event.epochMillis), tonight.arc.night.place), at, side * portraitShare(target))
    // Ce qui est passé s'éteint à moitié.
    if (over) drawCircle(night(red), side / 2, at, .5f)
}

/** La nuit de gauche à droite, sur le ciel de chaque heure : la ligne du temps, dorée jusqu'à maintenant, et ses perles. */
internal fun DrawScope.bandArt(tonight: Tonight, beads: List<NightEvent>, scale: BandScale, painter: PortraitPainter, red: Boolean) {
    val arc = tonight.arc
    nightBand(arc, 0f, size.width, red, { scale.time(it / density) }, across = true)
    val ink = if (red) Color.Red else Color.White
    val gold = if (red) Color.Red else Color(GOLD or 0xFF000000.toInt())
    val land = if (red) Color(0xFF080000) else Color(0xFF0B1230)
    for ((rise, alpha) in listOf(20f to .3f, 9f to .42f)) {
        val hills = Path().apply {
            moveTo(0f, size.height)
            for (i in 0..80) {
                val x = i / 80f
                lineTo(size.width * x, size.height - (rise + 4 * sin(9f * x + rise) + 2.5f * sin(23f * x + rise)).dp.toPx())
            }
            lineTo(size.width, size.height)
        }
        drawPath(hills, land, alpha)
    }
    val y = (PEARL_TOP + PEARL / 2f).dp.toPx()
    val from = scale.first.dp.toPx()
    val to = scale.last.dp.toPx()
    drawLine(ink.copy(alpha = .35f), Offset(from, y), Offset(to, y), 2.dp.toPx(), StrokeCap.Round)
    val now = scale.x(tonight.now).dp.toPx()
    if (now > from) drawLine(gold.copy(alpha = .9f), Offset(from, y), Offset(min(now, to), y), 2.dp.toPx(), StrokeCap.Round)
    // Les heures rondes.
    var hour = (arc.start / HOUR + 1) * HOUR
    while (hour < arc.end) {
        drawCircle(ink, 1.6.dp.toPx(), Offset(scale.x(hour).dp.toPx(), y), .6f)
        hour += HOUR
    }
    for (event in beads) pearl(event, tonight, painter, red, Offset(scale.x(event.epochMillis).dp.toPx(), y), PEARL.dp.toPx(), event.isOver(tonight.now))
    if (tonight.now !in arc.start..arc.end) return
    // Maintenant : un fil d'or sur toute la hauteur et l'étoile de l'icône ; au-dessus d'une perle, plus petite, sans rien cacher.
    val near = beads.minOfOrNull { abs(scale.x(it.epochMillis).dp.toPx() - now) } ?: size.width
    val clear = near > (PEARL / 2 + 8).dp.toPx()
    val bottom = if (near > scale.first.dp.toPx()) size.height else if (clear) y else 0f
    if (bottom > 0) drawLine(Brush.verticalGradient(0f to gold, .6f to gold.copy(alpha = .5f), 1f to Color.Transparent, endY = size.height), Offset(now, 0f), Offset(now, bottom), 1.5.dp.toPx())
    val star = brandStar()
    val reach = (if (clear) 8.dp else 5.5.dp).toPx()
    translate(now, if (clear) y else 8.dp.toPx()) {
        scale(1.4f * reach, 1.4f * reach, Offset.Zero) { drawPath(star, land) }
        scale(reach, reach, Offset.Zero) { drawPath(star, gold) }
    }
}

private const val HOUR = 3_600_000L
