package com.karelisio.astre.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.karelisio.astre.astro.Target
import com.karelisio.astre.sky.PortraitPainter
import com.karelisio.astre.sky.PortraitPainter.Companion.STILL
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.theme.LocalRedNight

/** Le peintre des portraits d'un écran : un seul suffit pour tous. */
@Composable
internal fun rememberPortraitPainter(state: SkyState): PortraitPainter {
    val red = LocalRedNight.current
    return remember(state.assets, red) { PortraitPainter(state.assets, red) }
}

/** Portrait d'un astre à l'instant affiché, dans le plus grand carré possible. Purement décoratif : le texte voisin le décrit. */
@Composable
internal fun Portrait(painter: PortraitPainter, state: SkyState, target: Target, modifier: Modifier = Modifier, alive: Boolean = false) {
    Canvas(modifier) {
        val seconds = if (alive && state.animate) STILL + state.frameNanos % 3_600_000_000_000 / 1e9f else STILL
        val side = size.minDimension
        drawIntoCanvas {
            painter.draw(it.nativeCanvas, target, state.ephemeris.sky, (size.width - side) / 2, (size.height - side) / 2, side, seconds)
        }
    }
}
