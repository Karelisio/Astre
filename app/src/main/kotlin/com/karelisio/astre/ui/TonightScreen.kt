package com.karelisio.astre.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.karelisio.astre.R
import com.karelisio.astre.astro.Clouds
import com.karelisio.astre.astro.IssPass
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.ShowerPeak
import com.karelisio.astre.astro.SkyQuality
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.Tonight
import com.karelisio.astre.astro.heading
import com.karelisio.astre.astro.nextShowers
import com.karelisio.astre.astro.tonight
import com.karelisio.astre.sky.PortraitPainter
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.theme.LocalRedNight
import com.karelisio.astre.ui.theme.OverSkyTheme
import java.util.Random
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val HOUR = 3_600_000L

/** Au-delà, une prévision ne dit plus rien d'utile. */
internal const val STALE = 24 * HOUR

/** Les alertes, telles que réglées. `onPlace` : choisir un lieu, sans lequel aucune n'est posée ; null s'il l'est. */
internal class AlertChoice(val on: Boolean, val cloudLimit: Int, val onChange: (Boolean) -> Unit, val onLimit: (Int) -> Unit, val onPlace: (() -> Unit)? = null)

/** Le calcul de l'écran : la nuit, et les pluies d'étoiles filantes à venir. */
internal class TonightData(val tonight: Tonight, val showers: List<ShowerPeak>, val clouds: Clouds?, val cloudsAge: Long)

internal fun tonightData(state: SkyState, orbit: Orbit?): TonightData {
    val now = state.now
    val received = state.clouds?.takeIf { now - it.epochMillis < STALE }
    return TonightData(tonight(state.assets.catalog, state.place, now, orbit, received?.value), nextShowers(state.place, now, 4), received?.value, received?.let { now - it.epochMillis } ?: 0)
}

/** « Ce soir » : la nuit réelle, quelle que soit l'heure affichée par le ciel. `onVisit` y emmène le ciel : un astre et une heure. */
@Composable
internal fun TonightScreen(state: SkyState, alerts: AlertChoice, onVisit: (Target?, Long) -> Unit, onClose: () -> Unit, modifier: Modifier) {
    var data by remember { mutableStateOf<TonightData?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state.place, state.orbit, state.clouds, lifecycle) {
        // L'attente ne compte pas la veille du téléphone : tout est refait au retour.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val orbit = state.orbit
                data = withContext(Dispatchers.Default) { tonightData(state, orbit) }
                delay(5 * 60_000)
            }
        }
    }
    TonightPage(state, data, alerts, onVisit, onClose, modifier)
}

@Composable
internal fun TonightPage(state: SkyState, data: TonightData?, alerts: AlertChoice, onVisit: (Target?, Long) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val painter = rememberPortraitPainter(state)
    val surface = MaterialTheme.colorScheme.surface
    val view = LocalView.current
    fun visit(target: Target?, epochMillis: Long) {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onVisit(target, epochMillis)
    }
    Column(modifier.background(surface).verticalScroll(rememberScrollState())) {
        OverSkyTheme {
            Header(state, data, painter, onClose)
            if (data != null) {
                Frieze(state, data.tonight, data.clouds, painter, surface, ::visit)
            }
        }
        if (data != null) {
            Column(Modifier.widthIn(max = 640.dp).align(Alignment.CenterHorizontally).navigationBarsPadding().padding(bottom = 32.dp)) {
                if (data.clouds != null) WeatherCredit(data.cloudsAge)
                Station(state, data, alerts, ::visit)
                Meteors(state, data.showers, ::visit)
            }
        }
    }
}

/** La Lune de cette nuit en grand et, à côté, ce que vaut la nuit. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Header(state: SkyState, data: TonightData?, painter: PortraitPainter, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val night = nightColor()
    val red = LocalRedNight.current
    val overcast = data?.tonight?.outlook?.quality.let { it == SkyQuality.OVERCAST || it == SkyQuality.PARTLY }
    Box(Modifier.fillMaxWidth().background(night).clipToBounds()) {
        Box(Modifier.matchParentSize().wrapContentSize(Alignment.TopEnd, unbounded = true)) {
            Portrait(painter, state, Target.Body(SolarBody.MOON), Modifier.absoluteOffset(46.dp, 18.dp).size(300.dp).cascade(0, state.animate), alive = true)
        }
        if (overcast) Box(Modifier.matchParentSize().drawBehind { cloudBanks(if (red) Color(0xFF3A0000) else Color(0xFF76809C), night) })
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to night.copy(alpha = .8f), .5f to night.copy(alpha = .5f), .85f to night.copy(alpha = 0f))))
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(.6f to night.copy(alpha = 0f), 1f to night)))
        Column(Modifier.statusBarsPadding().padding(top = 12.dp)) {
            IconButton(onClose, IconButtonDefaults.shapes(), Modifier.padding(start = 12.dp).size(48.dp)) {
                Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.tonight_close), tint = colors.onSurface)
            }
            if (data == null) {
                Row(Modifier.padding(horizontal = 24.dp, vertical = 72.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                    if (state.animate) LoadingIndicator(Modifier.size(44.dp), color = colors.tertiary) else StarMark()
                    Text(stringResource(R.string.tonight_loading), style = type.titleLarge, color = colors.onSurface)
                }
            } else {
                val resources = LocalResources.current
                val tonight = data.tonight
                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp)) {
                    Text(tonight.dates(resources), Modifier.cascade(0, state.animate), style = type.titleSmall, color = colors.tertiary)
                    Text(
                        tonight.headline(resources, state.assets.catalog), Modifier.cascade(1, state.animate).padding(top = 6.dp).widthIn(max = 320.dp).semantics { heading() },
                        style = type.displaySmallEmphasized.copy(lineBreak = LineBreak.Heading), color = colors.onSurface,
                    )
                    Text(
                        tonight.details(resources), Modifier.cascade(2, state.animate).padding(top = 12.dp).widthIn(max = 300.dp),
                        style = type.bodyLarge.copy(lineBreak = LineBreak.Heading), color = colors.onSurface.copy(alpha = .82f),
                    )
                }
            }
        }
    }
}

/** Des bancs de nuages devant la Lune. */
private fun DrawScope.cloudBanks(light: Color, dark: Color) {
    val random = Random(5)
    for (layer in 0..2) {
        val base = size.width * (.30f + .22f * layer)
        repeat(9) { i ->
            val radius = size.width * (.13f + .10f * random.nextFloat())
            val at = Offset(size.width * (.30f + .1f * i), base + radius * .5f * random.nextFloat())
            val tone = lerp(light, dark, .30f + .18f * layer)
            drawCircle(Brush.radialGradient(0f to tone.copy(alpha = .62f), .55f to tone.copy(alpha = .34f), 1f to tone.copy(alpha = 0f), center = at, radius = radius), radius, at)
        }
    }
}

/** D'où vient le voile de nuages. Licence CC BY 4.0 : le lien reste à côté des données. */
@Composable
private fun WeatherCredit(age: Long) {
    val colors = MaterialTheme.colorScheme
    val credit = stringResource(R.string.weather_credit)
    val old = stringResource(R.string.weather_age, (age / HOUR).toInt())
    Text(
        buildAnnotatedString {
            withLink(LinkAnnotation.Url("https://open-meteo.com/", TextLinkStyles(SpanStyle(color = colors.primary, textDecoration = TextDecoration.Underline)))) { append(credit) }
            if (age > 3 * HOUR) append(". $old")
        },
        Modifier.padding(horizontal = 24.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant,
    )
}

@Composable
private fun Title(text: String, top: Int = 28) {
    Text(
        text, Modifier.padding(start = 24.dp, end = 24.dp, top = top.dp).semantics { heading() },
        style = MaterialTheme.typography.headlineMedium.copy(lineBreak = LineBreak.Heading), color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun Remark(text: String) {
    Text(
        text, Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp), style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Paragraph),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** L'ISS des dix prochains jours et ses alertes, ou pourquoi on n'en sait rien. */
@Composable
private fun Station(state: SkyState, data: TonightData, alerts: AlertChoice, onVisit: (Target?, Long) -> Unit) {
    val passes = data.tonight.passes
    val orbit = state.orbit
    val now = data.tonight.now
    val age = orbit?.let { now - it.epoch.toEpochMilli() } ?: 0
    val days = (age / (24 * HOUR)).toInt()
    when {
        orbit == null -> {
            Title(stringResource(R.string.iss_offline_title))
            Remark(stringResource(R.string.iss_unknown))
        }
        !orbit.covers(now) -> {
            Title(stringResource(R.string.iss_old_title))
            Remark(stringResource(R.string.iss_too_old, days))
        }
        else -> {
            Title(
                when {
                    !data.tonight.reached -> stringResource(R.string.iss_low)
                    passes.isEmpty() -> stringResource(R.string.iss_count_none, within(data.tonight.days))
                    passes.size == 1 -> stringResource(R.string.iss_count_one, within(data.tonight.days))
                    else -> stringResource(R.string.iss_count, passes.size, within(data.tonight.days))
                },
            )
            if (passes.isEmpty() && data.tonight.reached) Remark(stringResource(R.string.iss_none))
            if (age > Orbit.FRESH) Remark(stringResource(R.string.iss_old, days))
        }
    }
    Alerts(alerts)
    var all by rememberSaveable { mutableStateOf(false) }
    for (pass in passes.take(if (all) passes.size else FEW)) PassRow(pass, now, data.clouds) { onVisit(Target.Iss, pass.sight!!.start.epochMillis) }
    if (!all && passes.size > FEW) {
        val view = LocalView.current
        TextButton(
            {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                all = true
            },
            Modifier.padding(start = 12.dp).heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.iss_more, passes.size - FEW)) }
    }
}

private const val FEW = 4

@Composable
private fun PassRow(pass: IssPass, now: Long, clouds: Clouds?, onClick: () -> Unit) {
    val sight = pass.sight ?: return
    val cover = clouds?.at(sight.top.epochMillis)
    val path = stringResource(R.string.iss_pass, durationText(sight.duration), sight.top.altitude.roundToInt(), heading(sight.top.azimuth))
    PageRow(
        whenText(sight.start.epochMillis, now).replaceFirstChar(Char::uppercase),
        when {
            cover == null -> path
            cover <= 25 -> stringResource(R.string.iss_pass_clear, path)
            else -> stringResource(R.string.iss_pass_cloudy, path, cover)
        },
        onClick,
    ) {
        OverSkyTheme { PassDome(pass, Modifier.clip(RoundedCornerShape(16.dp)).background(portholeColor()).size(88.dp, 56.dp).padding(horizontal = 6.dp, vertical = 5.dp)) }
    }
}

@Composable
private fun portholeColor() = if (LocalRedNight.current) Color(0xFF140000) else Color(0xFF111832)

/** Une image, un titre, un détail : toucher y emmène le ciel. */
@Composable
private fun PageRow(title: String, detail: String, onClick: (() -> Unit)?, art: @Composable () -> Unit) {
    val action = stringResource(R.string.tonight_see)
    Row(
        Modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(onClickLabel = action, role = Role.Button, onClick = onClick))
            .heightIn(min = 72.dp).padding(horizontal = 24.dp, vertical = 8.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        art()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** L'interrupteur des alertes et son seuil de nuages. L'autorisation de notifier est demandée quand on l'allume. */
@Composable
private fun Alerts(choice: AlertChoice) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    var refused by remember { mutableStateOf(false) }
    var silent by remember { mutableStateOf(false) }
    var exact by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        // Tout se change dans les réglages du téléphone, à tout moment.
        silent = !context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        exact = context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        refused = refused && silent
        onPauseOrDispose {}
    }
    val permission = rememberLauncherForActivityResult(RequestPermission()) {
        refused = !it
        silent = !it
        if (it) choice.onChange(true)
    }
    fun change(on: Boolean) {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        if (!on || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) choice.onChange(on)
        else permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    Column(Modifier.padding(top = 12.dp, bottom = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().toggleable(choice.on, role = Role.Switch, onValueChange = ::change).heightIn(min = 64.dp).padding(horizontal = 24.dp),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.alerts_title), Modifier.weight(1f), style = type.titleLarge, color = colors.onSurface)
            Switch(choice.on, null)
        }
        if (refused || choice.on && silent) Notice(R.string.alerts_blocked, R.string.place_settings) {
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }
        if (choice.on && choice.onPlace != null) Notice(R.string.alerts_placeless, R.string.alerts_place, choice.onPlace)
        AnimatedVisibility(choice.on) {
            Column {
                val slider = remember(choice.cloudLimit) { SliderState(choice.cloudLimit.toFloat(), 9, 0f..100f) }
                val limit = slider.value.roundToInt()
                val words = if (limit >= 100) stringResource(R.string.alerts_limit_none) else stringResource(R.string.alerts_limit, limit)
                Text(words, Modifier.padding(horizontal = 24.dp), style = type.bodyLarge, color = colors.onSurfaceVariant)
                Slider(
                    slider,
                    {
                        if (it != slider.value) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        slider.value = it
                    },
                    Modifier.padding(horizontal = 24.dp).semantics { contentDescription = words },
                    onValueChangeFinished = { choice.onLimit(slider.value.roundToInt()) },
                )
                if (!exact) Notice(R.string.alerts_inexact, R.string.alerts_exact) {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", context.packageName, null)))
                }
            }
        }
    }
}

@Composable
private fun Notice(text: Int, action: Int, onClick: () -> Unit) {
    Text(stringResource(text), Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    TextButton(onClick, Modifier.padding(start = 12.dp).heightIn(min = 48.dp)) { Text(stringResource(action)) }
}

/** Les prochaines pluies d'étoiles filantes. */
@Composable
private fun Meteors(state: SkyState, showers: List<ShowerPeak>, onVisit: (Target?, Long) -> Unit) {
    val resources = LocalResources.current
    Title(stringResource(R.string.meteors_title))
    Spacer(Modifier.size(8.dp))
    for (peak in showers) {
        val best = peak.best
        val dates = nightDates(resources, (best ?: peak.epochMillis) - 9 * HOUR)
        PageRow(
            peak.shower.label,
            dates + ". " + if (best == null) stringResource(R.string.meteors_none) + "." else stringResource(R.string.meteors_rate, roundRate(peak.hourly), halfHour(best)) + ". " + peak.moon.words(resources),
            if (best == null) null else ({ onVisit(peak.shower.home(state.assets.catalog), best) }),
        ) { MeteorArt(Modifier.size(56.dp)) }
    }
}
