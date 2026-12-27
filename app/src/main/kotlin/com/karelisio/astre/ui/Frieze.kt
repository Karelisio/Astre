package com.karelisio.astre.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.karelisio.astre.R
import com.karelisio.astre.astro.Clouds
import com.karelisio.astre.astro.IssPass
import com.karelisio.astre.astro.NightEvent
import com.karelisio.astre.astro.NightKind
import com.karelisio.astre.astro.Shower
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.TimeArc
import com.karelisio.astre.astro.Tonight
import com.karelisio.astre.astro.describeDirection
import com.karelisio.astre.astro.heading
import com.karelisio.astre.astro.name
import com.karelisio.astre.astro.path
import com.karelisio.astre.sky.PortraitPainter
import com.karelisio.astre.sky.STATION
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.sky.drawDome
import com.karelisio.astre.ui.theme.LocalRedNight
import java.util.Random
import kotlin.math.roundToInt
import kotlin.math.sin

private const val HOUR = 3_600_000L

/** Ce qui est posé sur la ligne du temps. `event` : null pour les repères, le Soleil et « maintenant ». */
private class Bead(val epochMillis: Long, val event: NightEvent?, @param:StringRes val label: Int = 0)

/**
 * La correspondance entre l'heure et la hauteur sur la frise. Le temps coule à pas constant, sauf là où les textes demandent plus de
 * place : tout reste posé exactement à son heure.
 */
private class NightScale(val times: LongArray, val ys: FloatArray) {
    fun y(epochMillis: Long): Float {
        val i = times.indexOfLast { it <= epochMillis }.coerceIn(0, times.size - 2)
        return ys[i] + (ys[i + 1] - ys[i]) * (epochMillis - times[i]) / (times[i + 1] - times[i]).coerceAtLeast(1)
    }

    fun time(y: Float): Long {
        val i = ys.indexOfLast { it <= y }.coerceIn(0, ys.size - 2)
        return times[i] + ((times[i + 1] - times[i]) * ((y - ys[i]) / (ys[i + 1] - ys[i]).coerceAtLeast(1f)).toDouble()).toLong()
    }
}

// Le ciel vu vers l'horizon quand le Soleil est à cette hauteur, assez sombre pour y lire du blanc.
private val SkyTints = listOf(
    -18f to Color(0xFF10163A), -12f to Color(0xFF241F58), -7f to Color(0xFF56306F), -3.5f to Color(0xFF96426A), -.8f to Color(0xFFB65D42), 2.5f to Color(0xFFAA6C55),
    7f to Color(0xFF5B7299), 20f to Color(0xFF3F6FA3),
)

private fun skyTint(sunAltitude: Float, red: Boolean): Color {
    if (red) return Color(.05f + .25f * ((sunAltitude + 18) / 17.5f).coerceIn(0f, 1f), 0f, 0f)
    val next = SkyTints.indexOfFirst { it.first >= sunAltitude }
    if (next <= 0) return (if (next == 0) SkyTints.first() else SkyTints.last()).second
    val (low, from) = SkyTints[next - 1]
    val (high, to) = SkyTints[next]
    return lerp(from, to, (sunAltitude - low) / (high - low))
}

/**
 * La nuit du coucher au lever du Soleil, de haut en bas, sur le ciel de chaque heure : ce qu'il y a à voir, à son heure, le long
 * d'une ligne, et les nuages prévus en voile à droite. `ground` : couleur de la page qui suit, celle des collines du bas.
 */
@Composable
internal fun Frieze(state: SkyState, tonight: Tonight, clouds: Clouds?, painter: PortraitPainter, ground: Color, onVisit: (Target?, Long) -> Unit) {
    val arc = tonight.arc
    val red = LocalRedNight.current
    val colors = MaterialTheme.colorScheme
    val night = nightColor()
    val beads = remember(tonight) {
        val marks = if (arc.night.kind == NightKind.NORMAL) listOf(Bead(arc.start, null, R.string.tonight_sunset), Bead(arc.end, null, R.string.tonight_sunrise))
        else listOf(Bead(arc.start, null), Bead(arc.night.midnight.toEpochMilli(), null, R.string.tonight_lowest), Bead(arc.end, null))
        (marks + tonight.events.map { Bead(it.epochMillis, it) } + listOfNotNull(Bead(tonight.now, null, R.string.time_now).takeIf { tonight.now in arc.start..arc.end })).sortedBy { it.epochMillis }
    }
    var scale by remember(beads) { mutableStateOf<NightScale?>(null) }
    val measurer = rememberTextMeasurer()
    val hours = with(LocalDensity.current) { measurer.measure("00:00", MaterialTheme.typography.titleMedium).size.width.toDp() } + 2.dp
    val line = 24.dp + hours + 36.dp
    // La ligne descend, et chaque chose apparaît sur son passage.
    val drawn = remember { Animatable(if (state.animate) 0f else 1f) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, tween(1400)) }
    val veil = remember { Animatable(if (state.animate) 0f else 1f) }
    LaunchedEffect(clouds != null) { if (clouds != null) veil.animateTo(1f, tween(900)) }
    Layout(
        { beads.forEachIndexed { i, bead -> BeadRow(state, bead, tonight.now, clouds?.at(bead.epochMillis), painter, hours, Modifier.cascade(i + 2, state.animate), onVisit) } },
        Modifier.fillMaxWidth().drawBehind { scale?.let { drawNight(it, arc, night, ground, red) } }.drawBehind {
            val known = scale ?: return@drawBehind
            if (clouds != null) drawVeil(known, arc, clouds, veil.value, if (red) Color.Red else Color.White)
            drawLine(known, line.toPx(), tonight.now, drawn.value, colors.tertiary, colors.onSurface)
        },
    ) { measurables, constraints ->
        val rows = measurables.map { it.measure(Constraints.fixedWidth(constraints.maxWidth)) }
        val lead = LEAD.toPx()
        val ys = FloatArray(rows.size)
        ys[0] = lead
        for (i in 1 until rows.size) {
            // Une nuit de douze heures tient en trois écrans au plus ; une demi-nuit d'été respire autant.
            val flow = 34.dp.toPx() * (beads[i].epochMillis - beads[i - 1].epochMillis) / HOUR
            ys[i] = ys[i - 1] + maxOf(flow, rows[i - 1].height + (if (rows[i].height < 60.dp.toPx() || rows[i - 1].height < 60.dp.toPx()) 6 else 14).dp.toPx())
        }
        val height = ys.last() + rows.last().height + 96.dp.toPx()
        val next = NightScale(LongArray(beads.size) { beads[it].epochMillis }, FloatArray(ys.size) { ys[it] + rows[it].height / 2f })
        if (scale?.ys?.contentEquals(next.ys) != true) scale = next
        layout(constraints.maxWidth, height.roundToInt()) { rows.forEachIndexed { i, row -> row.place(0, ys[i].roundToInt()) } }
    }
}

/** De la nuit de l'en-tête à la première heure. */
private val LEAD = 72.dp

private fun DrawScope.drawNight(scale: NightScale, arc: TimeArc, night: Color, ground: Color, red: Boolean) {
    val first = scale.ys.first()
    val last = scale.ys.last()
    val stops = Array(66) { i ->
        if (i == 0) 0f to night
        else {
            val y = first + (last - first) * (i - 1) / 64
            y / size.height to skyTint(arc.sunAltitude(scale.time(y)), red)
        }
    }
    drawRect(Brush.verticalGradient(*stops))
    // La nuit noire a ses étoiles.
    val random = Random(arc.start / 86_400_000)
    val ink = if (red) Color.Red else Color.White
    repeat((size.height / 26.dp.toPx()).toInt()) {
        val y = first + (last - first) * random.nextFloat()
        val dark = ((-6 - arc.sunAltitude(scale.time(y))) / 10).coerceIn(0f, 1f)
        drawCircle(ink, (.5f + .8f * random.nextFloat()).dp.toPx(), Offset(size.width * random.nextFloat(), y), alpha = dark * (.12f + .4f * random.nextFloat()))
    }
    // La page qui suit est la terre où le jour se lève.
    for ((lift, alpha) in listOf(30f to .28f, 0f to 1f)) {
        val hills = Path().apply {
            moveTo(0f, size.height)
            for (i in 0..60) {
                val x = i / 60f
                val rise = 26 + lift + (9 + lift * .3f) * sin(5.2f * x + .8f + lift) + 5 * sin(13f * x + lift)
                lineTo(size.width * x, size.height - rise.dp.toPx())
            }
            lineTo(size.width, size.height)
        }
        drawPath(hills, ground, alpha)
    }
}

/** La couverture nuageuse, heure par heure : plus elle est large, plus le ciel est bouché. */
private fun DrawScope.drawVeil(scale: NightScale, arc: TimeArc, clouds: Clouds, shown: Float, ink: Color) {
    val reach = size.width * .5f * shown
    val points = (0L..(arc.end - arc.start) / HOUR + 1).map { (arc.start + it * HOUR).coerceAtMost(arc.end) }.distinct()
        .map { time -> Offset(size.width - reach * ((clouds.at(time) ?: return) / 100f), scale.y(time)) }
    if (points.size < 2) return
    val path = Path().apply {
        moveTo(size.width, points.first().y - 40.dp.toPx())
        quadraticTo(points.first().x, points.first().y - 24.dp.toPx(), points.first().x, points.first().y)
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            cubicTo(a.x, (a.y + b.y) / 2, b.x, (a.y + b.y) / 2, b.x, b.y)
        }
        quadraticTo(points.last().x, points.last().y + 24.dp.toPx(), size.width, points.last().y + 40.dp.toPx())
        close()
    }
    drawPath(path, Brush.horizontalGradient(listOf(ink.copy(alpha = .07f), ink.copy(alpha = .2f)), size.width - reach, size.width))
}

private fun DrawScope.drawLine(scale: NightScale, x: Float, now: Long, drawn: Float, gold: Color, ink: Color) {
    val top = scale.ys.first()
    val end = top + (scale.ys.last() - top) * drawn
    val present = if (now <= scale.times.first()) top else if (now >= scale.times.last()) scale.ys.last() else scale.y(now)
    drawLine(ink.copy(alpha = .3f), Offset(x, top), Offset(x, end), 2.dp.toPx(), StrokeCap.Round)
    if (present > top) drawLine(gold.copy(alpha = .75f), Offset(x, top), Offset(x, minOf(end, present)), 2.dp.toPx(), StrokeCap.Round)
}

/** L'heure, la perle sur la ligne, et ce que c'est. */
@Composable
private fun BeadRow(state: SkyState, bead: Bead, now: Long, cover: Int?, painter: PortraitPainter, hours: Dp, modifier: Modifier, onVisit: (Target?, Long) -> Unit) {
    val event = bead.event
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val resources = LocalResources.current
    val catalog = state.assets.catalog
    val present = bead.label == R.string.time_now
    if (event == null && bead.label == 0) return Spacer(Modifier.height(1.dp))
    val over = (if (event is NightEvent.Station) event.sight.end.epochMillis else bead.epochMillis + HOUR / 4) < now
    val target = when (event) {
        is NightEvent.Best -> event.target
        is NightEvent.MoonRise, is NightEvent.MoonSet -> Target.Body(SolarBody.MOON)
        is NightEvent.Station -> Target.Iss
        is NightEvent.Meteors -> event.peak.shower.home(state)
        null -> null
    }
    val title = when (event) {
        is NightEvent.Best -> event.target.name(catalog)
        is NightEvent.MoonRise -> stringResource(R.string.tonight_moonrise)
        is NightEvent.MoonSet -> stringResource(R.string.tonight_moonset)
        is NightEvent.Station -> stringResource(R.string.tonight_iss)
        is NightEvent.Meteors -> stringResource(R.string.tonight_meteors, event.peak.shower.label)
        null -> stringResource(bead.label)
    }
    val text = when (event) {
        is NightEvent.Best -> describeDirection(event.azimuth, event.altitude).replaceFirstChar(Char::uppercase)
        is NightEvent.MoonRise, is NightEvent.MoonSet -> heading(event.azimuth).replaceFirstChar(Char::uppercase)
        is NightEvent.Station -> stringResource(R.string.tonight_iss_text, durationText(event.sight.duration), event.sight.path())
        is NightEvent.Meteors -> stringResource(R.string.tonight_meteors_text, roundRate(event.peak.hourly), event.peak.moon.words(resources))
        null -> null
    }
    val action = stringResource(R.string.tonight_see)
    Row(
        modifier.fillMaxWidth().then(if (event == null) Modifier else Modifier.clickable(onClickLabel = action, role = Role.Button) { onVisit(target, bead.epochMillis) })
            .padding(start = 24.dp, end = 20.dp).padding(vertical = if (event == null) 0.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (present) colors.tertiary else colors.onSurface
        val faded = Modifier.alpha(if (!over) 1f else if (LocalRedNight.current) .8f else .68f)
        Text(
            if (present) "" else bead.epochMillis.asHour(), faded.width(hours), textAlign = TextAlign.End, maxLines = 1, softWrap = false,
            style = if (event == null) type.labelLarge else type.titleMedium, color = ink.copy(alpha = if (event == null) .75f else 1f),
        )
        Box(Modifier.width(72.dp), Alignment.Center) {
            when (event) {
                is NightEvent.Best, is NightEvent.Station -> Pearl(state, target!!, painter, 56.dp, faded)
                is NightEvent.MoonRise, is NightEvent.MoonSet -> Pearl(state, target!!, painter, 36.dp, faded)
                is NightEvent.Meteors -> MeteorArt(Modifier.size(56.dp), over = true)
                null -> if (present) StarMark() else SunMark()
            }
        }
        Column(faded.weight(1f).padding(vertical = if (event == null) 2.dp else 6.dp)) {
            Text(title, style = if (event == null) type.titleSmall else type.titleLarge, color = ink.copy(alpha = if (event == null && !present) .85f else 1f))
            if (text != null) Text(text, style = type.bodyMedium, color = colors.onSurface.copy(alpha = .82f))
            if (event is NightEvent.Station) PassDome(event.pass, Modifier.padding(top = 10.dp, bottom = 4.dp).size(156.dp, 84.dp))
        }
        // Les repères disent ce que montre le voile de droite.
        if (event == null && cover != null) {
            Text(stringResource(R.string.tonight_clouds, cover), faded, style = type.labelMedium, textAlign = TextAlign.End, color = colors.onSurface.copy(alpha = .85f))
        }
    }
}

/** Un portrait sur la ligne, dans un rond de nuit qui la masque. */
@Composable
private fun Pearl(state: SkyState, target: Target, painter: PortraitPainter, size: Dp, modifier: Modifier) {
    val night = if (LocalRedNight.current) Color(0xFF140000) else Color(0xFF0E1530)
    val rim = MaterialTheme.colorScheme.onSurface.copy(alpha = .16f)
    Box(
        Modifier.size(size).drawBehind {
            drawCircle(night)
            drawCircle(rim, style = Stroke(1.dp.toPx()))
        },
        Alignment.Center,
    ) {
        val portrait = when (target) {
            is Target.Star -> 1f
            is Target.Figure -> .72f
            Target.Iss -> .8f
            Target.Body(SolarBody.SATURN) -> .98f
            else -> .74f
        }
        Portrait(painter, state, target, modifier.size(size * portrait))
    }
}

@Composable
internal fun StarMark() {
    val gold = MaterialTheme.colorScheme.tertiary
    val night = nightColor()
    val star = remember { brandStar() }
    Canvas(Modifier.size(28.dp)) {
        translate(center.x, center.y) {
            scale(17.dp.toPx(), 17.dp.toPx(), Offset.Zero) { drawPath(star, night) }
            scale(13.dp.toPx(), 13.dp.toPx(), Offset.Zero) { drawPath(star, gold) }
        }
    }
}

@Composable
private fun SunMark() {
    val sun = arcTint(-.8f, LocalRedNight.current)
    val night = nightColor()
    Canvas(Modifier.size(20.dp)) {
        drawCircle(night, 8.dp.toPx())
        drawCircle(sun, 5.5.dp.toPx())
    }
}

/** Le chemin d'un passage sur la voûte du ciel. Le texte voisin le décrit. */
@Composable
internal fun PassDome(pass: IssPass, modifier: Modifier) {
    val red = LocalRedNight.current
    val faint = MaterialTheme.colorScheme.onSurface.copy(alpha = .28f)
    Canvas(modifier) {
        val radius = minOf(size.width / 2.1f, size.height - 8.dp.toPx())
        drawIntoCanvas { drawDome(it.nativeCanvas, pass, size.width / 2, size.height - 3.dp.toPx(), radius, density, if (red) Color.Red.toArgb() else STATION or 0xFF000000.toInt(), faint.toArgb()) }
    }
}

/** Des météores qui fuient leur radiant. `over` : sur un rond de nuit. */
@Composable
internal fun MeteorArt(modifier: Modifier, over: Boolean = false) {
    val red = LocalRedNight.current
    val ink = if (red) Color.Red else Color(0xFFD8E4FF)
    val night = if (red) Color(0xFF140000) else Color(0xFF0E1530)
    Canvas(modifier) {
        drawRoundRect(night, cornerRadius = CornerRadius(size.width * if (over) .5f else .36f))
        for ((x, y, length) in listOf(Triple(.34f, .72f, .5f), Triple(.62f, .60f, .36f), Triple(.60f, .84f, .26f), Triple(.30f, .40f, .2f))) {
            val head = Offset(size.width * x, size.height * y)
            val tail = head + Offset(size.width * length * .82f, -size.height * length)
            drawLine(Brush.linearGradient(listOf(ink, ink.copy(alpha = 0f)), head, tail), head, tail, (1.2f + 2.4f * length).dp.toPx(), StrokeCap.Round)
            drawCircle(if (red) ink else Color.White, (1f + 1.6f * length).dp.toPx(), head)
        }
    }
}

/** La constellation d'où semble venir cette pluie. */
internal fun Shower.home(state: SkyState): Target.Figure = Target.Figure(state.assets.catalog.constellations.indexOfFirst { it.symbol == symbol })
