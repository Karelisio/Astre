package com.karelisio.astre.ui

import android.graphics.Paint
import android.graphics.Path
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import com.karelisio.astre.sky.shade
import com.karelisio.astre.sky.lockAngle
import com.karelisio.astre.ui.theme.LocalRedNight
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/** Viseur au centre du ciel : il se resserre et s'arrondit en approchant, éclot quand l'astre est dedans. Une flèche montre le chemin. */
@Composable
internal fun GuideSight(state: SkyState, modifier: Modifier) {
    val density = LocalDensity.current
    val red = LocalRedNight.current
    val view = LocalView.current
    val sight = remember(state, density, red) { Sight(density, red) }
    LaunchedEffect(state.locked) { if (state.locked) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM) }
    Canvas(modifier) {
        state.frameNanos
        drawIntoCanvas { sight.draw(it.nativeCanvas, size.width / 2, size.height / 2, state) }
    }
}

/** Redessiné à chaque image, sans allocation une fois ses contours calculés. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private class Sight(density: Density, red: Boolean) {
    private val dp = density.density
    private val ink = if (red) 0xFF0000 else 0xF2F4FF
    private val gold = if (red) 0xFF0000 else GOLD
    private val approach = Morph(MaterialShapes.Cookie9Sided, MaterialShapes.Circle)
    private val bloom = Morph(MaterialShapes.Circle, MaterialShapes.Sunny)

    /** Contours déjà calculés, d'un bout à l'autre des deux métamorphoses. */
    private val paths = arrayOfNulls<Path>(2 * STEPS + 1)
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
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private var near = -1f
    private var open = 0f
    private var openSpeed = 0f
    private var lastNanos = 0L

    fun draw(canvas: android.graphics.Canvas, x: Float, y: Float, state: SkyState) {
        val seconds = ((state.frameNanos - lastNanos) / 1e9f).coerceIn(0f, .1f)
        lastNanos = state.frameNanos
        val distance = state.bearing.distance
        val wanted = 1 - ((distance - lockAngle(state.view.field, true)) / 32).coerceIn(0f, 1f)
        near = if (near < 0 || !state.animate) wanted else near + (wanted - near) * (1 - exp(-seconds / .12f))
        // Ressort vif, avec un léger rebond à l'éclosion.
        val goal = if (state.locked) 1f else 0f
        if (state.animate) {
            openSpeed += (260 * (goal - open) - 20 * openSpeed) * seconds.coerceAtMost(.02f)
            open += openSpeed * seconds.coerceAtMost(.02f)
        } else open = goal

        val step = ((if (open > .01f) 1 + open.coerceIn(0f, 1f) else near) * STEPS).roundToInt()
        val path = paths[step] ?: (if (step > STEPS) bloom.toPath(step / STEPS.toFloat() - 1) else approach.toPath(step / STEPS.toFloat())).also { paths[step] = it }
        val radius = (92 - 50 * near + 8 * open) * dp
        val turn = if (state.animate) state.frameNanos % 40_000_000_000 / 40e9f * 360 else 0f
        canvas.withTranslation(x, y) {
            rotate(turn)
            scale(2 * radius, 2 * radius)
            translate(-.5f, -.5f)
            fill.color = shade(gold, .16f * open.coerceIn(0f, 1f))
            drawPath(path, fill)
            stroke.strokeWidth = (1.6f + near + .8f * open) * dp / (2 * radius)
            stroke.color = shade(if (state.locked) gold else ink, .55f + .4f * near)
            drawPath(path, stroke)
        }
        val away = 1 - open.coerceIn(0f, 1f)
        if (away < .02f) return
        // Une fois l'astre à l'écran, la flèche ne le recouvre pas.
        val room = distance * state.view.pixelsPerDegree - radius
        val pulse = if (state.animate) state.frameNanos % 1_400_000_000 / 1.4e9f else .55f
        val c = cos(state.bearing.arrow)
        val s = sin(state.bearing.arrow)
        for (i in 0 until 3) {
            val out = radius + (24 + 17 * i) * dp
            // Une lueur court le long des chevrons.
            val wave = 1 - abs(((pulse * 1.5f - i * .25f) - .5f) * 2).coerceIn(0f, 1f)
            canvas.withSave {
                translate(x + out * c, y + out * s)
                rotate(state.bearing.arrow * DEGREES)
                scale((1.25f - .12f * i) * dp, (1.25f - .12f * i) * dp)
                stroke.strokeWidth = 3.4f
                stroke.color = shade(gold, away * (.35f + .65f * wave) * ((room - (42 + 17 * i) * dp) / (14 * dp)).coerceIn(0f, 1f))
                drawPath(chevron, stroke)
            }
        }
    }


    private companion object {
        const val STEPS = 40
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
                    AnimatedContent(if (state.locked) locked else state.way.replaceFirstChar(Char::uppercase), transitionSpec = { fadeIn() togetherWith fadeOut() }) {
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
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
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
