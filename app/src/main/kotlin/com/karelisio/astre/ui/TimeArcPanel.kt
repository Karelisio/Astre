package com.karelisio.astre.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.ComposeShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.HapticFeedbackConstants
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karelisio.astre.R
import com.karelisio.astre.astro.IssPass
import com.karelisio.astre.astro.NightKind
import com.karelisio.astre.astro.TimeArc
import com.karelisio.astre.sky.STATION
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.sky.textPaint
import com.karelisio.astre.ui.theme.LocalRedNight
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private val HourFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)
private val DayFormat = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
private val YearFormat = DateTimeFormatter.ofPattern("EEE d MMMM yyyy", Locale.FRENCH)

/** Heures et dates dans le fuseau du téléphone. */
internal fun local(epochMillis: Long): ZonedDateTime = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
internal fun Long.asHour(): String = local(this).format(HourFormat)

/** La courbe sur l'écran : un arc de cercle, où la fraction avance à pas constant. En pixels. */
internal class ArcShape(width: Float, private val inset: Float, val top: Float, rise: Float) {
    private val half = width / 2 - inset
    val radius = (half * half + rise * rise) / (2 * rise)
    val centerX = width / 2
    val centerY = top + radius
    val bottom = top + rise

    /** Demi-ouverture, en radians. */
    val spread = asin(half / radius)

    private fun angle(fraction: Float) = (2 * fraction - 1) * spread

    /** Point à la fraction donnée, décalé vers l'extérieur du cercle. */
    fun point(fraction: Float, out: Float = 0f) =
        Offset(centerX + (radius + out) * sin(angle(fraction)), centerY - (radius + out) * cos(angle(fraction)))

    fun fractionAt(x: Float) = (asin(((x - centerX) / radius).coerceIn(-1f, 1f)) / spread / 2 + .5f).coerceIn(0f, 1f)

    fun fraction(x: Float, y: Float) = (atan2(x - centerX, centerY - y) / spread / 2 + .5f).coerceIn(0f, 1f)

    fun isNear(x: Float, y: Float, margin: Float) =
        abs(hypot(x - centerX, y - centerY) - radius) < margin && x > inset - margin && x < 2 * centerX - inset + margin
}

// Teintes de l'arc selon la hauteur du Soleil, de la nuit noire au grand jour.
private val Tints = listOf(
    -18f to Color(0xFF5468D8), -12f to Color(0xFF8A63DB), -6f to Color(0xFFE0679A), -.8f to Color(0xFFFFA04D), 6f to Color(0xFFFFD98A),
    22f to Color(0xFFA9D6F7),
)

internal fun arcTint(sunAltitude: Float, red: Boolean): Color {
    if (red) return Color((.42f + .58f * ((sunAltitude + 18) / 24).coerceIn(0f, 1f)), 0f, 0f)
    val next = Tints.indexOfFirst { it.first >= sunAltitude }
    if (next == 0) return Tints[0].second
    if (next < 0) return Tints.last().second
    val (low, from) = Tints[next - 1]
    val (high, to) = Tints[next]
    return lerp(from, to, (sunAltitude - low) / (high - low))
}

/** Vitesses proposées par le bouton de lecture, dans l'ordre. */
private enum class Speed(val factor: Int, @param:StringRes val label: Int) {
    MINUTE(60, R.string.speed_minute), MINUTES(600, R.string.speed_minutes), HOUR(3600, R.string.speed_hour)
}

/**
 * La nuit en arc : on glisse l'étoile pour changer l'heure. L'heure et la date sont sous la voûte, la lecture et le calendrier
 * dans ses coins. Les passages visibles de l'ISS y sont posés.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TimeArcPanel(state: SkyState, onPickDate: () -> Unit, modifier: Modifier = Modifier) {
    val red = LocalRedNight.current
    val density = LocalDensity.current
    val view = LocalView.current
    val ink = MaterialTheme.colorScheme.onSurface
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val shape = remember(density, constraints.maxWidth) {
            with(density) { ArcShape(constraints.maxWidth.toFloat(), 14.dp.toPx(), 24.dp.toPx(), 88.dp.toPx()) }
        }
        val inks = remember(density, red, state.assets) { ArcInks(density, state, red) }
        // Hauteur de la voûte, plus une ligne pour les heures de coucher et de lever.
        val feet = with(density) { (shape.bottom + 14.dp.toPx() + inks.hours.textSize * 1.3f).toDp() }
        Box(Modifier.defaultMinSize(minHeight = feet).fillMaxWidth()) {
            val passes = state.passes.filter { it.sight != null && it.sight.start.epochMillis > state.arc.start }
            Crossfade(state.arc, Modifier.matchParentSize(), animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()) { arc ->
                Box(
                    // Un calque à part : l'étoile bouge à chaque image, pas la voûte.
                    Modifier.fillMaxSize().graphicsLayer {}.drawWithCache {
                        val draw = drawNight(arc, shape, inks, passes)
                        onDrawBehind { draw() }
                    },
                )
            }
            val held by animateFloatAsState(if (state.holding) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec())
            val cursor = remember(state, inks) { ArcCursor(density, inks.ink, inks.gold, inks.night) }
            Canvas(
                Modifier
                    .matchParentSize()
                    .timeSlider(state)
                    .pointerInput(state, shape) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            if (!shape.isNear(down.position.x, down.position.y, 28.dp.toPx())) return@awaitEachGesture
                            down.consume()
                            state.holding = true
                            view.feel(HapticFeedbackConstants.GESTURE_START)
                            val hours = HourTicks(state.epochMillis)
                            var caught: Long? = null
                            fun seek(at: Offset) {
                                val time = state.arc.epochMillis(shape.fraction(at.x, at.y))
                                // Aimanté par le présent et par les passages de l'ISS, trop brefs pour être visés, à trois points près.
                                fun near(epochMillis: Long) = (shape.point(state.arc.fraction(epochMillis)) - shape.point(shape.fraction(at.x, at.y))).getDistance() < 3.dp.toPx()
                                val now = state.now
                                val pass = state.passes.mapNotNull { it.sight?.start?.epochMillis }.firstOrNull { it > state.arc.start && near(it) }
                                state.seek(if (near(now) && state.arc.holds(now, state.place)) now else pass ?: time)
                                if (pass != null && pass != caught) view.feel(HapticFeedbackConstants.CONTEXT_CLICK)
                                caught = pass
                                if (hours.crossed(time)) view.feel(HapticFeedbackConstants.CLOCK_TICK)
                            }
                            try {
                                seek(down.position)
                                while (true) {
                                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    seek(change.position)
                                    change.consume()
                                }
                            } finally {
                                state.holding = false
                                view.feel(HapticFeedbackConstants.GESTURE_END)
                            }
                        }
                    },
            ) {
                state.frameNanos
                with(cursor) { draw(state, shape, held) }
            }
            Column(
                Modifier.align(Alignment.TopCenter).padding(top = 24.dp + 24.dp).clearAndSetSemantics {},
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val face = remember(density, state) { ClockFace(density, state) }
                Canvas(Modifier.size(with(density) { face.width.toDp() }, with(density) { face.height.toDp() })) {
                    state.frameNanos
                    drawIntoCanvas { face.draw(it.nativeCanvas, state, ink.toArgb()) }
                }
                val day by remember(state) { derivedStateOf { local(state.minute * 60_000).toLocalDate() } }
                val kind = when (state.arc.night.kind) {
                    NightKind.NORMAL -> null
                    NightKind.MIDNIGHT_SUN -> stringResource(R.string.midnight_sun)
                    NightKind.POLAR_NIGHT -> stringResource(R.string.polar_night)
                }
                val date = day.format(if (day.year == local(state.now).year) DayFormat else YearFormat)
                Text(date, color = ink.copy(alpha = .8f), style = MaterialTheme.typography.titleSmall)
                if (kind != null) Text(kind, color = colors.tertiary, style = MaterialTheme.typography.titleSmall)
            }
            PlayButton(state, Modifier.align(Alignment.TopStart))
            IconButton({
                view.feel(HapticFeedbackConstants.CONTEXT_CLICK)
                onPickDate()
            }, IconButtonDefaults.shapes(), Modifier.align(Alignment.TopEnd)) {
                Icon(painterResource(R.drawable.ic_date), stringResource(R.string.time_date), tint = ink)
            }
        }
    }
}

/** Un tic par heure ronde franchie, dans les deux sens ; un seul si le doigt en saute plusieurs, aucun s'il tremble sur l'une d'elles. */
internal class HourTicks(start: Long) {
    private var hour = hourOf(start)

    fun crossed(epochMillis: Long): Boolean {
        val now = hourOf(epochMillis)
        if (now == hour || hourOf(epochMillis - MARGIN) != now || hourOf(epochMillis + MARGIN) != now) return false
        hour = now
        return true
    }

    private companion object {
        const val MARGIN = 90_000L
    }
}

private fun hourOf(epochMillis: Long) = local(epochMillis).run { toLocalDate().toEpochDay() * 24 + hour }

/** Pour TalkBack, l'arc est un curseur gradué tous les quarts d'heure environ. */
@Composable
private fun Modifier.timeSlider(state: SkyState): Modifier {
    val title = stringResource(R.string.time_slider)
    val arc = state.arc
    val kind = when (arc.night.kind) {
        NightKind.NORMAL -> stringResource(R.string.arc_night, arc.start.asHour(), arc.end.asHour())
        NightKind.MIDNIGHT_SUN -> stringResource(R.string.midnight_sun)
        NightKind.POLAR_NIGHT -> stringResource(R.string.polar_night)
    }
    val moon = arc.moon?.let { stringResource(R.string.arc_moon, it.epochMillis.asHour()) }
    val iss = state.passes.mapNotNull { it.sight?.start?.epochMillis }.filter { it > arc.start }.map { it.asHour() }.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.arc_iss, it.joinToString()) }
    return semantics {
        val time = local(state.minute * 60_000)
        contentDescription = listOfNotNull(title, kind, moon, iss).joinToString(". ")
        stateDescription = time.format(HourFormat) + ", " + time.format(DayFormat)
        progressBarRangeInfo = ProgressBarRangeInfo(state.arc.fraction(state.minute * 60_000), 0f..1f, steps = 60)
        setProgress {
            state.travelTo(state.arc.epochMillis(it))
            true
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlayButton(state: SkyState, modifier: Modifier) {
    val view = LocalView.current
    val speed = Speed.entries.find { it.factor == state.speed }
    val label = speed?.let { stringResource(it.label) }
    val action = stringResource(R.string.time_play)
    val description = label?.let { stringResource(R.string.time_speed, it) } ?: ""
    val ink = MaterialTheme.colorScheme.onSurface
    TextButton(
        onClick = {
            view.feel(HapticFeedbackConstants.CONTEXT_CLICK)
            state.play(Speed.entries.getOrNull((speed?.ordinal ?: -1) + 1)?.factor ?: 1)
        },
        shapes = ButtonDefaults.shapes(),
        modifier = modifier.defaultMinSize(48.dp, 48.dp).semantics {
            contentDescription = action
            stateDescription = description
        },
        colors = ButtonDefaults.textButtonColors(
            containerColor = if (speed == null) Color.Transparent else MaterialTheme.colorScheme.secondaryContainer,
            contentColor = if (speed == null) ink else MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        val swap = swap()
        AnimatedContent(label, transitionSpec = { swap }) {
            if (it == null) Icon(painterResource(R.drawable.ic_play), null)
            else Text(it, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

/** Pinceaux et couleurs de l'arc, communs à la voûte et au curseur. */
private class ArcInks(density: Density, state: SkyState, val red: Boolean) {
    val ink = if (red) Color.Red else Color(0xFFF2F4FF)
    val night = if (red) Color.Black else Color(0xFF10163A)
    val moon = if (red) Color(0xFFE00000) else Color(0xFFF7F1E1)
    val gold = if (red) Color.Red else Color(0xFFFFD98A)
    val station = if (red) Color.Red else Color(STATION or 0xFF000000.toInt())
    val hours = density.textPaint(state.assets.font, 500, 12.5.sp).apply {
        textAlign = Paint.Align.CENTER
        color = ink.copy(alpha = .85f).toArgb()
    }
}

/** Prépare le dessin d'une nuit : la voûte teintée par les crépuscules, les heures, les étoiles de la nuit noire et la Lune. */
private fun Density.drawNight(arc: TimeArc, shape: ArcShape, inks: ArcInks, passes: List<IssPass>): DrawScope.() -> Unit {
    val degrees = (shape.spread * 180 / PI).toFloat()
    // Teintes à l'horizontale, l'arc avançant toujours vers la droite. Une image d'une ligne : autant de teintes que l'on veut.
    fun tints(alpha: (Float) -> Float): BitmapShader {
        val colors = IntArray(256) {
            val f = shape.fractionAt(2 * shape.centerX * (it + .5f) / 256)
            arcTint(arc.sunAltitude(arc.epochMillis(f)), inks.red).copy(alpha = alpha(f)).toArgb()
        }
        val shader = BitmapShader(Bitmap.createBitmap(colors, 256, 1, Bitmap.Config.ARGB_8888), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        shader.filterMode = BitmapShader.FILTER_MODE_LINEAR
        shader.setLocalMatrix(Matrix().apply { setScale(2 * shape.centerX / 256, 1f) })
        return shader
    }
    val sunset = arc.fraction(arc.start)
    val sunrise = arc.fraction(arc.end)
    // Le jour, serré aux deux bouts, s'efface vers l'extérieur.
    val line = ShaderBrush(tints { f -> if (f < sunset) .1f + .75f * f / sunset else if (f > sunrise) .1f + .75f * (1 - f) / (1 - sunrise) else 1f })
    // Lueur sous la voûte : elle s'éteint vers le centre, juste au-dessus de la courbe et du côté du jour.
    val inside = 46.dp.toPx()
    val outside = 13.dp.toPx()
    val reach = shape.radius + outside
    val falloff = RadialGradient(
        shape.centerX, shape.centerY, reach, intArrayOf(0, 0, 0x38000000, -0x74000000, 0),
        floatArrayOf(0f, (shape.radius - inside) / reach, (shape.radius - inside / 3) / reach, shape.radius / reach, 1f), Shader.TileMode.CLAMP,
    )
    val glow = ShaderBrush(ComposeShader(tints { f -> (minOf(f - sunset, sunrise - f) / .18f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) } }, falloff, BlendMode.DST_IN))
    val curve = Rect(Offset(shape.centerX, shape.centerY), shape.radius)
    val stars = arc.night.let { if (it.lowestSun > -12) null else arc.fraction((it.nauticalDusk?.toEpochMilli() ?: arc.start))..arc.fraction((it.nauticalDawn?.toEpochMilli() ?: arc.end)) }
        ?.let { dark ->
            val random = Random(arc.start / 86_400_000)
            List(18) { i ->
                val f = dark.start + (dark.endInclusive - dark.start) * (i + random.nextFloat()) / 18
                Triple(shape.point(f, -(7 + 15 * random.nextFloat()).dp.toPx()), (.5f + .7f * random.nextFloat()).dp.toPx(), .35f + .5f * random.nextFloat())
            }
        }.orEmpty()
    // Heures rondes de la nuit seulement : serrées dans les bouts, elles se toucheraient.
    val hours = generateSequence(local(arc.start).withMinute(0).withSecond(0).withNano(0).plusHours(1)) { it.plusHours(1) }
        .takeWhile { it.toInstant().toEpochMilli() < arc.end }.map { it.hour to arc.fraction(it.toInstant().toEpochMilli()) }.toList()
    val moonPath = arc.moon?.let { moonPath(it.lit, 8.dp.toPx()) }
    val ends = listOf(arc.night.sunset, arc.night.sunrise).mapNotNull { it?.toEpochMilli() }
    return {
        drawArc(
            glow, 270 - degrees, 2 * degrees, false, curve.topLeft + Offset(inside, inside) / 2f - Offset(outside, outside) / 2f,
            Size(curve.width - inside + outside, curve.height - inside + outside), style = Stroke(inside + outside),
        )
        drawArc(line, 270 - degrees, 2 * degrees, false, curve.topLeft, curve.size, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
        for ((at, radius, alpha) in stars) drawCircle(inks.ink, radius, at, alpha)
        for ((hour, f) in hours) {
            val length = if (hour % 6 == 0) 8.dp else if (hour % 3 == 0) 6.dp else 3.5.dp
            drawLine(
                inks.ink.copy(alpha = if (hour % 3 == 0) .75f else .4f), shape.point(f, 5.dp.toPx()), shape.point(f, 5.dp.toPx() + length.toPx()),
                1.2.dp.toPx(), StrokeCap.Round,
            )
        }
        for (end in ends) {
            val f = arc.fraction(end)
            val at = shape.point(f)
            drawCircle(inks.night, 5.dp.toPx(), at)
            drawCircle(arcTint(-.8f, inks.red), 3.5.dp.toPx(), at)
            drawIntoCanvas {
                val text = end.asHour()
                it.nativeCanvas.drawText(text, at.x, shape.bottom + 12.dp.toPx() + inks.hours.textSize, inks.hours)
            }
        }
        for (pass in passes) {
            val sight = pass.sight ?: continue
            val f = arc.fraction((sight.start.epochMillis + sight.end.epochMillis) / 2)
            val at = shape.point(f)
            drawLine(inks.night, shape.point(f - .012f), shape.point(f + .012f), 9.dp.toPx(), StrokeCap.Round)
            drawLine(inks.station, shape.point(f - .008f), shape.point(f + .008f), 5.dp.toPx(), StrokeCap.Round)
            val above = shape.point(f, 14.dp.toPx())
            drawStation(above, 7.dp.toPx(), inks.station, atan2(at.x - above.x, above.y - at.y) * 180 / PI.toFloat() + 180)
        }
        val moon = arc.moon
        if (moon != null && moonPath != null) {
            val at = shape.point(arc.fraction(moon.epochMillis))
            drawCircle(inks.moon, 14.dp.toPx(), at, alpha = .12f)
            drawCircle(inks.night, 10.5.dp.toPx(), at)
            drawCircle(inks.moon, 8.dp.toPx(), at, alpha = .16f)
            rotate(moon.limb, at) {
                drawContext.transform.translate(at.x, at.y)
                drawPath(moonPath, inks.moon)
            }
        }
    }
}

/** Pictogramme de l'ISS : un corps rond entre deux ailes, envergure 2 x `radius`. */
internal fun DrawScope.drawStation(at: Offset, radius: Float, color: Color, degrees: Float) = rotate(degrees, at) {
    drawLine(color, at - Offset(radius * .5f, 0f), at + Offset(radius * .5f, 0f), radius * .14f)
    drawCircle(color, radius * .24f, at)
    for (side in listOf(-1f, 1f)) drawRect(color, at + Offset(side * radius * .7f - radius * .3f, -radius * .4f), Size(radius * .6f, radius * .8f))
}

/** Partie éclairée de la Lune, limbe éclairé vers le haut, centrée sur l'origine. */
private fun moonPath(lit: Float, radius: Float) = Path().apply {
    arcTo(Rect(Offset.Zero, radius), 180f, 180f, true)
    val bulge = radius * (2 * lit - 1)
    val terminator = Rect(-radius, -abs(bulge), radius, abs(bulge))
    arcTo(terminator, 0f, if (bulge > 0) 180f else -180f, false)
    close()
}
