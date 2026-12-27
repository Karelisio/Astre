package com.karelisio.astre.ui

import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karelisio.astre.R
import com.karelisio.astre.astro.IssPass
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.passes
import com.karelisio.astre.data.Feel
import com.karelisio.astre.data.Layer
import com.karelisio.astre.data.Settings
import com.karelisio.astre.data.SettingsStore
import com.karelisio.astre.sky.Ephemeris
import com.karelisio.astre.sky.OrientationFilter
import com.karelisio.astre.sky.Pilot
import com.karelisio.astre.sky.SkyAssets
import com.karelisio.astre.sky.SkyPainter
import com.karelisio.astre.sky.Viewpoint
import com.karelisio.astre.ui.theme.LocalRedNight
import com.karelisio.astre.ui.theme.OverSkyTheme
import com.karelisio.astre.update.Answer
import java.time.Instant
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Enregistre un réglage. */
internal typealias Save = (suspend SettingsStore.() -> Unit) -> Unit

/** La mise à jour, vue des réglages. `progress` : part reçue d'un téléchargement en cours. */
internal class UpdateChoice(val version: String, val found: String? = null, val checking: Boolean = false, val answer: Answer? = null, val progress: Int? = null, val onCheck: () -> Unit = {}, val onOpen: () -> Unit = {})

/** Où mènent les réglages. */
internal class SettingsDoors(val onPlace: () -> Unit = {}, val onAccesses: () -> Unit = {}, val onWelcome: () -> Unit = {}, val onAbout: () -> Unit = {})

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsScreen(
    assets: SkyAssets, settings: Settings, save: Save, granted: Int, update: UpdateChoice, doors: SettingsDoors, animate: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier, covered: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val scroll = rememberScrollState()
    // Hors de vue, le ciel d'exemple s'arrête.
    val inView by remember { derivedStateOf { scroll.value < 900 } }
    val view = LocalView.current
    fun toggle(on: Boolean, change: suspend SettingsStore.() -> Unit) {
        view.feelToggle(on)
        save(change)
    }
    Column(modifier.background(colors.surface).verticalScroll(scroll)) {
        OverSkyTheme {
            Box(Modifier.fillMaxWidth().height(316.dp).clipToBounds()) {
                val density = LocalDensity.current
                // Le titre et la flèche sont posés sur ce ciel : aucun nom dessous.
                val top = WindowInsets.statusBars.getTop(density) + with(density) { 48.dp.toPx() + 60.sp.toPx() }
                SkySample(assets, settings.hidden, animate, inView && !covered, Modifier.fillMaxSize(), top)
                val shade = if (LocalRedNight.current) Color.Black else Color(0xFF050918)
                Box(Modifier.fillMaxWidth().height(150.dp).background(Brush.verticalGradient(0f to shade.copy(alpha = .85f), .7f to shade.copy(alpha = .7f), 1f to shade.copy(alpha = 0f))))
                Column(Modifier.statusBarsPadding()) {
                    CloseButton(R.drawable.ic_back, onClose)
                    Text(
                        stringResource(R.string.settings), Modifier.padding(horizontal = 24.dp, vertical = 4.dp).semantics { heading() },
                        color = MaterialTheme.colorScheme.onSurface, style = type.displaySmallEmphasized,
                    )
                }
                Box(Modifier.fillMaxWidth().height(28.dp).align(Alignment.BottomCenter).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(colors.surface))
            }
        }
        Column(Modifier.widthIn(max = 640.dp).align(Alignment.CenterHorizontally).navigationBarsPadding().padding(bottom = 32.dp)) {
            Title(stringResource(R.string.settings_layers), top = 0)
            Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), Arrangement.spacedBy(8.dp)) {
                val density = LocalDensity.current
                // En grands caractères sur un petit écran, un nom ne tient plus à deux de front.
                val abreast = if (with(density) { LocalWindowInfo.current.containerSize.width.toDp() } < 265.dp * density.fontScale) 1 else 2
                for (pair in Layer.entries.chunked(abreast)) Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
                    for (layer in pair) LayerTile(layer, layer !in settings.hidden, Modifier.weight(1f).fillMaxHeight()) { toggle(it) { setLayer(layer, it) } }
                }
            }

            Title(stringResource(R.string.settings_motion))
            FeelChoice(R.string.settings_follow, listOf(R.string.follow_calm, R.string.follow_normal, R.string.follow_lively), settings.follow, { save { setFollow(it) } }) { FollowSample(it, animate) }
            FeelChoice(R.string.settings_drag, listOf(R.string.drag_calm, R.string.drag_normal, R.string.drag_lively), settings.drag, { save { setDrag(it) } }) { DragSample(it, animate) }

            Title(stringResource(R.string.settings_iss))
            Alerts(AlertChoice(settings.alerts, settings.cloudLimit, { save { setAlerts(it) } }, { save { setCloudLimit(it) } }, if (settings.spot == null) doors.onPlace else null))

            Title(stringResource(R.string.settings_watch), top = 16)
            Spacer(Modifier.size(8.dp))
            Door(R.drawable.ic_place, stringResource(R.string.place_title), settings.spot?.name ?: stringResource(R.string.place_default), doors.onPlace)
            SwitchRow(stringResource(R.string.red_night), settings.redNight, stringResource(R.string.settings_red)) { toggle(it) { setRedNight(it) } }
            SwitchRow(stringResource(R.string.settings_vibrate), settings.vibrate) {
                // Se fait sentir en s'allumant, pas en s'éteignant.
                vibrate = it
                toggle(it) { setVibrate(it) }
            }
            SwitchRow(stringResource(R.string.settings_frames), settings.frames, stringResource(R.string.settings_frames_text)) { toggle(it) { setFrames(it) } }

            Title(stringResource(R.string.app_name))
            Spacer(Modifier.size(8.dp))
            UpdateRow(update)
            Door(R.drawable.ic_shield, stringResource(R.string.accesses), stringResource(R.string.accesses_count, granted, Access.entries.size), doors.onAccesses)
            Door(R.drawable.ic_station, stringResource(R.string.settings_welcome), null, doors.onWelcome)
            Door(R.drawable.ic_info, stringResource(R.string.about), stringResource(R.string.settings_about), doors.onAbout)
        }
    }
}

/** Une ligne qui mène ailleurs. */
@Composable
private fun Door(@DrawableRes icon: Int, title: String, detail: String?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().tappable(RectangleShape, onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 24.dp, vertical = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = colors.tertiary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        Icon(painterResource(R.drawable.ic_more), null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UpdateRow(update: UpdateChoice) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val words = when {
        update.progress != null -> stringResource(R.string.update_state_downloading, update.progress)
        update.answer == Answer.OFFLINE -> stringResource(R.string.update_state_offline)
        update.answer == Answer.ERROR -> stringResource(R.string.update_state_error)
        update.answer == Answer.TOO_SOON -> stringResource(R.string.update_state_soon)
        update.found != null -> stringResource(R.string.update_title, update.found)
        update.answer == Answer.UP_TO_DATE -> stringResource(R.string.update_state_none, update.version)
        else -> stringResource(R.string.update_state, update.version)
    }
    Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_update), null, Modifier.size(24.dp), tint = colors.tertiary)
            Column {
                Text(stringResource(R.string.update), style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                Text(words, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        FilledTonalButton(
            {
                view.feel(HapticFeedbackConstants.CONTEXT_CLICK)
                if (update.found != null) update.onOpen() else if (!update.checking) update.onCheck()
            },
            ButtonDefaults.shapes(), Modifier.padding(start = 40.dp).heightIn(min = 48.dp),
        ) {
            AnimatedContent(update.checking, contentAlignment = Alignment.Center) {
                if (it) LoadingIndicator(Modifier.size(24.dp), color = colors.onSecondaryContainer)
                else Text(stringResource(if (update.found != null) R.string.update_see else R.string.update_check), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

private val Demo = Place(45.19, 5.72)

/** 4 août 2027, 23 h 01 à Grenoble : la Voie lactée est au sud. */
private val DemoTime = Instant.parse("2027-08-04T21:01:20Z").toEpochMilli()

/** Une orbite inventée, qui fait passer l'ISS dans l'aperçu à cet instant. */
private val DemoOrbit = Orbit(Instant.parse("2027-07-31T22:06:00Z"), 15.50957674, .0003580, 51.6393, 160.4574, 140.6673, 205.7250, .27310e-3)

/** Un vrai ciel d'été, qui change quand on coche une couche. `top` : hauteur prise par le titre, en pixels. */
@Composable
internal fun SkySample(assets: SkyAssets, hidden: Set<Layer>, animate: Boolean, moving: Boolean, modifier: Modifier, top: Float = 0f) {
    val density = LocalDensity.current
    val red = LocalRedNight.current
    val sample by produceState(ready) { if (value == null) value = withContext(Dispatchers.Default) { sample(assets) } }
    // Préparé hors du fil principal, pour ne pas accrocher l'arrivée de l'écran ; sans animation, rien n'accroche.
    val brush by produceState(brush?.takeIf { it.fits(density, red, animate) } ?: if (animate) null else SkyPainter(assets, density, red, false), density, red) {
        if (value?.fits(density, red, animate) != true) value = withContext(Dispatchers.Default) { SkyPainter(assets, density, red, animate) }
        com.karelisio.astre.ui.brush = value
    }
    val view = remember { Viewpoint().also { Pilot(it).look(150f, 26f) }.apply { field = 92f } }
    var nanos by remember { mutableLongStateOf(0L) }
    val start = remember { LongArray(1) }
    if (animate && moving) LaunchedEffect(Unit) {
        val onFrame = { now: Long ->
            if (start[0] == 0L) start[0] = now
            nanos = now
        }
        while (true) withFrameNanos(onFrame)
    }
    Canvas(modifier) {
        // Celui d'un autre thème éblouirait le temps que le nouveau soit prêt.
        val painter = brush?.takeIf { it.fits(density, red, animate) }
        val (ephemeris, pass) = sample.takeIf { painter != null } ?: return@Canvas drawRect(if (red) Color.Black else Color(0xFF0B1230))
        if (painter == null) return@Canvas
        view.resize(size.width, size.height)
        painter.hidden = hidden
        painter.pass = pass
        if (painter.covered[0]?.bottom != top) painter.covered[0] = Rect(0f, 0f, size.width, top)
        drawIntoCanvas { painter.draw(it.nativeCanvas, view, ephemeris, Demo, DemoTime + (nanos - start[0]) / 1_000_000 % 60_000, nanos) }
    }
}

private var ready: Pair<Ephemeris, IssPass?>? = null
private var brush: SkyPainter? = null

/** Le ciel de l'aperçu et le passage qui le traverse, calculés une fois. */
internal fun sample(assets: SkyAssets) = ready ?: Pair(
    Ephemeris(Instant.ofEpochMilli(DemoTime), Demo, assets.atmosphere, orbit = DemoOrbit), DemoOrbit.passes(Demo, DemoTime - 600_000).firstOrNull { DemoTime in it.rise.epochMillis..it.set.epochMillis },
).also { ready = it }

/** Une couche : son dessin, son nom ; pleine quand elle est montrée. */
@Composable
private fun LayerTile(layer: Layer, on: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val corner by animateDpAsState(if (on) 28.dp else 12.dp, MaterialTheme.motionScheme.fastSpatialSpec())
    val ground by animateColorAsState(if (on) colors.primaryContainer else colors.surfaceContainer)
    val ink by animateColorAsState(if (on) colors.onPrimaryContainer else colors.onSurfaceVariant)
    Row(
        modifier.clip(RoundedCornerShape(corner)).background(ground).toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 68.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(32.dp)) { layerSketch(layer, on, ink) }
        Text(
            stringResource(
                when (layer) {
                    Layer.LINES -> R.string.layer_lines
                    Layer.NAMES -> R.string.layer_names
                    Layer.MILKY_WAY -> R.string.layer_milky_way
                    Layer.LAND -> R.string.layer_land
                    Layer.CARDINALS -> R.string.layer_cardinals
                    Layer.STATION -> R.string.layer_station
                },
            ),
            color = ink, style = MaterialTheme.typography.titleSmall.copy(lineBreak = LineBreak.Heading),
        )
    }
}

private fun DrawScope.layerSketch(layer: Layer, on: Boolean, ink: Color) {
    val s = size.width
    fun at(x: Float, y: Float) = Offset(x * s, y * s)
    val thin = Stroke(.065f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (layer) {
        Layer.LINES -> {
            val stars = listOf(at(.06f, .74f), at(.32f, .52f), at(.56f, .60f), at(.70f, .86f), at(.96f, .62f), at(.84f, .22f), at(.56f, .60f))
            if (on) for (i in 1 until stars.size) drawLine(ink.copy(alpha = .7f), stars[i - 1], stars[i], .05f * s, StrokeCap.Round)
            for (star in stars) drawCircle(ink, .07f * s, star)
        }
        Layer.NAMES -> {
            drawPath(sparkle(at(.24f, .5f), .24f * s), ink)
            if (on) for ((y, x) in listOf(.38f to 1f, .62f to .82f)) drawLine(ink, at(.58f, y), at(x, y), .09f * s, StrokeCap.Round)
        }
        Layer.MILKY_WAY -> {
            if (on) rotate(-38f) { for (k in 0..3) drawOval(ink.copy(alpha = .2f), at(-.12f + .1f * k, .30f + .055f * k), Size((1.24f - .2f * k) * s, (.40f - .11f * k) * s)) }
            for ((x, y, r) in listOf(Triple(.2f, .78f, .05f), Triple(.42f, .52f, .07f), Triple(.62f, .44f, .045f), Triple(.80f, .20f, .06f), Triple(.18f, .2f, .04f), Triple(.84f, .74f, .04f))) drawCircle(ink, r * s, at(x, y))
        }
        Layer.LAND -> {
            val ridge = Path().apply {
                moveTo(0f, .82f * s)
                lineTo(.30f * s, .36f * s)
                lineTo(.50f * s, .64f * s)
                lineTo(.68f * s, .46f * s)
                lineTo(s, .82f * s)
                close()
            }
            if (on) drawPath(ridge, ink)
            drawPath(ridge, ink, style = thin)
        }
        Layer.CARDINALS -> {
            drawLine(ink, at(.02f, .66f), at(.98f, .66f), .05f * s, StrokeCap.Round)
            for (i in 0..4) drawLine(ink, at(.1f + .2f * i, .66f), at(.1f + .2f * i, if (i == 2) .90f else .78f), .05f * s, StrokeCap.Round)
            if (on) drawPath(Path().apply { moveTo(.38f * s, .48f * s); lineTo(.38f * s, .10f * s); lineTo(.62f * s, .48f * s); lineTo(.62f * s, .10f * s) }, ink, style = Stroke(.09f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Layer.STATION -> rotate(-30f) {
            for (x in floatArrayOf(.04f, .20f, .68f, .84f)) drawRoundRect(ink, at(x, .24f), Size(.12f * s, .52f * s), CornerRadius(.02f * s), style = if (on) Fill else Stroke(.035f * s))
            drawLine(ink, at(.06f, .5f), at(.94f, .5f), .07f * s)
            drawLine(ink, at(.5f, .32f), at(.5f, .68f), .10f * s, StrokeCap.Round)
        }
    }
}

/** Trois crans, avec le dessin de ce qu'ils changent. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FeelChoice(@StringRes title: Int, labels: List<Int>, value: Feel, onChange: (Feel) -> Unit, sample: @Composable (Feel) -> Unit) {
    val view = LocalView.current
    Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), Arrangement.spacedBy(10.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        sample(value)
        Row(Modifier.fillMaxWidth().selectableGroup(), Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
            for (feel in Feel.entries) ToggleButton(
                feel == value,
                {
                    if (feel != value) view.feel(HapticFeedbackConstants.CONTEXT_CLICK)
                    onChange(feel)
                },
                Modifier.weight(1f).heightIn(min = 48.dp).semantics { role = Role.RadioButton },
                shapes = when (feel) {
                    Feel.CALM -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    Feel.NORMAL -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    Feel.LIVELY -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 6.dp),
            ) { Text(stringResource(labels[feel.ordinal]), maxLines = 1, style = MaterialTheme.typography.titleSmall) }
        }
    }
}

/** Ce que mesure le téléphone tenu à la main, en gris, et ce que montre le ciel, en or : le vrai lissage, sur un vrai geste. */
@Composable
private fun FollowSample(feel: Feel, animate: Boolean) {
    val pace by animateFloatAsState(feel.pace, if (animate) MaterialTheme.motionScheme.slowEffectsSpec() else snap())
    val curves = remember(pace) { followCurves(pace) }
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(76.dp)) {
        val (hand, sky) = curves
        fun trace(values: FloatArray) = Path().apply {
            for (i in values.indices) {
                val x = size.width * i / (values.size - 1)
                val y = size.height * (.86f - .72f * values[i])
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        drawPath(trace(hand), colors.outline, style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))
        drawPath(trace(sky), colors.tertiary, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        val end = sky.size * 11 / 20
        drawPath(sparkle(Offset(size.width * end / (sky.size - 1), size.height * (.86f - .72f * sky[end])), 11.dp.toPx()), colors.tertiary)
    }
}

private const val TURN = 4

/** Trois secondes de la main qui tremble, tourne de 4° puis se pose : la mesure et le ciel, de 0 à 1. */
internal fun followCurves(pace: Float): Pair<FloatArray, FloatArray> {
    val filter = OrientationFilter().apply { this.pace = pace }
    val hand = FloatArray(180)
    val sky = FloatArray(hand.size)
    val turned = FloatArray(4)
    for (i in hand.indices) {
        val t = i / 60f
        hand[i] = 1 / (1 + exp(-(t - 1.3f) * 9)) + .035f * sin(41 * t) + .025f * sin(67 * t + 1)
        val half = hand[i] * TURN / 57.29578f / 2
        turned[2] = sin(half)
        turned[3] = cos(half)
        filter.sample(turned, 1 + i * 16_666_667L)
        filter.advance(1 / 60f)
        sky[i] = 2 * asin(filter.value[2].coerceIn(-1f, 1f)) * 57.29578f / TURN
    }
    return hand to sky
}

/** Le même geste du doigt, et le chemin que fait le ciel. */
@Composable
private fun DragSample(feel: Feel, animate: Boolean) {
    val reach by animateFloatAsState(feel.reach, if (animate) MaterialTheme.motionScheme.defaultSpatialSpec() else snap())
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(76.dp)) {
        val start = 20.dp.toPx()
        val finger = (size.width - 2 * start) / 1.75f
        val high = size.height * .28f
        val low = size.height * .74f
        val end = start + finger * reach
        // Le chemin de l'étoile, et la sienne à l'arrivée.
        drawLine(Brush.horizontalGradient(listOf(colors.tertiary.copy(alpha = .1f), colors.tertiary), start, end), Offset(start, high), Offset(end, high), 3.5.dp.toPx(), StrokeCap.Round)
        drawPath(sparkle(Offset(start, high), 7.dp.toPx()), colors.tertiary.copy(alpha = .45f))
        drawPath(sparkle(Offset(end, high), 12.dp.toPx()), colors.tertiary)
        drawLine(colors.outline, Offset(start, low), Offset(start + finger, low), 1.5.dp.toPx(), StrokeCap.Round)
        drawCircle(colors.outline, 4.dp.toPx(), Offset(start, low))
        drawCircle(colors.primary.copy(alpha = .22f), 15.dp.toPx(), Offset(start + finger, low))
        drawCircle(colors.primary, 9.dp.toPx(), Offset(start + finger, low))
    }
}

/** Les autorisations, une par une, telles qu'elles sont vraiment. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AccessesScreen(accesses: Accesses, animate: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Page(stringResource(R.string.accesses), onClose, modifier) {
        Text(stringResource(R.string.accesses_text), Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp), color = colors.onSurfaceVariant, style = type.bodyLarge)
        for (access in Access.entries) {
            val granted = access in accesses.granted
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), Arrangement.spacedBy(16.dp)) {
                Box {
                    // Une image vivante, mais une seule horloge par écran suffit : celles-ci restent posées.
                    AccessArt(access, granted, false, Modifier.size(76.dp))
                    GrantedMark(granted, animate, Modifier.align(Alignment.BottomEnd).size(26.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(access.label), style = type.titleLarge, color = colors.onSurface)
                    Text(stringResource(if (granted) R.string.access_granted else R.string.access_missing), style = type.titleSmall, color = if (granted) colors.tertiary else colors.onSurfaceVariant)
                    Text(stringResource(access.use), Modifier.padding(top = 2.dp), style = type.bodyMedium, color = colors.onSurfaceVariant)
                    if (!granted) {
                        val blocked = access in accesses.blocked
                        if (blocked) Text(stringResource(R.string.access_blocked), Modifier.padding(top = 4.dp), style = type.bodyMedium, color = colors.tertiary)
                        FilledTonalButton({ accesses.ask(access) }, ButtonDefaults.shapes(), Modifier.padding(top = 8.dp).heightIn(min = 48.dp)) {
                            Text(stringResource(if (blocked) R.string.place_settings else R.string.access_allow), style = type.titleSmall)
                        }
                    }
                }
            }
        }
        if (cutsBackground()) {
            Title(stringResource(R.string.access_honor_title))
            Text(stringResource(R.string.access_honor), Modifier.padding(horizontal = 24.dp, vertical = 8.dp), color = colors.onSurfaceVariant, style = type.bodyLarge)
            OutlinedButton({ context.show(context.appSettings()) }, ButtonDefaults.shapes(), Modifier.padding(horizontal = 24.dp).heightIn(min = 48.dp)) {
                Text(stringResource(R.string.access_honor_open), style = type.titleSmall)
            }
        }
    }
}
