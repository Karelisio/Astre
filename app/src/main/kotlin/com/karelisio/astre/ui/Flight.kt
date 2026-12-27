package com.karelisio.astre.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import com.karelisio.astre.astro.Target
import com.karelisio.astre.sky.PortraitPainter
import com.karelisio.astre.sky.PortraitPainter.Companion.STILL
import com.karelisio.astre.sky.SkyPainter
import com.karelisio.astre.sky.SkyState
import kotlin.math.pow

/**
 * L'astre touché quitte sa place dans le ciel, grandit et devient le portrait de sa fiche. Le chemin suit la fiche elle-même : qu'on la
 * tire, qu'on la referme ou qu'un geste retour l'entraîne, l'astre revient vers le ciel d'autant.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Stable
internal class Flight(private val state: SkyState, private val sheet: SheetState) {
    var target by mutableStateOf<Target?>(null)

    /** De 0 à 1 quand un autre astre arrive : son propre élan, plus ample que celui de la fiche. */
    var leap by mutableFloatStateOf(1f)

    /** Avancement du geste retour. */
    val back = Animatable(0f)

    /** Hauteurs du haut de la fiche posée, et de l'écran, en pixels. */
    var rest by mutableFloatStateOf(0f)
    var floor by mutableFloatStateOf(1f)

    /** Le portrait dans la fiche. */
    var portrait: LayoutCoordinates? = null

    /** Faux quand l'astre n'est pas à l'écran : il n'a pas de place à quitter. */
    var shared by mutableStateOf(false)
        private set

    /** Où en est l'astre : 0 dans le ciel, 1 dans sa fiche. */
    val way: Float
        get() {
            val top = try { sheet.requireOffset() } catch (_: IllegalStateException) { return 0f }
            val raised = if (floor <= rest) 1f else ((floor - top) / (floor - rest)).coerceIn(0f, 1f)
            return raised * (1 - back.value) * leap
        }

    val flying by derivedStateOf { shared && target != null && way < 1f && way > 0f }

    /** Ce qu'il reste de l'astre dans le ciel : il s'éteint au départ, et une autre lumière l'y remplace une fois la fiche posée. */
    val left: Float
        get() = if (!shared) 1f else way.let { if (it < .5f) 1 - smooth(it / .1f) else smooth((it - .86f) / .14f) }

    /** Opacité du portrait posé dans la fiche : il prend le relais à l'arrivée. */
    val landed: Float get() = if (!shared) 1f else smooth((way - .965f) / .015f)

    /** À l'arrêt, regarde si l'astre est à l'écran ; en vol, la réponse ne change plus. */
    fun look(painter: SkyPainter) {
        val target = target
        if (target == null || !state.animate) {
            shared = false
            return
        }
        if (way > 0f && way < 1f) return
        val view = state.view
        // Sous la fiche, l'astre est caché : rien à lui rendre.
        val lowest = if (way == 0f) view.height else rest
        shared = painter.locate(view, state.ephemeris.sky, target) && painter.spotX in 0f..view.width && painter.spotY in 0f..lowest
    }
}

private fun smooth(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** L'astre en vol, par-dessus le ciel et la fiche. */
@Composable
internal fun FlightLayer(flight: Flight, state: SkyState, sky: SkyPainter, portraits: PortraitPainter, modifier: Modifier) {
    val path = remember { FloatArray(3) }
    if (flight.flying) Canvas(modifier) {
        val target = flight.target ?: return@Canvas
        val seconds = STILL + state.frameNanos % 3_600_000_000_000 / 1e9f
        val home = flight.portrait?.takeIf { it.isAttached } ?: return@Canvas
        if (!sky.locate(state.view, state.ephemeris.sky, target)) return@Canvas
        val to = home.positionInRoot()
        val side = home.size.width.toFloat()
        // Dans le ciel, le portrait a la taille de l'astre ; celle d'une figure est déjà celle de ses étoiles.
        val from = if (target is Target.Figure) 2.4f * sky.spotRadius else (sky.spotRadius / PortraitPainter.discShare(target)).coerceIn(size.width * .03f, side)
        path[0] = sky.spotX
        path[1] = sky.spotY
        path[2] = from
        flightPath(flight.way, to.x + side / 2, to.y + side / 2, side, path)
        val alpha = smooth(flight.way / .1f) * (1 - smooth((flight.way - .98f) / .02f))
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            val half = path[2] / 2
            val layer = if (alpha < .995f) canvas.saveLayerAlpha(path[0] - half, path[1] - half, path[0] + half, path[1] + half, (255 * alpha).toInt()) else -1
            portraits.draw(canvas, target, state.ephemeris.sky, path[0] - half, path[1] - half, path[2], seconds)
            if (layer >= 0) canvas.restoreToCount(layer)
        }
    }
}

/**
 * Le chemin de l'astre : `path` porte le centre et le côté du départ, puis ceux de l'instant `way`. Il grandit de façon égale à l'œil, et
 * s'élance avant de retomber dans la fiche.
 */
internal fun flightPath(way: Float, x: Float, y: Float, side: Float, path: FloatArray) {
    val across = way * way * (3 - 2 * way)
    path[0] += (x - path[0]) * across
    path[1] += (y - path[1]) * across.pow(1.5f)
    path[2] *= (side / path[2]).pow(across)
}
