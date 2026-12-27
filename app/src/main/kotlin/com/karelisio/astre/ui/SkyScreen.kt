package com.karelisio.astre.ui

import android.animation.ValueAnimator
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.karelisio.astre.R
import com.karelisio.astre.data.Spot
import com.karelisio.astre.sky.Compass
import com.karelisio.astre.sky.SkyPainter
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.theme.LocalRedNight
import com.karelisio.astre.ui.theme.OverSkyTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Le ciel en temps réel : suit le téléphone grâce à la boussole, et les doigts. `spot` : lieu choisi, null s'il n'y en a pas
 * encore ; `onSpot` et `onRedNight` enregistrent un choix.
 */
@Composable
fun SkyScreen(state: SkyState, compass: Compass, spot: Spot?, onSpot: (Spot) -> Unit, onRedNight: (Boolean) -> Unit) {
    val view = LocalView.current
    // Avant la première image, sinon le bouton de suivi apparaîtrait un instant.
    val canFollow = remember(state, compass) { compass.available.also { if (it) state.pilot.follow() } }
    LifecycleStartEffect(compass) {
        compass.start()
        onStopOrDispose { compass.stop() }
    }
    LaunchedEffect(compass, state.place) { compass.setPlace(state.place) }
    LaunchedEffect(state, compass) {
        val onFrame = { nanos: Long -> state.advance(nanos, compass.orientation(state.elapsed(nanos), view.display?.rotation ?: 0)) }
        while (true) withFrameNanos(onFrame)
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Le réglage a pu changer pendant l'absence.
            state.animate = ValueAnimator.areAnimatorsEnabled()
            launch { state.refresh() }
            while (true) {
                state.updateAim()
                delay(200)
            }
        }
    }
    var choosingPlace by rememberSaveable { mutableStateOf(false) }
    var choosingDate by rememberSaveable { mutableStateOf(false) }
    SkyContent(
        state, canFollow = canFollow, needsCalibration = compass.needsCalibration, placeName = spot?.name,
        onPlace = { choosingPlace = true }, onDate = { choosingDate = true }, onRedNight = onRedNight,
    )
    if (choosingPlace) PlaceSheet(spot, onSpot, onDismiss = { choosingPlace = false })
    if (choosingDate) DateDialog(state, onDismiss = { choosingDate = false })
}

/** Le ciel et son habillage. `placeName` : null tant qu'aucun lieu n'est choisi. */
@Composable
internal fun SkyContent(
    state: SkyState,
    canFollow: Boolean,
    needsCalibration: Boolean,
    placeName: String?,
    onPlace: () -> Unit,
    onDate: () -> Unit,
    onRedNight: (Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val redNight = LocalRedNight.current
    val covered = remember { Covered() }
    val painter = remember(state, density, redNight, state.animate) { SkyPainter(state.assets, density, redNight, state.animate, covered.zones) }
    val aim = state.aim
    val constellation = state.assets.catalog.constellations[aim.constellation].name
    val description = stringResource(R.string.sky_description, listOf(aim.direction.lowercase(), aim.height).filter { it.isNotEmpty() }.joinToString(), constellation)
    var arcOpen by rememberSaveable { mutableStateOf(true) }
    // Les gestes du ciel sont sur le parent : l'habillage prend d'abord les siens, le reste déplace le ciel.
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(state) { skyGestures(state) }) {
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = description }) {
            state.view.resize(size.width, size.height)
            painter.focus = state.aim.constellation
            drawIntoCanvas { painter.draw(it.nativeCanvas, state.view, state.ephemeris, state.shownPlace, state.epochMillis, state.frameNanos) }
        }
        OverSkyTheme {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp).covers(covered, 0)) {
                Header(state, constellation, showTime = !arcOpen && state.shift != 0L)
                PlaceButton(placeName, onPlace)
            }
            val calibrating = needsCalibration && state.pilot.following
            if (maxWidth > maxHeight) {
                // En paysage, l'arc et les commandes se partagent le bas de l'écran, le centre du ciel reste libre.
                Row(
                    Modifier.align(Alignment.BottomCenter).bottomShade(redNight).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 12.dp).fillMaxWidth(),
                    Arrangement.SpaceBetween,
                    Alignment.Bottom,
                ) {
                    Column(Modifier.covers(covered, 1), Arrangement.spacedBy(12.dp)) {
                        Appearing(calibrating) { Box(Modifier.widthIn(max = 380.dp)) { CalibrationCard(state.animate) } }
                        SkyToolbar(state, canFollow, arcOpen, { arcOpen = it }, onRedNight)
                    }
                    TimeArea(state, arcOpen, onDate, Modifier.width(400.dp).covers(covered, 2))
                }
            } else {
                Column(
                    Modifier.align(Alignment.BottomCenter).bottomShade(redNight).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 12.dp).covers(covered, 1),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Appearing(calibrating) { Box(Modifier.padding(bottom = 12.dp)) { CalibrationCard(state.animate) } }
                    TimeArea(state, arcOpen, onDate, Modifier.widthIn(max = 440.dp))
                    Spacer(Modifier.height(12.dp))
                    SkyToolbar(state, canFollow, arcOpen, { arcOpen = it }, onRedNight)
                }
            }
        }
    }
}

/** Zones prises par l'habillage : [SkyPainter] n'y écrit aucun nom. */
private class Covered {
    val zones = arrayOfNulls<Rect>(3)
}

private fun Modifier.covers(covered: Covered, zone: Int) = onGloballyPositioned { covered.zones[zone] = it.boundsInRoot() }

/** Assombrit le bas du ciel, en fondu, sous les commandes : lisibles même de jour. */
private fun Modifier.bottomShade(redNight: Boolean) = drawWithCache {
    val shade = if (redNight) Color.Black else Color(0xFF050918)
    val fade = 110.dp.toPx()
    val brush = Brush.verticalGradient(
        0f to shade.copy(alpha = 0f), .2f to shade.copy(alpha = .06f), .5f to shade.copy(alpha = .36f), 1f to shade.copy(alpha = .68f), startY = -fade, endY = size.height,
    )
    onDrawBehind { drawRect(brush, Offset(-size.width, -fade), Size(3 * size.width, size.height + fade)) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Header(state: SkyState, constellation: String, showTime: Boolean) {
    val aim = state.aim
    val ink = if (LocalRedNight.current) Color.Red else Color(0xFFF2F4FF)
    val shadow = Shadow(Color(0x80000000), Offset.Zero, 14f)
    val small = MaterialTheme.typography.titleMedium.copy(shadow = shadow)
    // La description du ciel dit déjà tout.
    Column(Modifier.clearAndSetSemantics {}) {
        AnimatedContent(aim.direction, transitionSpec = { fadeIn() togetherWith fadeOut() }) {
            Text(it, color = ink, style = MaterialTheme.typography.headlineLargeEmphasized.copy(shadow = shadow))
        }
        Text(
            stringResource(if (aim.altitude < 0) R.string.aim_below else R.string.aim_altitude, abs(aim.altitude)) + " · " + constellation,
            color = ink.copy(alpha = .8f),
            style = small,
        )
    }
    // L'arc replié, un ciel décalé dit encore son heure.
    if (showTime) {
        val time by remember(state) { derivedStateOf { local(state.minute * 60_000).format(DisplayedTime) } }
        Text(time, color = MaterialTheme.colorScheme.tertiary, style = small)
    }
}

private val DisplayedTime = DateTimeFormatter.ofPattern("EEEE d MMMM, HH:mm", Locale.FRENCH)

@Composable
private fun PlaceButton(name: String?, onClick: () -> Unit) {
    val ink = if (LocalRedNight.current) Color.Red else Color(0xFFF2F4FF)
    val gold = MaterialTheme.colorScheme.tertiary
    Row(
        Modifier
            .offset(x = (-12).dp)
            .clip(CircleShape)
            .clickable(onClickLabel = stringResource(R.string.place_action), role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(start = 10.dp, end = 16.dp),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically,
    ) {
        // En or tant que le lieu n'est pas le bon.
        Icon(painterResource(R.drawable.ic_place), null, Modifier.size(20.dp), tint = if (name == null) gold else ink)
        Text(
            name ?: stringResource(R.string.place_default), color = if (name == null) gold else ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium.copy(shadow = Shadow(Color(0x80000000), Offset.Zero, 14f)),
        )
    }
}

/** L'arc du temps et, dès qu'on s'écarte du présent, « Maintenant ». */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimeArea(state: SkyState, open: Boolean, onDate: () -> Unit, modifier: Modifier) {
    val motion = MaterialTheme.motionScheme
    val view = LocalView.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Appearing(state.shift != 0L) {
            FilledTonalButton(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    state.returnToNow()
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(painterResource(R.drawable.ic_now), null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.time_now), style = MaterialTheme.typography.titleSmall)
            }
        }
        AnimatedVisibility(
            open,
            enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
            exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        ) { TimeArcPanel(state, onDate) }
    }
}

/** Les commandes. Recherche, « Ce soir » et réglages viendront s'ajouter à la barre. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkyToolbar(state: SkyState, canFollow: Boolean, arcOpen: Boolean, onArc: (Boolean) -> Unit, onRedNight: (Boolean) -> Unit) {
    val view = LocalView.current
    val redNight = LocalRedNight.current
    fun toggled(on: Boolean) = view.performHapticFeedback(
        // Android 13 ne connaît pas encore ces deux retours.
        if (Build.VERSION.SDK_INT < 34) HapticFeedbackConstants.CONTEXT_CLICK
        else if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF,
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        HorizontalFloatingToolbar(
            expanded = true,
            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = .88f),
            ),
            expandedShadowElevation = 0.dp,
        ) {
            ToolbarToggle(arcOpen, R.drawable.ic_arc, R.string.time_arc) {
                toggled(it)
                onArc(it)
            }
            Spacer(Modifier.width(4.dp))
            ToolbarToggle(redNight, R.drawable.ic_red_night, R.string.red_night) {
                toggled(it)
                onRedNight(it)
            }
        }
        Appearing(canFollow && !state.pilot.following) {
            FloatingToolbarDefaults.VibrantFloatingActionButton(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    state.pilot.follow()
                },
                modifier = Modifier.padding(start = 12.dp).size(64.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) { Icon(painterResource(R.drawable.ic_follow), stringResource(R.string.follow_phone)) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolbarToggle(checked: Boolean, @DrawableRes icon: Int, @StringRes label: Int, onChange: (Boolean) -> Unit) {
    val name = stringResource(label)
    FilledIconToggleButton(
        checked, onChange, IconButtonDefaults.toggleableShapes(), Modifier.size(48.dp).semantics { contentDescription = name },
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface,
            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer, checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) { Icon(painterResource(icon), null) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Appearing(visible: Boolean, content: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible,
        enter = scaleIn(motion.defaultSpatialSpec(), initialScale = .7f) + fadeIn(motion.defaultEffectsSpec()),
        exit = scaleOut(motion.fastSpatialSpec(), targetScale = .7f) + fadeOut(motion.fastEffectsSpec()),
    ) { content() }
}

/** Choix d'une date, à la même heure. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(state: SkyState, onDismiss: () -> Unit) {
    val shown = remember { local(state.epochMillis) }
    val picker = rememberDatePickerState(shown.toLocalDate().toEpochDay() * 86_400_000, yearRange = YEARS)
    DatePickerDialog(
        onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    picker.selectedDateMillis?.let { state.travelTo(shown.with(LocalDate.ofEpochDay(it / 86_400_000)).toInstant().toEpochMilli()) }
                    onDismiss()
                },
                enabled = picker.selectedDateMillis != null,
            ) { Text(stringResource(R.string.confirm)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        RedNightBars()
        DatePicker(picker, Modifier.verticalScroll(rememberScrollState()))
    }
}

/** Les positions restent justes bien au-delà, mais celles des étoiles sont figées en 2026. */
private val YEARS = 1900..2100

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
        var pinched = false
        while (true) {
            val event = awaitPointerEvent()
            val count = event.changes.count { it.pressed }
            if (count == 0) {
                // Le lever compte aussi : un doigt immobile avant de partir ne lance rien.
                event.changes.forEach { tracker.addPointerInputChange(it) }
                break
            }
            if (count != pointers) tracker.resetTracking()
            val from = event.calculateCentroid(useCurrent = false)
            val to = event.calculateCentroid()
            if (count == 1) {
                val change = event.changes.first { it.pressed }
                tracker.addPointerInputChange(change)
                // Après un zoom en suivi, le doigt qui reste ne doit pas prendre la main.
                if (!pinched && !dragging) dragging = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                if (dragging && from != Offset.Unspecified) pilot.drag(from.x, from.y, to.x, to.y)
            } else if (from != Offset.Unspecified) {
                pinched = true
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
