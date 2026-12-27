package com.karelisio.astre.ui

import android.graphics.Paint
import android.graphics.Path
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.withSave
import androidx.core.graphics.withTranslation
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.toPath
import com.karelisio.astre.R
import com.karelisio.astre.astro.Course
import com.karelisio.astre.astro.Standing
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.name
import com.karelisio.astre.astro.vectors
import com.karelisio.astre.sky.DEGREES
import com.karelisio.astre.sky.GOLD
import com.karelisio.astre.sky.PortraitPainter
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.sky.lockAngle
import com.karelisio.astre.sky.shade
import com.karelisio.astre.ui.theme.LocalRedNight
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Viseur au centre du ciel : il se resserre et perd ses lobes en approchant, s'étire dans le sens du mouvement, puis se referme sur
 * l'astre. Une flèche montre le chemin, et la main sent l'approche.
 */
@Composable
internal fun GuideSight(state: SkyState, modifier: Modifier) {
    val density = LocalDensity.current
    val red = LocalRedNight.current
    val view = LocalView.current
    val sight = remember(state, density, red) { Sight(density, red) }
    val approach = remember(state) { Approach() }
    LaunchedEffect(state.locked) { if (state.locked) view.feel(HapticFeedbackConstants.CONFIRM) }
    Canvas(modifier) {
        if (approach.advance(state.bearing.distance, state.frameNanos) && !state.locked) view.feel(HapticFeedbackConstants.CLOCK_TICK)
        drawIntoCanvas { sight.draw(it.nativeCanvas, size.width / 2, size.height / 2, state) }
    }
}

/**
 * Les tics de l'approche : un à chaque cinquième du chemin restant, donc de plus en plus serrés à la même allure, et aucun à l'arrêt.
 * S'éloigner n'en donne pas ; il faut repartir de deux crans pour les réentendre.
 */
internal class Approach {
    private var closest = Int.MAX_VALUE
    private var last = Long.MIN_VALUE

    /** `distance` en degrés, `nanos` : horloge des images. Vrai s'il faut un tic. */
    fun advance(distance: Float, nanos: Long): Boolean {
        val step = floor(ln(distance.coerceAtLeast(NEAREST)) / ln(1.25f)).toInt()
        val first = closest == Int.MAX_VALUE
        if (first || step > closest + 1) closest = step
        if (first || step >= closest || last != Long.MIN_VALUE && nanos - last < SHORTEST) return false
        closest = step
        last = nanos
        return true
    }

    companion object {
        const val NEAREST = 1.5f
        const val SHORTEST = 55_000_000L
    }
}

/** Redessiné à chaque image, sans allocation une fois ses contours calculés. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal class Sight(density: Density, red: Boolean) {
    private val dp = density.density
    private val ink = if (red) 0xFF0000 else 0xF2F4FF
    private val gold = if (red) 0xFF0000 else GOLD

    /** De loin à verrouillé : toujours moins de lobes, jusqu'au cercle. */
    private val morphs = listOf(
        MaterialShapes.Cookie12Sided, MaterialShapes.Cookie9Sided, MaterialShapes.Cookie7Sided, MaterialShapes.Cookie6Sided, MaterialShapes.Cookie4Sided, MaterialShapes.Circle,
    ).zipWithNext(::Morph)

    /** Contours déjà calculés, d'un bout à l'autre des métamorphoses. */
    private val paths = arrayOfNulls<Path>(morphs.size * STEPS + 1)
    private val chevron = Path().apply {
        moveTo(-5f, -9f)
        lineTo(4f, 0f)
        lineTo(-5f, 9f)
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private var near = -1f
    private var open = 0f
    private var openSpeed = 0f
    private var turn = 0f
    private var lastNanos = 0L

    // Place de l'astre par rapport au viseur, en degrés, et sa vitesse lissée.
    private var gapX = 0f
    private var gapY = 0f
    private var speedX = 0f
    private var speedY = 0f

    fun draw(canvas: android.graphics.Canvas, centerX: Float, centerY: Float, state: SkyState) {
        val seconds = ((state.frameNanos - lastNanos) / 1e9f).coerceIn(0f, .1f)
        lastNanos = state.frameNanos
        val distance = state.bearing.distance
        val c = cos(state.bearing.arrow)
        val s = sin(state.bearing.arrow)
        val wanted = 1 - ((distance - lockAngle(state.view.field, true)) / FAR).coerceIn(0f, 1f).pow(.65f)
        val first = near < 0
        near = if (first || !state.animate) wanted else near + (wanted - near) * (1 - exp(-seconds / .1f))
        // Ressort vif, au rebond franc : la prise.
        val goal = if (state.locked) 1f else 0f
        if (state.animate) {
            var left = seconds
            while (left > 0) {
                val step = min(left, .008f)
                openSpeed += (330 * (goal - open) - 17 * openSpeed) * step
                open += openSpeed * step
                left -= step
            }
        } else open = goal
        if (seconds > 0 && !first && state.animate) {
            val ease = 1 - exp(-seconds / .07f)
            speedX += ((distance * c - gapX) / seconds - speedX) * ease
            speedY += ((distance * s - gapY) / seconds - speedY) * ease
        }
        gapX = distance * c
        gapY = distance * s
        val pace = (hypot(speedX, speedY) / 80).coerceAtMost(1f)
        val held = open.coerceIn(0f, 1f)
        turn = (turn + seconds * (9 + 60 * pace) * (1 - held)).mod(360f)

        // Verrouillé, il quitte le centre de l'écran pour l'astre lui-même.
        var x = centerX
        var y = centerY
        if (held > 0) {
            val along = distance * state.view.pixelsPerDegree * held
            x += along * c
            y += along * s
        }
        val radius = (112 - 58 * near - 20 * open) * dp
        val stretch = .17f * pace * (1 - held)
        val lobes = morphs.size - 1
        val shape = near * lobes * (1 - held) + (lobes + 1) * held
        val lean = atan2(speedY, speedX) * DEGREES
        // Un écho plus large tourne à l'envers et traîne derrière le mouvement.
        val echo = (1 - held) * (.16f + .16f * near)
        if (echo > .01f) outline(canvas, x + speedX * .05f * dp, y + speedY * .05f * dp, radius * (1.16f + .1f * pace), shape, lean, stretch * 1.5f, -turn * .7f, 1.2f * dp, shade(ink, echo))
        val light = if (state.locked) gold else ink
        outline(canvas, x, y, radius, shape, lean, stretch, turn, (1.8f + .5f * near) * dp, shade(light, .62f + .33f * near))
        // Au moment de la prise, un anneau d'éclat quitte la forme.
        if (openSpeed > 0 && state.locked && held < 1) outline(canvas, x, y, radius * (1 + .5f * held), shape, lean, 0f, turn, 2.4f * dp, shade(gold, .7f * (1 - held)))

        val away = 1 - held
        if (away < .02f) return
        // Une fois l'astre à l'écran, la flèche ne le recouvre pas.
        val room = distance * state.view.pixelsPerDegree - radius
        val pulse = if (state.animate) state.frameNanos % 1_400_000_000 / 1.4e9f else .55f
        for (i in 0 until 3) {
            val out = radius * 1.28f + (18 + (17 + 6 * pace) * i) * dp
            // Une lueur court le long des chevrons.
            val wave = 1 - abs(((pulse * 1.5f - i * .25f) - .5f) * 2).coerceIn(0f, 1f)
            canvas.withSave {
                translate(x + out * c, y + out * s)
                rotate(state.bearing.arrow * DEGREES)
                scale((1.25f - .12f * i) * dp, (1.25f - .12f * i) * dp)
                stroke.strokeWidth = 3.4f
                stroke.color = shade(gold, away * (.35f + .65f * wave) * ((room - .28f * radius - (36 + 17 * i) * dp) / (14 * dp)).coerceIn(0f, 1f))
                drawPath(chevron, stroke)
            }
        }
    }

    /** Un contour de la suite des formes, étiré dans la direction `lean`. */
    private fun outline(canvas: android.graphics.Canvas, x: Float, y: Float, radius: Float, shape: Float, lean: Float, stretch: Float, turn: Float, width: Float, color: Int) {
        val step = (shape * STEPS).roundToInt().coerceIn(0, paths.size - 1)
        val morph = min(step / STEPS, morphs.size - 1)
        val path = paths[step] ?: morphs[morph].toPath(step / STEPS.toFloat() - morph).also { paths[step] = it }
        canvas.withTranslation(x, y) {
            rotate(lean)
            scale(1 + stretch, 1 - .6f * stretch)
            rotate(turn - lean)
            scale(2 * radius, 2 * radius)
            translate(-.5f, -.5f)
            stroke.strokeWidth = width / (2 * radius)
            stroke.color = color
            drawPath(path, stroke)
        }
    }

    private companion object {
        const val STEPS = 24

        /** Distance, en degrés, au-delà de laquelle le viseur est tout ouvert. */
        const val FAR = 60f
    }
}

/** Ce que dit le guidage : le chemin en mots, ou quand l'astre sera visible. `onStop` : quitter ; `onCard` : revenir à la fiche. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GuideCard(state: SkyState, target: Target, painter: PortraitPainter, onStop: () -> Unit, onCard: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val catalog = state.assets.catalog
    val course: Course? = state.course?.takeIf { it.target == target }
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLargeIncreased, color = colors.surfaceContainer.copy(alpha = .92f)) {
        Column(Modifier.padding(14.dp), Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Porthole(state, target, painter, 64.dp)
                val name = target.name(catalog)
                val waiting by remember(course) { derivedStateOf { course?.pass?.sight?.let { state.minute * 60_000 < it.start.epochMillis } == true } }
                val locked = stringResource(if (waiting) R.string.guide_waiting else R.string.guide_locked)
                val spoken = name + ", " + if (state.locked) locked else state.spokenWay
                Column(
                    Modifier.weight(1f).padding(horizontal = 14.dp).clearAndSetSemantics {
                        // Annoncé à chaque palier, pas à chaque degré.
                        contentDescription = spoken
                        liveRegion = LiveRegionMode.Polite
                    },
                ) {
                    Text(name, style = type.titleMedium, color = colors.tertiary)
                    val swap = swap()
                    AnimatedContent(if (state.locked) locked else state.way.replaceFirstChar(Char::uppercase), transitionSpec = { swap }) {
                        Text(it, style = type.titleLarge, color = colors.onSurface)
                    }
                }
                FilledTonalIconButton(onStop, IconButtonDefaults.shapes(), Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.guide_stop))
                }
            }
            if (course != null) {
                val here by remember(course) {
                    derivedStateOf {
                        state.minute
                        val sky = state.ephemeris.sky
                        val low = sky.altitude(target.vectors(catalog, sky), target.index) < 0 || course.pass?.sight?.let { state.epochMillis < it.start.epochMillis } == true
                        here(course, catalog, sky, state.epochMillis, state.orbit) to low
                    }
                }
                val (at, low) = here
                if (low) Below(state, course, at)
            }
            AnimatedVisibility(state.locked) {
                FilledTonalButton(onCard, ButtonDefaults.shapes(), Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.guide_card), style = type.titleMedium)
                }
            }
        }
    }
}

/** L'astre est sous l'horizon : le dire, et proposer l'heure où il sera visible. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Below(state: SkyState, course: Course, at: Here) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val sight = course.pass?.sight
    val time = sight?.start?.epochMillis ?: (course.best?.instant ?: course.passage.culmination.takeIf { course.target.isSun() })?.toEpochMilli()
    val hopeless = time == null || at.standing == Standing.NEVER || at.standing == Standing.HIDDEN
    Text(
        if (sight != null) at.text + "." else stringResource(R.string.guide_below) + ". " + if (hopeless) stringResource(R.string.guide_never) else if (at.standing == Standing.RISES) at.text + "." else "",
        Modifier.padding(horizontal = 6.dp), style = type.bodyLarge, color = colors.onSurfaceVariant,
    )
    if (!hopeless) {
        val view = LocalView.current
        FilledTonalButton(
            {
                view.feel(HapticFeedbackConstants.CONFIRM)
                state.travelToMoment(time)
            },
            ButtonDefaults.shapes(), Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Icon(painterResource(R.drawable.ic_arc), null, Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.guide_to_time, time.asHour()), style = type.titleMedium)
        }
    }
}
