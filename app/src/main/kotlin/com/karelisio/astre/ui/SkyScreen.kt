package com.karelisio.astre.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.karelisio.astre.R
import com.karelisio.astre.sky.Compass
import com.karelisio.astre.sky.SkyPainter
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.theme.LocalRedNight
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Le ciel en temps réel : suit le téléphone grâce à la boussole, et les doigts. */
@Composable
fun SkyScreen(state: SkyState, compass: Compass) {
    val view = LocalView.current
    LifecycleStartEffect(compass) {
        compass.start()
        onStopOrDispose { compass.stop() }
    }
    LaunchedEffect(state, compass) {
        if (compass.available) state.pilot.follow()
        val onFrame = { nanos: Long -> state.advance(nanos, compass.orientation(state.elapsed(nanos), view.display?.rotation ?: 0)) }
        while (true) withFrameNanos(onFrame)
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch {
                snapshotFlow { state.shift }.collectLatest {
                    while (true) {
                        state.ephemeris = withContext(Dispatchers.Default) { state.computeEphemeris() }
                        delay(5000)
                    }
                }
            }
            while (true) {
                state.updateAim()
                delay(200)
            }
        }
    }
    SkyContent(state, canFollow = compass.available, needsCalibration = compass.needsCalibration)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SkyContent(state: SkyState, canFollow: Boolean, needsCalibration: Boolean) {
    val density = LocalDensity.current
    val redNight = LocalRedNight.current
    val painter = remember(state, density, redNight) { SkyPainter(state.assets, density, redNight, state.animate) }
    val aim = state.aim
    val constellation = state.assets.catalog.constellations[aim.constellation].name
    val description = stringResource(R.string.sky_description, listOf(aim.direction.lowercase(), aim.height).filter { it.isNotEmpty() }.joinToString(), constellation)
    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = description }
                .pointerInput(state) { skyGestures(state) },
        ) {
            state.view.resize(size.width, size.height)
            painter.focus = state.aim.constellation
            drawIntoCanvas { painter.draw(it.nativeCanvas, state.view, state.ephemeris, state.epochMillis, state.frameNanos) }
        }
        Column(
            Modifier
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                // La description du ciel dit déjà tout.
                .clearAndSetSemantics {}
                .onGloballyPositioned {
                    val bounds = it.boundsInRoot()
                    painter.headerRight = bounds.right
                    painter.headerBottom = bounds.bottom
                },
        ) {
            val ink = if (redNight) Color.Red else Color(0xFFF2F4FF)
            val shadow = Shadow(Color(0x80000000), Offset.Zero, 14f)
            AnimatedContent(aim.direction, transitionSpec = { fadeIn() togetherWith fadeOut() }) {
                Text(it, color = ink, style = MaterialTheme.typography.headlineLargeEmphasized.copy(shadow = shadow))
            }
            Text(
                stringResource(if (aim.altitude < 0) R.string.aim_below else R.string.aim_altitude, abs(aim.altitude)) + " · " + constellation,
                color = ink.copy(alpha = .8f),
                style = MaterialTheme.typography.titleMedium.copy(shadow = shadow),
            )
        }
        Column(
            Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterHorizontally,
        ) {
            val motion = MaterialTheme.motionScheme
            val enter = scaleIn(motion.defaultSpatialSpec(), initialScale = .7f) + fadeIn(motion.defaultEffectsSpec())
            val exit = scaleOut(motion.fastSpatialSpec(), targetScale = .7f) + fadeOut(motion.fastEffectsSpec())
            AnimatedVisibility(canFollow && !state.pilot.following, enter = enter, exit = exit) {
                val view = LocalView.current
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.follow_phone)) },
                    icon = { Icon(painterResource(R.drawable.ic_follow), null) },
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        state.pilot.follow()
                    },
                )
            }
            AnimatedVisibility(needsCalibration, enter = enter, exit = exit) { CalibrationCard(state.animate) }
        }
    }
}

/** Un doigt déplace le ciel, avec de l'élan ; deux doigts zooment autour d'eux, sans quitter le suivi du téléphone. */
private suspend fun PointerInputScope.skyGestures(state: SkyState) {
    val pilot = state.pilot
    val tracker = VelocityTracker()
    awaitEachGesture {
        val down = awaitFirstDown()
        pilot.fling(0f, 0f)
        tracker.resetTracking()
        var pointers = 1
        var dragging = false
        while (true) {
            val event = awaitPointerEvent()
            val count = event.changes.count { it.pressed }
            if (count == 0) break
            if (count != pointers) tracker.resetTracking()
            val from = event.calculateCentroid(useCurrent = false)
            val to = event.calculateCentroid()
            if (count == 1) {
                val change = event.changes.first { it.pressed }
                tracker.addPointerInputChange(change)
                // Après un zoom en suivi, le doigt qui reste ne doit pas prendre la main.
                if (pointers == 1 && !dragging) dragging = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                if (dragging && from != Offset.Unspecified) pilot.drag(from.x, from.y, to.x, to.y)
            } else if (from != Offset.Unspecified) {
                if (pilot.following) state.view.field /= event.calculateZoom()
                else pilot.drag(from.x, from.y, to.x, to.y, event.calculateZoom())
                dragging = !pilot.following
            }
            pointers = count
            event.changes.forEach { it.consume() }
        }
        if (dragging && pointers == 1) tracker.calculateVelocity().let { pilot.fling(it.x, it.y) }
    }
}
