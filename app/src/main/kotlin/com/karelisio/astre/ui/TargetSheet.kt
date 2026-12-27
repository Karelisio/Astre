package com.karelisio.astre.ui

import android.view.HapticFeedbackConstants
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.karelisio.astre.R
import com.karelisio.astre.astro.Catalog
import com.karelisio.astre.astro.Course
import com.karelisio.astre.astro.PassageKind
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Standing
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.eveningMonth
import com.karelisio.astre.astro.kind
import com.karelisio.astre.astro.latitudeToSee
import com.karelisio.astre.astro.lightAge
import com.karelisio.astre.astro.magnitude
import com.karelisio.astre.astro.magnitudeText
import com.karelisio.astre.astro.moonPhase
import com.karelisio.astre.astro.name
import com.karelisio.astre.astro.nextMoonPhase
import com.karelisio.astre.astro.path
import com.karelisio.astre.astro.rounded
import com.karelisio.astre.astro.solarDistance
import com.karelisio.astre.astro.starDistance
import com.karelisio.astre.astro.visibility
import com.karelisio.astre.sky.PortraitPainter
import com.karelisio.astre.sky.PortraitPainter.Companion.STILL
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.sky.vividColor
import com.karelisio.astre.ui.theme.LocalRedNight
import com.karelisio.astre.ui.theme.OverSkyTheme
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Fond du haut de la fiche : la nuit, même en thème clair. Un portrait n'existe que sur du noir. */
@Composable
internal fun nightColor() = if (LocalRedNight.current) Color.Black else Color(0xFF0B1024)

/**
 * La fiche de l'astre `target`, faite pour être lue de haut en bas : son portrait et où il est, sa nuit en une courbe, puis ce
 * qu'il est. `painter` : voir [rememberPortraitPainter].
 */
@Composable
internal fun TargetSheet(state: SkyState, target: Target, painter: PortraitPainter, onGuide: () -> Unit, onTarget: (Target) -> Unit, modifier: Modifier = Modifier, flight: Flight? = null) {
    key(target) {
        val course = state.course?.takeIf { it.target == target }
        Column(modifier.verticalScroll(rememberScrollState())) {
            OverSkyTheme {
                Column(Modifier.background(nightColor())) {
                    Hero(state, target, course, painter, flight, onGuide)
                    if (course != null && (target != Target.Iss || course.pass != null)) Night(state, course)
                }
            }
            Facts(state, target, course, painter, onTarget)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Hero(state: SkyState, target: Target, course: Course?, painter: PortraitPainter, flight: Flight?, onGuide: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val view = LocalView.current
    val catalog = state.assets.catalog
    val night = nightColor()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth > 520.dp
        val arrive = remember { Animatable(if (state.animate) .8f else 1f) }
        val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
        LaunchedEffect(Unit) { arrive.animateTo(1f, spec) }
        // Le portrait déborde de la page, comme vu par un hublot.
        val (size, out) = target.portraitFrame()
        Box(Modifier.matchParentSize().clipToBounds().wrapContentSize(Alignment.TopEnd, unbounded = true)) {
            Portrait(
                painter, state, target,
                Modifier.absoluteOffset(out, if (target is Target.Figure) 34.dp else (150 - size.value / 2).dp).size(size)
                    .onGloballyPositioned { flight?.portrait = it }
                    .graphicsLayer {
                        if (flight?.shared == true) {
                            // Venu du ciel : il est déjà à sa taille quand il se pose.
                            alpha = flight.landed
                            return@graphicsLayer
                        }
                        scaleX = arrive.value
                        scaleY = arrive.value
                        alpha = ((arrive.value - .8f) * 6).coerceIn(0f, 1f)
                    },
                alive = true,
            )
        }
        BottomSheetDefaults.DragHandle(Modifier.align(Alignment.TopCenter))
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to night.copy(alpha = .75f), .42f to night.copy(alpha = .45f), .72f to night.copy(alpha = 0f))))
        // Son halo s'éteint avant la courbe.
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(.78f to night.copy(alpha = 0f), 1f to night)))
        val buttons: @Composable () -> Unit = {
            FlowRow(Modifier.cascade(1, state.animate), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(8.dp)) {
                Button(onGuide, ButtonDefaults.shapes(), Modifier.heightIn(min = 56.dp)) {
                    Icon(painterResource(R.drawable.ic_follow), null, Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.guide_me), style = type.titleMedium)
                }
                if (state.shifted) {
                    FilledTonalButton(
                        {
                            view.feel(HapticFeedbackConstants.CONFIRM)
                            state.travelToMoment(null)
                        },
                        ButtonDefaults.shapes(), Modifier.heightIn(min = 56.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_now), null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.time_now), style = type.titleSmall)
                    }
                }
            }
        }
        // En paysage, la fiche est basse : les actions passent à côté du texte.
        Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 56.dp, bottom = 14.dp), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
            Column(if (wide) Modifier else Modifier.weight(1f)) {
                Column(Modifier.cascade(0, state.animate).widthIn(max = 300.dp).heightIn(min = 158.dp)) {
                    val subtitle by remember { derivedStateOf { target.subtitle(state) } }
                    Text(subtitle, Modifier.widthIn(max = TEXT), style = type.titleSmall.copy(lineBreak = LineBreak.Heading), color = colors.tertiary)
                    Text(
                        target.name(catalog), Modifier.semantics { heading() }, color = colors.onSurface,
                        style = (if (target.name(catalog).length > 12) type.displaySmallEmphasized else type.displayMediumEmphasized).copy(lineBreak = LineBreak.Heading),
                    )
                    Spacer(Modifier.height(6.dp))
                    if (course != null) {
                        val here by remember(course) {
                            derivedStateOf {
                                state.minute
                                here(course, catalog, state.ephemeris.sky, state.epochMillis, state.orbit)
                            }
                        }
                        val swap = swap()
                        AnimatedContent(here.text, transitionSpec = { swap }) {
                            Text(it, Modifier.widthIn(max = TEXT), style = type.titleLarge.copy(lineBreak = LineBreak.Heading), color = colors.onSurface.copy(alpha = .9f))
                        }
                        explanation(target, course, here.standing, state)?.let {
                            Text(it, Modifier.padding(top = 4.dp).widthIn(max = TEXT), style = type.bodyMedium, color = colors.onSurfaceVariant)
                        }
                    }
                }
                if (!wide) {
                    Spacer(Modifier.height(14.dp))
                    buttons()
                }
            }
            if (wide) buttons()
        }
    }
}

/** Largeur du texte à côté du portrait. */
private val TEXT = 216.dp

/** Côté du portrait et débord à droite : le globe d'une planète remplit le coin, un anneau ou une couronne s'étale. */
private fun Target.portraitFrame(): Pair<Dp, Dp> = when {
    this is Target.Figure -> 236.dp to (-6).dp
    this is Target.Star || isSun() -> 420.dp to 166.dp
    this == Target.Body(SolarBody.SATURN) -> 430.dp to 130.dp
    this == Target.Iss -> 320.dp to 130.dp
    else -> 268.dp to 62.dp
}

private fun Target.subtitle(state: SkyState): String {
    val catalog = state.assets.catalog
    val home = when (this) {
        is Target.Body -> catalog.constellations.first { it.symbol == state.ephemeris.sky.constellation[index] }.name
        is Target.Star -> catalog.constellations[catalog.constellation[index].toInt()].name
        is Target.Figure, Target.Iss -> null
    }
    val designation = if (this is Target.Star && catalog.properName(index) != null) catalog.designation(index) else home
    // Des espaces insécables gardent la désignation d'un seul tenant.
    return kind(catalog).replaceFirstChar(Char::uppercase) + if (designation == null) "" else "\u00A0·\u00A0" + designation.replace(' ', '\u00A0')
}

/** Ce qu'il faut savoir en plus, quand l'heure ne suffit pas. */
@Composable
private fun explanation(target: Target, course: Course, standing: Standing, state: SkyState): String? {
    val star = target !is Target.Body
    return when {
        target == Target.Iss -> course.pass?.sight?.let { stringResource(R.string.iss_path, durationText(it.duration), it.path()) }
            ?: stringResource(if (standing != Standing.NEVER) (if (course.pass == null) R.string.iss_low else R.string.iss_none) else if (state.orbit?.covers(state.now) == true) R.string.iss_far else R.string.iss_unknown)
        target.isSun() -> stringResource(R.string.sun_warning)
        standing == Standing.NEVER -> latitudeToSee(declination(target, state.assets.catalog), state.place.latitude)?.let {
            stringResource(R.string.never_up_text, abs(it), stringResource(if (it < 0) R.string.south else R.string.north))
        } ?: stringResource(R.string.never_up_low)
        standing == Standing.HIDDEN -> stringResource(if (star) R.string.hidden_star else R.string.hidden_body)
        course.passage.kind == PassageKind.ALWAYS_UP && star -> stringResource(R.string.always_up)
        else -> null
    }
}

/** « 5 min 20 s », à dix secondes près. */
internal fun durationText(millis: Long): String {
    val seconds = (millis / 10_000f).roundToInt() * 10
    return listOfNotNull("${seconds / 60} min".takeIf { seconds >= 60 }, "${seconds % 60} s".takeIf { seconds % 60 > 0 }).joinToString(" ").replace(' ', '\u00A0')
}

private fun declination(target: Target, catalog: Catalog) =
    (asin((if (target is Target.Figure) catalog.centers else catalog.directions)[3 * target.index + 2]) * 180 / PI).toFloat()

/** La courbe de la nuit et ses moments : en toucher un y emmène le ciel. */
@Composable
private fun Night(state: SkyState, course: Course) {
    val catalog = state.assets.catalog
    val summary = stringResource(R.string.curve_description, course.passage.altitude.roundToInt(), course.passage.culmination.toEpochMilli().asHour())
    HeightCurve(
        state, course, Color(vividColor(course.target, catalog)),
        Modifier.cascade(2, state.animate).fillMaxWidth().height(196.dp).semantics { contentDescription = summary },
    )
    val passage = course.passage
    if (passage.kind == PassageKind.NEVER_UP) return
    val sight = course.pass?.sight
    val merged = course.best?.let { abs(it.instant.toEpochMilli() - passage.culmination.toEpochMilli()) < 180_000 } == true
    FlowRow(Modifier.cascade(3, state.animate).fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 20.dp), Arrangement.SpaceBetween) {
        if (sight != null) {
            Moment(state, R.string.moment_start, Instant.ofEpochMilli(sight.start.epochMillis))
            Moment(state, R.string.moment_top, Instant.ofEpochMilli(sight.top.epochMillis), best = true)
            Moment(state, R.string.moment_end, Instant.ofEpochMilli(sight.end.epochMillis))
            return@FlowRow
        }
        passage.rise?.let { Moment(state, R.string.moment_rise, it) }
        if (!merged) course.best?.let { Moment(state, R.string.moment_best, it.instant, best = true) }
        Moment(state, R.string.moment_top, passage.culmination, best = merged)
        passage.set?.let { Moment(state, R.string.moment_set, it) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Moment(state: SkyState, @StringRes label: Int, instant: Instant, best: Boolean = false) {
    val view = LocalView.current
    val colors = MaterialTheme.colorScheme
    val action = stringResource(R.string.moment_action)
    Column(
        Modifier
            .tappable(RoundedCornerShape(16.dp), action) {
                view.feel(HapticFeedbackConstants.CONTEXT_CLICK)
                state.travelToMoment(instant.toEpochMilli())
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = if (best) colors.tertiary else colors.onSurfaceVariant)
        Rolling(instant.toEpochMilli().asHour(), MaterialTheme.typography.headlineSmallEmphasized, if (best) colors.tertiary else colors.onSurface)
    }
}

@Composable
private fun Facts(state: SkyState, target: Target, course: Course?, painter: PortraitPainter, onTarget: (Target) -> Unit) {
    val catalog = state.assets.catalog
    Column(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 28.dp).navigationBarsPadding(), Arrangement.spacedBy(30.dp)) {
        if (target is Target.Figure) {
            FigureFacts(state, target, course, painter, onTarget)
        } else if (target == Target.Iss) {
            Statement(4, state, stringResource(R.string.iss_height), stringResource(R.string.iss_speed))
            course?.pass?.sight?.let { Brightness(state, (10 * it.magnitude).roundToInt() / 10f, R.string.iss_magnitude) }
        } else {
            if (target == Target.Body(SolarBody.MOON)) MoonFacts(state)
            // Dérivés : la page ne se recompose que si un texte change, pas à chaque calcul du ciel.
            val reach by remember { derivedStateOf { (if (target is Target.Body) state.ephemeris.sky.distance else catalog.distance)[target.index] } }
            // Le compteur finit sa course à l'ouverture, et roule quand la date change.
            var goal by remember { mutableFloatStateOf(if (state.animate) .8f * reach else reach) }
            LaunchedEffect(reach) { goal = reach }
            val rolled = animateFloatAsState(goal, MaterialTheme.motionScheme.slowEffectsSpec(), reach * 1e-4f)
            val distance by remember {
                derivedStateOf { (if (target is Target.Body) solarDistance(rolled.value) else starDistance(rolled.value)) to lightAge(target, catalog, state.ephemeris.sky) }
            }
            val magnitude by remember { derivedStateOf { (10 * target.magnitude(catalog, state.ephemeris.sky)).roundToInt() / 10f } }
            distance.first?.let { Statement(4, state, it.replaceFirstChar(Char::uppercase), distance.second) }
            if (!target.isSun()) Brightness(state, magnitude)
            if (target is Target.Star) {
                catalog.radius(target.index).takeUnless(Float::isNaN)?.let { StarSize(state, target, it, painter) }
                val home = Target.Figure(catalog.constellation[target.index].toInt())
                TargetRow(state, home, painter, stringResource(R.string.star_home)) { onTarget(home) }
            }
        }
    }
}

/** Une phrase qui se lit seule, et ce qu'elle veut dire. */
@Composable
private fun Statement(rank: Int, state: SkyState, title: String, text: String?) {
    Column(Modifier.cascade(rank, state.animate).padding(horizontal = 24.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium.copy(lineBreak = LineBreak.Heading), color = MaterialTheme.colorScheme.onSurface)
        if (text != null) Text(text, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MoonFacts(state: SkyState) {
    val shown by remember {
        derivedStateOf { state.ephemeris.sky.run { moonPhase(moonElongation).label to (100 * illumination[SolarBody.MOON.ordinal]).roundToInt() } }
    }
    // Cherchée hors du fil principal, au plus une fois par quart de jour affiché : un voyage en traverse des centaines.
    val quarter by remember { derivedStateOf { state.minute / 360 } }
    val next by produceState(remember { nextMoonPhase(Instant.ofEpochMilli(state.minute * 60_000)) }, quarter) {
        value = withContext(Dispatchers.Default) { nextMoonPhase(Instant.ofEpochMilli(state.minute * 60_000)) }
    }
    val (phase, instant) = next
    val day = local(instant.toEpochMilli()).format(PhaseDay)
    Statement(4, state, shown.first, stringResource(R.string.moon_lit, shown.second, phase.label.lowercase(), day))
}

private val PhaseDay = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)

private const val DOTS = 25

// Repères de l'échelle d'éclat, de gauche à droite.
private val Landmarks = listOf(-12.7f to "Lune", -4.5f to "Vénus", -1.4f to "Sirius", 2f to "Polaire", 6f to "Œil nu", 9f to "Jumelles")

/** La magnitude, sur une échelle d'astres connus : les nombres ne parlent qu'aux astronomes. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Brightness(state: SkyState, magnitude: Float, @StringRes label: Int = R.string.magnitude) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    var goal by remember { mutableFloatStateOf(if (state.animate) 9f else magnitude) }
    LaunchedEffect(magnitude) { goal = magnitude }
    val shown by animateFloatAsState(goal, MaterialTheme.motionScheme.slowSpatialSpec())
    val star = remember { brandStar() }
    fun place(magnitude: Float) = ((magnitude + 13.5f) / 24f).coerceIn(.02f, .98f)
    Column(Modifier.cascade(5, state.animate).padding(horizontal = 24.dp)) {
        Text(visibility(magnitude), style = type.headlineMedium, color = colors.onSurface)
        Row(Modifier.padding(top = 4.dp)) {
            Text(stringResource(label), style = type.bodyLarge, color = colors.onSurfaceVariant)
            Text(" " + magnitudeText(shown), style = type.bodyLargeEmphasized, color = colors.onSurface)
        }
        val description = Landmarks.minBy { abs(it.first - magnitude) }.second
        val label = stringResource(R.string.brightness_scale, description)
        Canvas(Modifier.padding(top = 14.dp).fillMaxWidth().height(30.dp).semantics { contentDescription = label }) {
            val y = size.height / 2
            // Une poussière d'étoiles, de plus en plus fine.
            for (i in 0..DOTS) {
                val f = i / DOTS.toFloat()
                drawCircle(colors.onSurfaceVariant, (5.5f * (1 - f) + 1f).dp.toPx(), Offset(size.width * f, y), alpha = .22f + .2f * (1 - f))
            }
            translate(size.width * place(shown), y) {
                drawCircle(colors.surface, 15.dp.toPx(), Offset.Zero)
                scale(13.dp.toPx(), 13.dp.toPx(), Offset.Zero) { drawPath(star, colors.tertiary) }
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            for (end in listOf(R.string.scale_bright, R.string.scale_faint)) Text(stringResource(end), style = type.labelMedium, color = colors.onSurfaceVariant)
        }
    }
}

/** L'étoile et le Soleil, à la même échelle : une géante ne montre que son bord. */
@Composable
private fun StarSize(state: SkyState, target: Target, ratio: Float, painter: PortraitPainter) {
    val text = when {
        ratio >= 1.15f -> stringResource(R.string.star_bigger, if (ratio < 10) magnitudeText(ratio) else rounded(ratio.toDouble()))
        ratio <= .87f -> stringResource(R.string.star_smaller, magnitudeText(1 / ratio))
        else -> stringResource(R.string.star_same)
    }
    Column(Modifier.cascade(6, state.animate)) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text(text, style = MaterialTheme.typography.headlineMedium.copy(lineBreak = LineBreak.Heading), color = MaterialTheme.colorScheme.onSurface)
            Text(
                stringResource(if (ratio > 430) R.string.star_swallows else R.string.star_estimate), Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val ink = if (LocalRedNight.current) Color.Red else Color(0xFFF2F4FF)
        val label = stringResource(R.string.star_scale)
        Box(Modifier.padding(top = 16.dp).fillMaxWidth().height(148.dp).background(nightColor()).clipToBounds().semantics { contentDescription = label }) {
            Canvas(Modifier.matchParentSize()) {
                val room = size.height * .40f
                val sun = if (ratio < 1) room else (room / ratio).coerceAtLeast(.6.dp.toPx())
                val star = sun * ratio
                val sunX = 24.dp.toPx() + sun.coerceAtLeast(18.dp.toPx())
                val starX = max(max(sunX + sun + 34.dp.toPx(), 124.dp.toPx()) + star, if (star < size.width / 4) size.width * .62f else 0f)
                val sky = state.ephemeris.sky
                // Trop petit pour un portrait : un point, à la bonne taille ou presque.
                if (sun < 2.dp.toPx()) drawCircle(ink, sun.coerceAtLeast(1.dp.toPx()), Offset(sunX, size.height / 2))
                drawIntoCanvas {
                    val body = Target.Body(SolarBody.SUN)
                    val sunSide = sun / PortraitPainter.discShare(body)
                    painter.draw(it.nativeCanvas, body, sky, sunX - sunSide / 2, size.height / 2 - sunSide / 2, sunSide, STILL)
                    val side = star / PortraitPainter.discShare(target)
                    painter.draw(it.nativeCanvas, target, sky, starX - side / 2, size.height / 2 - side / 2, side, STILL)
                }
            }
            Text(SolarBody.SUN.label, Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 10.dp), style = MaterialTheme.typography.labelLarge, color = ink)
        }
    }
}

@Composable
private fun FigureFacts(state: SkyState, target: Target.Figure, course: Course?, painter: PortraitPainter, onTarget: (Target) -> Unit) {
    val catalog = state.assets.catalog
    val constellation = catalog.constellations[target.index]
    val text = stringResource(listOf(R.string.rank_famous, R.string.rank_known, R.string.rank_faint)[constellation.rank - 1])
    val season = if (course == null || course.passage.kind == PassageKind.NEVER_UP) null
    else stringResource(R.string.season, eveningMonth((atan2(constellation.y, constellation.x) * 12 / PI).mod(24.0)))
    Statement(4, state, text, listOfNotNull(season, stringResource(R.string.latin_name, constellation.latinName).takeIf { constellation.latinName != constellation.name }).joinToString(" "))
    val stars = remember(target) { constellation.lines.flatMap { it.asList() }.distinct().sorted().take(6) }
    Column(Modifier.cascade(5, state.animate)) {
        Text(
            stringResource(R.string.main_stars), Modifier.padding(horizontal = 24.dp).padding(bottom = 6.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        for (star in stars) Target.Star(star).let { TargetRow(state, it, painter, it.kind(catalog).replaceFirstChar(Char::uppercase)) { onTarget(it) } }
    }
}

/** Un astre dans une liste : son portrait dans un hublot, son nom, une ligne de détail. */
@Composable
internal fun TargetRow(state: SkyState, target: Target, painter: PortraitPainter, detail: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val type = MaterialTheme.typography
    Row(
        modifier.fillMaxWidth().padding(horizontal = 8.dp).tappable(RoundedCornerShape(24.dp), onClick = onClick).heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Porthole(state, target, painter, 56.dp)
        Column(Modifier.weight(1f)) {
            Text(target.name(state.assets.catalog), style = type.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(detail, style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Petit portrait dans un hublot de nuit : lisible aussi en thème clair. */
@Composable
internal fun Porthole(state: SkyState, target: Target, painter: PortraitPainter, size: Dp, modifier: Modifier = Modifier) {
    val night = if (LocalRedNight.current) Color(0xFF140000) else Color(0xFF111832)
    Portrait(painter, state, target, modifier.size(size).clip(RoundedCornerShape(size * .36f)).background(night).padding(if (target is Target.Figure) 4.dp else if (target is Target.Star) 0.dp else 6.dp))
}
