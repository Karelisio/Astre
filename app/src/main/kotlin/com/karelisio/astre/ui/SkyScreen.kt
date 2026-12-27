package com.karelisio.astre.ui

import android.Manifest
import android.animation.ValueAnimator
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetScaffold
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.karelisio.astre.Link
import com.karelisio.astre.R
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.isIn
import com.karelisio.astre.data.Layer
import com.karelisio.astre.data.Settings
import com.karelisio.astre.sky.Compass
import com.karelisio.astre.sky.PortraitPainter
import com.karelisio.astre.sky.SkyPainter
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.theme.LocalRedNight
import com.karelisio.astre.ui.theme.OverSkyTheme
import com.karelisio.astre.update.Answer
import com.karelisio.astre.update.Release
import com.karelisio.astre.update.Stage
import com.karelisio.astre.update.Updater
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Les écrans qui couvrent le ciel, du plus bas au plus haut. */
private enum class Cover { TONIGHT, SETTINGS, ACCESSES, ABOUT }

/**
 * Le ciel en temps réel : suit le téléphone grâce à la boussole, et les doigts. `save` enregistre un choix dans les réglages. `link` :
 * ce qu'il faut montrer, venu du dehors ; `onLinked` le retire. `onWelcome` : revoir l'accueil.
 */
@Composable
internal fun SkyScreen(
    state: SkyState, compass: Compass, settings: Settings, save: Save, link: Link? = null, onLinked: () -> Unit = {}, onWelcome: () -> Unit = {},
    updater: Updater = Updater.of(LocalContext.current),
) {
    val spot = settings.spot
    val view = LocalView.current
    // Avant la première image, sinon le bouton de suivi apparaîtrait un instant.
    val canFollow = remember(state, compass) { compass.available.also { if (it) state.pilot.follow() } }
    LaunchedEffect(compass, state.place) { compass.setPlace(state.place) }
    LaunchedEffect(state, compass, settings.follow, settings.drag) {
        compass.pace = settings.follow.pace
        state.pilot.reach = settings.drag.reach
    }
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
            launch { state.refreshCourse() }
            while (true) {
                state.updateAim()
                delay(200)
            }
        }
    }
    var choosingPlace by rememberSaveable { mutableStateOf(false) }
    var choosingDate by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var covers by rememberSaveable { mutableStateOf(listOf<Cover>()) }
    val pages = Cover.entries.map { cover -> remember { MutableTransitionState(cover in covers) }.apply { targetState = cover in covers } }
    fun close(cover: Cover) {
        covers = covers - cover
    }
    // Sous un écran posé, le ciel ne se dessine plus et n'a plus besoin des capteurs.
    val buried by remember { derivedStateOf { pages.any { it.isIdle && it.currentState } } }
    LifecycleStartEffect(compass, buried) {
        if (!buried) compass.start()
        onStopOrDispose { compass.stop() }
    }
    var camera by remember { mutableStateOf(false) }
    var trouble by remember { mutableStateOf<CameraTrouble?>(null) }
    val context = LocalContext.current
    val activity = LocalActivity.current
    fun openCamera() {
        trouble = null
        // L'image suit le téléphone : le ciel aussi.
        state.pilot.follow()
        camera = true
    }
    var askedAt by remember { mutableLongStateOf(0) }
    val permission = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        if (granted) openCamera()
        else trouble = if (activity.refusesForGood(Manifest.permission.CAMERA, askedAt)) CameraTrouble.BLOCKED else CameraTrouble.REFUSED
    }
    fun mayFilm() = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    fun askCamera() {
        if (mayFilm()) return openCamera()
        askedAt = SystemClock.elapsedRealtime()
        permission.launch(Manifest.permission.CAMERA)
    }
    LifecycleResumeEffect(trouble) {
        // De retour des réglages, l'autorisation accordée.
        if ((trouble == CameraTrouble.REFUSED || trouble == CameraTrouble.BLOCKED) && mayFilm()) openCamera()
        onPauseOrDispose {}
    }
    var updating by rememberSaveable { mutableStateOf(false) }
    var reading by remember { mutableStateOf<Release?>(null) }
    LaunchedEffect(link) {
        if (link == null) return@LaunchedEffect
        // Rien ne doit cacher ce qu'on vient voir.
        choosingPlace = link == Link.Place
        choosingDate = false
        searching = false
        camera = false
        trouble = null
        updating = false
        reading = null
        covers = if (link == Link.Tonight) listOf(Cover.TONIGHT) else emptyList()
        if (link is Link.Visit && link.target?.isIn(state.assets.catalog) != false) {
            // L'orbite se relit d'abord : sans elle, l'ISS n'est nulle part.
            if (link.target == Target.Iss) withTimeoutOrNull(2000) { snapshotFlow { state.orbit }.first { it != null } }
            state.visit(link.target, link.epochMillis)
        }
        onLinked()
    }
    val filming = camera && covers.isEmpty()
    SkyContent(
        state, canFollow = canFollow, needsCalibration = compass.needsCalibration, placeName = spot?.name,
        onPlace = { choosingPlace = true }, onDate = { choosingDate = true }, onRedNight = { save { setRedNight(it) } }, onSearch = { searching = true },
        onTonight = { covers = listOf(Cover.TONIGHT) }, hidden = { buried },
        camera = CameraChoice(
            filming, hint = !settings.aligned, onChange = { if (it) askCamera() else camera = false }, onAligned = { save { setAligned() } },
            image = {
                CameraImage(filming, state.immersion) {
                    camera = false
                    trouble = it
                }
            },
        ),
        onSettings = { covers = listOf(Cover.SETTINGS) }, layers = settings.hidden, frames = settings.frames,
    )
    trouble?.let { shown ->
        CameraSheet(shown, state.animate, onAction = {
            if (shown == CameraTrouble.BLOCKED) context.show(context.appSettings())
            else {
                trouble = null
                askCamera()
            }
        }, onDismiss = { trouble = null })
    }
    if (choosingPlace) PlaceSheet(spot, { save { setSpot(it) } }, onDismiss = { choosingPlace = false })
    if (searching) SearchSheet(state, onTarget = state::select, onDismiss = { searching = false })
    if (choosingDate) DateDialog(state, onDismiss = { choosingDate = false })
    Overlay(pages[Cover.TONIGHT.ordinal], { close(Cover.TONIGHT) }) {
        TonightScreen(
            state,
            AlertChoice(settings.alerts, settings.cloudLimit, { save { setAlerts(it) } }, { save { setCloudLimit(it) } }, if (spot == null) ({ choosingPlace = true }) else null),
            onVisit = { target, epochMillis ->
                close(Cover.TONIGHT)
                state.visit(target, epochMillis)
            },
            onClose = { close(Cover.TONIGHT) }, it,
        )
    }
    val accesses = rememberAccesses()
    val scope = rememberCoroutineScope()
    // Dérivé : les réglages ne se recomposent pas à chaque bloc reçu.
    val percent by remember(updater) { derivedStateOf { if (updater.stage == Stage.Downloading) (100 * updater.received / (updater.release?.apk?.size ?: 1)).toInt() else null } }
    Overlay(pages[Cover.SETTINGS.ordinal], { close(Cover.SETTINGS) }) {
        val release = updater.release
        SettingsScreen(
            state.assets, settings, save, accesses.granted.size,
            UpdateChoice(
                "${updater.current}", release?.let { "${it.version}" }, updater.checking, updater.answer, percent,
                onCheck = {
                    scope.launch {
                        updater.check(urgent = true)
                        if (updater.answer == Answer.FOUND) updating = true
                    }
                },
                onOpen = { updating = true },
            ),
            SettingsDoors({ choosingPlace = true }, { covers = covers + Cover.ACCESSES }, onWelcome, { covers = covers + Cover.ABOUT }), state.animate, onClose = { close(Cover.SETTINGS) }, it, covered = covers.lastOrNull() != Cover.SETTINGS,
        )
    }
    Overlay(pages[Cover.ACCESSES.ordinal], { close(Cover.ACCESSES) }) { AccessesScreen(accesses, state.animate, { close(Cover.ACCESSES) }, it) }
    Overlay(pages[Cover.ABOUT.ordinal], { close(Cover.ABOUT) }) {
        AboutScreen("${updater.current}", remember { context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode }, { close(Cover.ABOUT) }, it)
    }

    // Une nouvelle version ne se montre que si l'on ne fait rien d'autre.
    val free by remember(state) {
        derivedStateOf {
            val time = state.minute * 60_000
            covers.isEmpty() && !choosingPlace && !choosingDate && !searching && !camera && trouble == null && state.selection == null && !state.guiding &&
                state.passes.none { time in it.rise.epochMillis - 60_000..it.set.epochMillis }
        }
    }
    val found = updater.release
    var declined by rememberSaveable { mutableStateOf<String?>(null) }
    // Panneau refermé, un téléchargement continue sans bruit ; il ne revient que s'il échoue.
    val busy = updater.stage.let { it !is Stage.Offered && it !is Stage.Failed && it !is Stage.Locked }
    LaunchedEffect(free, busy, found, updater.news, settings.postponed) {
        if (!free || busy || updating || reading != null) return@LaunchedEffect
        delay(1200)
        updater.news?.let {
            reading = it
            return@LaunchedEffect
        }
        val version = "${found?.version ?: return@LaunchedEffect}"
        val waiting = settings.postponed == version && System.currentTimeMillis() - settings.postponedAt in 0 until DAY
        if (!waiting && declined != version) updating = true
    }
    ConfirmInstall(updater)
    reading?.let { news -> NewsSheet(news, state.animate, onShown = { scope.launch { updater.newsSeen() } }, onDismiss = { reading = null }) }
    if (updating) UpdateSheet(
        updater, state.animate,
        onLater = {
            updating = false
            found?.let {
                declined = "${it.version}"
                save { postpone("${it.version}", System.currentTimeMillis()) }
            }
        },
        onHide = { updating = false },
    )
}

private const val DAY = 86_400_000L

/** Un écran posé sur le ciel, qui suit le geste retour. */
@Composable
private fun Overlay(page: MutableTransitionState<Boolean>, onBack: () -> Unit, content: @Composable (Modifier) -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        page, enter = slideInVertically(motion.defaultSpatialSpec()) { it / 5 } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.defaultSpatialSpec()) { it / 5 } + fadeOut(motion.fastEffectsSpec()),
    ) {
        val back = predictiveBack(page.targetState, onBack)
        content(
            Modifier.fillMaxSize().graphicsLayer {
                translationY = back.value * 90.dp.toPx()
                alpha = 1 - .4f * back.value
            },
        )
    }
}

/** Le ciel, son habillage et la fiche de l'astre choisi. `placeName` : null tant qu'aucun lieu n'est choisi. `hidden` : un écran le couvre, inutile de dessiner. `layers` : couches cachées ; `frames` : compter les images. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SkyContent(
    state: SkyState,
    canFollow: Boolean,
    needsCalibration: Boolean,
    placeName: String?,
    onPlace: () -> Unit,
    onDate: () -> Unit,
    onRedNight: (Boolean) -> Unit,
    onSearch: () -> Unit,
    onTonight: () -> Unit = {},
    hidden: () -> Boolean = { false },
    camera: CameraChoice = CameraChoice(false),
    onSettings: () -> Unit = {},
    layers: Set<Layer> = emptySet(),
    frames: Boolean = false,
    rate: FrameRate = remember { FrameRate() },
) {
    val density = LocalDensity.current
    val redNight = LocalRedNight.current
    val painter = remember(state, density, redNight, state.animate) { state.painter(density, redNight) }
    val covered = painter.covered
    val aim = state.aim
    val constellation = state.assets.catalog.constellations[aim.constellation].name
    val description = stringResource(R.string.sky_description, listOf(aim.direction.lowercase(), aim.height).filter { it.isNotEmpty() }.joinToString(), constellation)
    var arcOpen by rememberSaveable { mutableStateOf(true) }
    val portraits = rememberPortraitPainter(state)
    val view = LocalView.current
    fun choose(target: Target?) {
        if (target != null) view.feel(HapticFeedbackConstants.CONTEXT_CLICK)
        state.select(target)
    }
    val align by rememberUpdatedState(camera.onAligned)
    val filmed by rememberUpdatedState(camera.on)
    val filming by remember(state, camera.on) { derivedStateOf { camera.on || state.immersion.amount > 0 } }
    val sheet = rememberBottomSheetState(if (state.selection != null && !state.guiding) SheetValue.PartiallyExpanded else SheetValue.Hidden)
    val flight = remember(state, sheet) { Flight(state, sheet) }
    CardScaffold(state, sheet, flight, painter, portraits, onGuide = {
        view.feel(HapticFeedbackConstants.CONFIRM)
        state.guide()
    }, onTarget = ::choose) {
        // Les gestes du ciel sont sur le parent : l'habillage prend d'abord les siens, le reste déplace le ciel.
        BoxWithConstraints(
            Modifier.fillMaxSize().pointerInput(state, painter) {
                skyGestures(state, { filmed }, onAlign = { align() }) { if (!state.guiding) choose(painter.pick(state.view, state.ephemeris.sky, it.x, it.y)) }
            },
        ) {
            if (filming) CameraLayer(state.immersion, camera.image)
            Canvas(Modifier.fillMaxSize().semantics { contentDescription = description }) {
                if (hidden()) return@Canvas
                state.view.resize(size.width, size.height)
                painter.hidden = layers
                painter.gone = flight.target.takeIf { flight.shared }
                painter.left = flight.left
                rate.drawn(state.frameNanos)
                drawIntoCanvas { painter.draw(it.nativeCanvas, state) }
                flight.look(painter)
            }
            val target = state.selection
            if (state.guiding && target != null) GuideSight(state, Modifier.fillMaxSize())
            val back = predictiveBack(state.guiding, state::stopGuiding)
            val retreat = predictiveBack(camera.on && target == null) { camera.onChange(false) }
            LaunchedEffect(state, retreat) { snapshotFlow { retreat.value }.collect { state.immersion.retreat = it } }
            // Rendre la vue au téléphone ou, quand il la tient, oublier le recalage.
            val side: @Composable () -> Unit = {
                FollowButton(state, canFollow)
                Realign(state)
            }
            val toolbar: @Composable () -> Unit = { SkyToolbar(canFollow, camera, arcOpen, { arcOpen = it }, onRedNight, onSearch, onTonight, onSettings) }
            val hint: @Composable () -> Unit = {
                val ready by remember(state) { derivedStateOf { state.immersion.amount == 1f } }
                Appearing(camera.on && camera.hint && ready) { AlignHint(state.animate, camera.onAligned, Modifier.padding(bottom = 12.dp)) }
            }
            val guide: @Composable () -> Unit = {
                if (target != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.padding(bottom = 12.dp)) { side() }
                        GuideCard(state, target, portraits, onStop = { state.select(null) }, onCard = state::stopGuiding, Modifier.widthIn(max = 480.dp).graphicsLayer {
                            translationY = back.value * 60.dp.toPx()
                            alpha = 1 - .5f * back.value
                        })
                    }
                }
            }
            OverSkyTheme {
                Column(Modifier.safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp).covers(covered, 0)) {
                    Header(state, constellation, showTime = (!arcOpen || target != null) && state.shifted)
                    PlaceButton(placeName, onPlace)
                }
                if (frames) Frames(rate, Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 20.dp))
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
                            hint()
                            if (state.guiding) guide()
                            else Appearing(target == null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    toolbar()
                                    side()
                                }
                            }
                        }
                        if (target == null) TimeArea(state, arcOpen, onDate, Modifier.weight(1f, fill = false).widthIn(max = 400.dp).covers(covered, 2))
                    }
                } else {
                    Column(
                        Modifier.align(Alignment.BottomCenter).bottomShade(redNight).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 12.dp).covers(covered, 1),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Appearing(calibrating) { Box(Modifier.padding(bottom = 12.dp)) { CalibrationCard(state.animate) } }
                        if (state.guiding) guide()
                        else {
                            hint()
                            TimeArea(state, arcOpen, onDate, Modifier.widthIn(max = 440.dp), side)
                            Spacer(Modifier.height(12.dp))
                            toolbar()
                        }
                    }
                }
            }
        }
    }
}

/** À part : lui seul se recompose quand la mesure change. */
@Composable
private fun Frames(rate: FrameRate, modifier: Modifier) {
    if (rate.perSecond > 0) Text(
        stringResource(R.string.frames, rate.perSecond), modifier.clearAndSetSemantics {}, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f),
        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", shadow = Shadow(Color(0x80000000), Offset.Zero, 14f)),
    )
}

/** Avancement du geste retour, de 0 à 1 : la surface qu'il referme le suit. `onBack` est appelé si le geste va au bout. */
@Composable
private fun predictiveBack(enabled: Boolean, onBack: () -> Unit): Animatable<Float, AnimationVector1D> {
    val progress = remember { Animatable(0f) }
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { progress.snapTo(it.progress) }
            onBack()
        } finally {
            withContext(NonCancellable) { progress.animateTo(0f) }
        }
    }
    return progress
}

/** Pose sur le ciel la fiche de l'astre choisi : à mi-hauteur d'abord, puis tout entière si on la tire. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardScaffold(state: SkyState, sheet: SheetState, flight: Flight, painter: SkyPainter, portraits: PortraitPainter, onGuide: () -> Unit, onTarget: (Target?) -> Unit, sky: @Composable () -> Unit) {
    val selection = state.selection
    val open = selection != null && !state.guiding
    // Garde le dernier astre à l'écran pendant que la fiche se referme.
    var shown by remember { mutableStateOf(selection) }
    if (selection != null) shown = selection
    if (selection != null && flight.target != selection) {
        // Un autre astre part du ciel, même si la fiche est déjà là.
        if (state.animate) flight.leap = 0f
        flight.target = selection
    }
    val spring = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(selection) { if (selection != null) animate(flight.leap, 1f, animationSpec = spring) { value, _ -> flight.leap = value } }
    LaunchedEffect(open, selection) {
        if (open) sheet.partialExpand() else sheet.hide()
        if (!open && selection == null) {
            shown = null
            flight.target = null
        }
    }
    LaunchedEffect(sheet) {
        // Tirée vers le bas jusqu'à disparaître, la fiche lâche l'astre.
        snapshotFlow { sheet.currentValue }.drop(1).collect { if (it == SheetValue.Hidden && !state.guiding && sheet.targetValue == SheetValue.Hidden) onTarget(null) }
    }
    PredictiveBackHandler(open) { events ->
        try {
            events.collect { flight.back.snapTo(it.progress) }
            state.select(null)
            // La fiche finit de descendre d'où le doigt l'a laissée.
            snapshotFlow { sheet.currentValue == SheetValue.Hidden || state.selection != null }.first { it }
        } finally {
            withContext(NonCancellable) { flight.back.animateTo(0f) }
        }
    }
    BoxWithConstraints {
        val wide = maxWidth > maxHeight
        state.holdAt = if (wide) .28f else .33f
        val height = maxHeight
        val peek = height * if (wide) .56f else .57f
        flight.floor = constraints.maxHeight.toFloat()
        flight.rest = flight.floor - with(LocalDensity.current) { peek.toPx() }
        // Le geste retour emporte la fiche ; son astre, lui, regagne le ciel.
        val slide = Modifier.graphicsLayer { translationY = flight.back.value * .45f * peek.toPx() }
        BottomSheetScaffold(
            sheetContent = {
                shown?.let {
                    // La poignée, transparente, garde ses actions pour TalkBack ; la fiche passe dessous et dessine la sienne.
                    val shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
                    Surface(slide.overHandle().heightIn(max = height * .88f), shape, MaterialTheme.colorScheme.surface) {
                        TargetSheet(state, it, portraits, onGuide, onTarget, flight = flight)
                    }
                }
            },
            scaffoldState = rememberBottomSheetScaffoldState(sheet),
            sheetPeekHeight = peek,
            sheetContainerColor = Color.Transparent,
            sheetShadowElevation = 0.dp,
            sheetDragHandle = { Spacer(Modifier.fillMaxWidth().height(HANDLE)) },
            containerColor = Color.Transparent,
        ) { sky() }
        FlightLayer(flight, state, painter, portraits, Modifier.fillMaxSize())
    }
}

private val HANDLE = 48.dp

/** Remonte la fiche sur la poignée de son panneau. */
private fun Modifier.overHandle() = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val lift = HANDLE.roundToPx()
    layout(placeable.width, (placeable.height - lift).coerceAtLeast(0)) { placeable.place(0, -lift) }
}

/** Place prise par l'habillage : le peintre du ciel n'y écrit aucun nom. */
private fun Modifier.covers(covered: Array<Rect?>, zone: Int) = onGloballyPositioned { covered[zone] = it.boundsInRoot() }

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
        val swap = swap()
        AnimatedContent(aim.direction, transitionSpec = { swap }) {
            Text(it, color = ink, style = MaterialTheme.typography.headlineLargeEmphasized.copy(shadow = shadow))
        }
        // Seul le nombre roule ; la suite passe à la ligne si la police est grande.
        val height = stringResource(if (aim.altitude < 0) R.string.aim_below else R.string.aim_altitude, abs(aim.altitude))
        val cut = height.indexOf(' ')
        FlowRow {
            Row {
                Rolling(height.take(cut), small, ink.copy(alpha = .8f))
                Text(height.drop(cut) + " · ", color = ink.copy(alpha = .8f), style = small)
            }
            Text(constellation, color = ink.copy(alpha = .8f), style = small)
        }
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
            .tappable(CircleShape, stringResource(R.string.place_action), onClick)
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

/** L'arc du temps et, dès qu'on s'écarte du présent, « Maintenant », avec `side` à côté. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimeArea(state: SkyState, open: Boolean, onDate: () -> Unit, modifier: Modifier, side: @Composable () -> Unit = {}) {
    val motion = MaterialTheme.motionScheme
    val view = LocalView.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), itemVerticalAlignment = Alignment.CenterVertically) {
            Appearing(state.shifted) {
                SkyButton(R.drawable.ic_now, R.string.time_now) {
                    view.feel(HapticFeedbackConstants.CONFIRM)
                    state.returnToNow()
                }
            }
            side()
        }
        AnimatedVisibility(
            open,
            enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
            exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        ) { TimeArcPanel(state, onDate) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkyButton(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) {
    FilledTonalButton(onClick, ButtonDefaults.shapes(), Modifier.heightIn(min = 48.dp)) {
        Icon(painterResource(icon), null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
    }
}

/** Annule le décalage posé au doigt sur l'image, qui vaut pour tout le suivi. */
@Composable
private fun Realign(state: SkyState) {
    val view = LocalView.current
    Appearing(state.pilot.corrected && state.pilot.following) {
        SkyButton(R.drawable.ic_realign, R.string.camera_realign) {
            view.feel(HapticFeedbackConstants.CONFIRM)
            state.pilot.realign()
        }
    }
}

/** Les commandes : six boutons de 48 dp, tout juste la largeur d'un écran de 360 dp ; rien d'autre à côté en portrait. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkyToolbar(canFollow: Boolean, camera: CameraChoice, arcOpen: Boolean, onArc: (Boolean) -> Unit, onRedNight: (Boolean) -> Unit, onSearch: () -> Unit, onTonight: () -> Unit, onSettings: () -> Unit) {
    val view = LocalView.current
    val redNight = LocalRedNight.current
    HorizontalFloatingToolbar(
        expanded = true,
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
            toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = .88f),
        ),
        expandedShadowElevation = 0.dp,
    ) {
        fun click(open: () -> Unit) = {
            view.feel(HapticFeedbackConstants.CONTEXT_CLICK)
            open()
        }
        IconButton(click(onSearch), IconButtonDefaults.shapes(), Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_search), stringResource(R.string.search), tint = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.width(4.dp))
        IconButton(click(onTonight), IconButtonDefaults.shapes(), Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_tonight), stringResource(R.string.tonight), tint = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.width(4.dp))
        // Sans capteur, l'image ne dirait pas où elle regarde.
        if (canFollow) {
            ToolbarToggle(camera.on, R.drawable.ic_camera, R.string.camera) {
                view.feelToggle(it)
                camera.onChange(it)
            }
            Spacer(Modifier.width(4.dp))
        }
        ToolbarToggle(arcOpen, R.drawable.ic_arc, R.string.time_arc) {
            view.feelToggle(it)
            onArc(it)
        }
        Spacer(Modifier.width(4.dp))
        ToolbarToggle(redNight, R.drawable.ic_red_night, R.string.red_night) {
            view.feelToggle(it)
            onRedNight(it)
        }
        Spacer(Modifier.width(4.dp))
        IconButton(click(onSettings), IconButtonDefaults.shapes(), Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings), tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Rend la vue au téléphone. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FollowButton(state: SkyState, canFollow: Boolean) {
    val view = LocalView.current
    Appearing(canFollow && !state.pilot.following) {
        FloatingToolbarDefaults.VibrantFloatingActionButton(
            onClick = {
                view.feel(HapticFeedbackConstants.CONFIRM)
                state.pilot.follow()
            },
            modifier = Modifier.size(64.dp),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) { Icon(painterResource(R.drawable.ic_follow), stringResource(R.string.follow_phone)) }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CameraSheet(trouble: CameraTrouble, animate: Boolean, onAction: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismiss, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        RedNightBars()
        Box(Modifier.verticalScroll(rememberScrollState())) { CameraPanel(trouble, animate, onAction, onDismiss) }
    }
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
                    val day = picker.selectedDateMillis?.let { LocalDate.ofEpochDay(it / 86_400_000) }
                    // Le même jour, le ciel ne bouge pas : l'heure a pu avancer depuis l'ouverture.
                    if (day != null && day != shown.toLocalDate()) state.travelTo(shown.with(day).toInstant().toEpochMilli())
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

/**
 * Un doigt déplace le ciel, avec de l'élan ; deux doigts zooment autour d'eux, sans quitter le suivi du téléphone ; toucher choisit.
 * En vue caméra (`filmed`), même avant l'image, le doigt recale le ciel, et `onAlign` est appelé.
 */
private suspend fun PointerInputScope.skyGestures(state: SkyState, filmed: () -> Boolean, onAlign: () -> Unit, onTap: (Offset) -> Unit) {
    val pilot = state.pilot
    val tracker = VelocityTracker()
    awaitEachGesture {
        val down = awaitFirstDown()
        pilot.fling(0f, 0f)
        tracker.resetTracking()
        var pointers = 1
        var dragging = false
        var pinched = false
        val filming = filmed() && pilot.following
        while (true) {
            val event = awaitPointerEvent()
            val count = event.changes.count { it.pressed }
            if (count == 0) {
                // Le lever compte aussi : un doigt immobile avant de partir ne lance rien.
                event.changes.forEach { tracker.addPointerInputChange(it) }
                if (!dragging && !pinched && event.changes[0].uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) onTap(down.position)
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
                if (dragging && from != Offset.Unspecified) {
                    if (filming) pilot.align(from.x, from.y, to.x, to.y) else pilot.drag(from.x, from.y, to.x, to.y)
                }
            } else if (from != Offset.Unspecified) {
                pinched = true
                if (pilot.following) state.immersion.pinch(event.calculateZoom())
                else pilot.drag(from.x, from.y, to.x, to.y, event.calculateZoom())
                dragging = !pilot.following
            }
            pointers = count
            event.changes.forEach { it.consume() }
        }
        if (dragging && filming) onAlign()
        else if (dragging && pointers == 1) tracker.calculateVelocity().let { pilot.fling(it.x, it.y) }
    }
}
