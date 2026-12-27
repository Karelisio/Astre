package com.karelisio.astre.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.karelisio.astre.R
import com.karelisio.astre.data.Settings
import com.karelisio.astre.ui.theme.LocalRedNight
import com.karelisio.astre.ui.theme.OverSkyTheme
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** L'accueil : ce qu'est Astre, puis une page par autorisation. Tout peut être passé. */
@Composable
internal fun WelcomeScreen(settings: Settings, save: Save, animate: Boolean, onDone: () -> Unit) {
    var choosingPlace by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current
    val locator = rememberLocator { save { setSpot(it) } }
    val accesses = rememberAccesses {
        view.feel(HapticFeedbackConstants.CONFIRM)
        if (it == Access.NOTIFICATIONS) save { setAlerts(true) }
        if (it == Access.PLACE) locator.search()
    }
    // Déjà vu, l'accueil rouvert depuis les réglages se referme sur le ciel, pas sur l'écran du téléphone.
    BackHandler(settings.welcomed) { onDone() }
    WelcomePages(
        rememberPagerState { WELCOME_PAGES }, accesses, settings.spot?.name, locator.state, animate,
        // Autorisée mais introuvable la première fois : on recherche.
        onAsk = { if (it == Access.PLACE && it in accesses.granted) locator.search() else accesses.ask(it) },
        onPlace = { choosingPlace = true },
        // Vu jusqu'au bout, même si l'appli est quittée sans toucher le dernier bouton.
        onLast = { save { setWelcomed() } },
        onDone = {
            save { setWelcomed() }
            onDone()
        },
    )
    if (choosingPlace) PlaceSheet(settings.spot, onSpot = {
        locator.cancel()
        save { setSpot(it) }
    }, onDismiss = { choosingPlace = false }, search = true)
}

internal val WELCOME_PAGES = 1 + Access.entries.size

/** `spot` : le lieu choisi, null s'il manque. */
@Composable
internal fun WelcomePages(
    pager: PagerState, accesses: Accesses, spot: String?, locating: Locating, animate: Boolean, onAsk: (Access) -> Unit, onPlace: () -> Unit, onLast: () -> Unit, onDone: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    suspend fun goTo(page: Int) = if (animate) pager.animateScrollToPage(page, animationSpec = tween(620)) else pager.scrollToPage(page)
    fun next() {
        view.feel(HapticFeedbackConstants.CONTEXT_CLICK)
        if (pager.currentPage == WELCOME_PAGES - 1) onDone() else scope.launch { goTo(pager.currentPage + 1) }
    }
    LaunchedEffect(pager.settledPage) { if (pager.settledPage == WELCOME_PAGES - 1) onLast() }
    PredictiveBackHandler(pager.currentPage > 0) { events ->
        val page = pager.currentPage
        try {
            events.collect { pager.scrollToPage(page, -.35f * it.progress) }
            goTo(page - 1)
        } catch (e: CancellationException) {
            scope.launch { goTo(page) }
            throw e
        }
    }
    // Le ciel se peuple une fois, à l'ouverture.
    val rise = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(4200, easing = LinearOutSlowInEasing)) }
    OverSkyTheme {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > maxHeight
            // Une étoile sur une lettre passe pour un accent : aucune à partir du haut des textes.
            val tops = remember { mutableStateMapOf<Int, Float>() }
            val top by animateFloatAsState((tops[pager.currentPage] ?: (constraints.maxHeight * .5f)) / constraints.maxHeight, snap<Float>().takeUnless { animate } ?: MaterialTheme.motionScheme.defaultEffectsSpec())
            fun Modifier.reported(page: Int) = onGloballyPositioned { if (it.isAttached) tops[page] = it.positionInRoot().y }
            NightDrift({ pager.currentPage + pager.currentPageOffsetFraction }, { rise.value }, { top })
            Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                DipperProgress(pager, Modifier.padding(top = 12.dp).size(108.dp, 56.dp))
                HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1) { page ->
                    val access = Access.entries.getOrNull(page - 1)
                    // Chaque plan glisse à sa vitesse : l'image traîne, le titre devance.
                    fun Modifier.drift(speed: Float) = graphicsLayer {
                        val away = pager.currentPage - page + pager.currentPageOffsetFraction
                        translationX = if (animate) away * size.width * speed else 0f
                        alpha = if (animate) 1 - abs(away).coerceAtMost(1f) * .6f else 1f
                    }
                    val art: @Composable (Modifier) -> Unit = {
                        Box(it.drift(.45f)) {
                            if (access == null) FillingSky({ rise.value }, Modifier.fillMaxSize())
                            else {
                                val settled = isSettled(access, accesses, spot)
                                AccessArt(access, settled, animate && pager.settledPage == page, Modifier.fillMaxSize())
                                GrantedMark(settled, animate, Modifier.align(Alignment.BottomEnd).size(68.dp))
                            }
                        }
                    }
                    if (wide) Row(Modifier.fillMaxSize().padding(horizontal = 32.dp), Arrangement.spacedBy(32.dp), Alignment.CenterVertically) {
                        art(Modifier.size(this@BoxWithConstraints.maxHeight * .46f))
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { Words(access, accesses, spot, locating, TextAlign.Start, Modifier.drift(-.12f)) }
                    } else {
                        val scroll = rememberScrollState()
                        // Sur un petit écran en grande police, l'image cède sa place aux mots.
                        val room = (this@BoxWithConstraints.maxHeight - 430.dp * LocalDensity.current.fontScale).coerceAtLeast(80.dp)
                        Column(
                            Modifier.fillMaxSize().moreBelow(scroll).verticalScroll(scroll).padding(horizontal = 28.dp), Arrangement.Center, Alignment.CenterHorizontally,
                        ) {
                            art(Modifier.padding(vertical = if (room < 130.dp) 10.dp else 20.dp).size(minOf(this@BoxWithConstraints.maxWidth * .74f, this@BoxWithConstraints.maxHeight * .36f, room)))
                            Words(access, accesses, spot, locating, TextAlign.Center, Modifier.reported(page).drift(-.12f))
                        }
                    }
                }
                Actions(pager.targetPage, accesses, spot, locating, wide, onAsk, onPlace, ::next, onDone)
            }
        }
    }
}

/** S'il reste du texte plus bas, il s'estompe avant les boutons : on devine qu'il défile. */
private fun Modifier.moreBelow(scroll: ScrollState) = graphicsLayer { compositingStrategy = if (scroll.canScrollForward) CompositingStrategy.Offscreen else CompositingStrategy.Auto }.drawWithContent {
    drawContent()
    if (scroll.canScrollForward) drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - 44.dp.toPx(), size.height), blendMode = BlendMode.DstIn)
}

/** Pour le lieu, une ville choisie vaut une autorisation. */
private fun isSettled(access: Access, accesses: Accesses, spot: String?) = if (access == Access.PLACE) spot != null else access in accesses.granted

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Words(access: Access?, accesses: Accesses, spot: String?, locating: Locating, align: TextAlign, modifier: Modifier) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Column(modifier.widthIn(max = 480.dp).padding(bottom = 16.dp), Arrangement.spacedBy(12.dp), if (align == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start) {
        Text(
            stringResource(access?.title ?: R.string.welcome_title), Modifier.semantics { heading() },
            color = colors.onSurface, style = type.displaySmallEmphasized.copy(lineBreak = LineBreak.Heading), textAlign = align,
        )
        Text(stringResource(access?.text ?: R.string.welcome_text), color = colors.onSurface.copy(alpha = .84f), style = type.bodyLarge.copy(lineBreak = LineBreak.Heading), textAlign = align)
        val note = when {
            access == null -> stringResource(R.string.welcome_note)
            access == Access.PLACE && locating == Locating.FAILED -> stringResource(R.string.place_failed)
            access == Access.PLACE && spot != null -> stringResource(R.string.welcome_place, spot)
            access in accesses.blocked && access !in accesses.granted -> stringResource(R.string.access_blocked)
            access == Access.BATTERY && cutsBackground() -> stringResource(R.string.access_honor)
            else -> null
        }
        AnimatedVisibility(note != null) {
            // Garde le texte pendant qu'il s'efface.
            val shown = remember { mutableStateOf("") }.apply { if (note != null) value = note }
            Text(shown.value, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = colors.tertiary, style = type.titleSmall.copy(lineBreak = LineBreak.Heading), textAlign = align)
        }
    }
}

/** Les boutons du bas : ce que la page propose, et de quoi passer. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Actions(page: Int, accesses: Accesses, spot: String?, locating: Locating, wide: Boolean, onAsk: (Access) -> Unit, onPlace: () -> Unit, onNext: () -> Unit, onDone: () -> Unit) {
    val access = Access.entries.getOrNull(page - 1)
    val settled = access == null || isSettled(access, accesses, spot)
    AnimatedContent(Triple(access, settled, access in accesses.blocked), Modifier.padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 12.dp), { fadeIn() togetherWith fadeOut() }, Alignment.BottomCenter) { (access, settled, blocked) ->
        val main: @Composable (Modifier) -> Unit = {
            Button(
                { if (settled) onNext() else if (access != Access.PLACE || locating != Locating.SEARCHING) onAsk(access!!) }, ButtonDefaults.shapes(), it.heightIn(min = 56.dp),
            ) {
                Text(
                    stringResource(
                        when {
                            access == null -> R.string.welcome_start
                            settled && access == Access.entries.last() -> R.string.welcome_open
                            settled -> R.string.welcome_next
                            access == Access.PLACE && locating == Locating.SEARCHING -> R.string.place_searching
                            blocked -> R.string.place_settings
                            access == Access.PLACE -> R.string.place_mine
                            else -> R.string.access_allow
                        },
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        val others: @Composable (Modifier) -> Unit = {
            if (access == Access.PLACE && !settled) OutlinedButton(onPlace, ButtonDefaults.shapes(), it.heightIn(min = 56.dp)) {
                Text(stringResource(R.string.place_choose), style = MaterialTheme.typography.titleMedium)
            }
            // Accordée, il n'y a plus rien à passer : sa place reste, pour que le bouton principal ne bouge pas.
            if (settled && access != null) Spacer(it.height(48.dp)) else TextButton(if (access == null) onDone else onNext, ButtonDefaults.shapes(), it.heightIn(min = 48.dp)) {
                Text(stringResource(if (access == null) R.string.welcome_skip_all else R.string.welcome_skip), style = MaterialTheme.typography.titleMedium)
            }
        }
        if (wide) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            main(Modifier.weight(1f))
            others(Modifier.weight(1f))
        } else Column(Modifier.widthIn(max = 480.dp).fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            main(Modifier.fillMaxWidth())
            others(Modifier.fillMaxWidth())
        }
    }
}

/**
 * La Grande Ourse, de la queue au chaudron (Alkaid, Mizar, Alioth, Megrez, Phecda, Merak, Dubhe), puis la Polaire : leur vraie place dans
 * le ciel, en projection stéréographique, tournée pour tenir dans un carré de côté 1. Un test la compare au catalogue.
 */
internal val Dipper = listOf(0f to .750f, .200f to .721f, .314f to .786f, .461f to .854f, .492f to .986f, .730f to .993f, .766f to .835f, 1f to 0f).map { (x, y) -> Offset(x, y) }

/** Sept pages, sept étoiles : la Grande Ourse s'allume en avançant. */
@Composable
private fun DipperProgress(pager: PagerState, modifier: Modifier) {
    val words = stringResource(R.string.welcome_progress, pager.currentPage + 1, WELCOME_PAGES)
    val lit = MaterialTheme.colorScheme.tertiary
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = .38f)
    Canvas(modifier.semantics { contentDescription = words }) {
        val at = pager.currentPage + pager.currentPageOffsetFraction
        val scale = (size.width - 24.dp.toPx()) / Dipper[6].x
        val stars = Dipper.take(7).map { Offset(12.dp.toPx() + it.x * scale, size.height / 2 + (it.y - .857f) * scale) }
        // Le chaudron se referme avec la dernière étoile.
        drawLine(dim, stars[6], stars[3], 1.dp.toPx())
        if (at > 5) drawLine(lit, stars[6], stars[6] + (stars[3] - stars[6]) * (at - 5), 1.8.dp.toPx(), StrokeCap.Round)
        for (i in 1 until stars.size) {
            drawLine(dim, stars[i - 1], stars[i], 1.dp.toPx())
            val part = (at - i + 1).coerceIn(0f, 1f)
            if (part > 0) drawLine(lit, stars[i - 1], stars[i - 1] + (stars[i] - stars[i - 1]) * part, 1.8.dp.toPx(), StrokeCap.Round)
        }
        for ((i, star) in stars.withIndex()) {
            val here = (1 - abs(at - i)).coerceIn(0f, 1f)
            val on = (at - i + 1).coerceIn(0f, 1f)
            if (here > 0) drawCircle(Brush.radialGradient(listOf(lit.copy(alpha = .5f * here), lit.copy(alpha = 0f)), star, 13.dp.toPx()), 13.dp.toPx(), star)
            drawPath(sparkle(star, (4.5f + 6 * here).dp.toPx()), lerp(dim.copy(alpha = 1f).let { Color(it.red * .5f, it.green * .5f, it.blue * .5f) }, lit, on))
        }
    }
}

/** Le ciel derrière les pages : trois profondeurs d'étoiles, qui glissent d'autant moins qu'elles sont loin. */
@Composable
private fun NightDrift(position: () -> Float, risen: () -> Float, words: () -> Float) {
    val red = LocalRedNight.current
    val stars = remember { Random(11).run { List(190) { floatArrayOf(nextFloat(), nextFloat(), nextFloat(), nextFloat()) } } }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            if (red) Brush.verticalGradient(listOf(Color.Black, Color(0xFF0C0000), Color(0xFF240000)))
            else Brush.verticalGradient(0f to Color(0xFF060A1A), .55f to Color(0xFF121B45), 1f to Color(0xFF2C3270)),
        )
        val shown = risen()
        val wide = size.width > size.height
        for ((x, y, late, bright) in stars) {
            val depth = .25f + .75f * bright
            val at = (x - position() * .16f * depth).mod(1f)
            val calm = 1 - (if (wide) minOf((at - .2f) / .1f, (y - .18f) / .1f) else (y - words() + .06f) / .05f).coerceIn(0f, 1f)
            twinkle(red, Offset(at * size.width, y * size.height), (.5f + 1.3f * bright * bright).dp.toPx(), appearing(shown, late) * (.25f + .6f * bright) * calm)
        }
    }
}

private fun appearing(shown: Float, late: Float) = ((shown * 1.25f - late) / .25f).coerceIn(0f, 1f)

private fun DrawScope.twinkle(red: Boolean, at: Offset, radius: Float, alpha: Float) {
    if (alpha > 0) drawCircle(if (red) Color.Red else Color(0xFFF2F4FF), radius, at, alpha)
}

/** Le ciel se peuple, puis la Grande Ourse montre l'étoile Polaire. */
@Composable
private fun FillingSky(risen: () -> Float, modifier: Modifier) {
    val red = LocalRedNight.current
    val stars = remember { Random(4).run { List(150) { floatArrayOf(nextFloat(), nextFloat(), nextFloat(), nextFloat()) } } }
    val gold = MaterialTheme.colorScheme.tertiary
    Canvas(modifier) {
        val s = size.width
        val shown = risen()
        for ((x, y, late, bright) in stars) twinkle(red, Offset((-.2f + 1.4f * x) * s, (-.1f + 1.1f * y) * s), (.5f + 1.5f * bright * bright).dp.toPx(), appearing(shown, late))
        val line = if (red) Color(0xFFB00000) else Color(0xFFA9BCF5)
        val sky = Dipper.map { Offset(.92f * it.x * s, (.06f + .92f * it.y) * s) }
        val pole = sky[7]
        val dipper = sky.take(7)
        val order = listOf(0, 1, 2, 3, 4, 5, 6, 3)
        val drawn = (shown * 1.9f - .55f).coerceIn(0f, 1f) * (order.size - 1)
        for (i in 1 until order.size) {
            val part = (drawn - i + 1).coerceIn(0f, 1f)
            val from = dipper[order[i - 1]]
            if (part > 0) drawLine(line.copy(alpha = .8f), from, from + (dipper[order[i]] - from) * part, 1.6.dp.toPx(), StrokeCap.Round)
        }
        for ((i, star) in dipper.withIndex()) {
            val on = appearing(shown, .1f * i)
            halo(if (red) Color.Red else Color(0xFFDDE4FF), star, 15.dp.toPx(), .45f * on)
            twinkle(red, star, (if (i == 3) 2.6f else 3.8f).dp.toPx() * on, on)
        }
        // Du bord du chaudron, tout droit, cinq fois plus loin : la Polaire. Le trait part de Merak et passe par Dubhe.
        val toPole = (shown * 2.6f - 1.6f).coerceIn(0f, 1f)
        val from = dipper[6]
        for (i in 0 until (25 * toPole).toInt()) drawLine(gold.copy(alpha = .75f), from + (pole - from) * ((i + .25f) / 25), from + (pole - from) * ((i + .7f) / 25), 1.4.dp.toPx(), StrokeCap.Round)
        // Un repère à chaque longueur : on les compte jusqu'à cinq.
        for (i in 1..4) if (toPole > i / 5f) drawCircle(gold, 2.6.dp.toPx(), from + (pole - from) * (i / 5f))
        val glow = ((toPole - .7f) / .3f).coerceIn(0f, 1f)
        halo(gold, pole, .22f * s * glow.coerceAtLeast(.01f), .55f * glow)
        drawPath(sparkle(pole, .105f * s * glow), if (red) Color.Red else Color(0xFFFFF0C2))
    }
}

private fun DrawScope.halo(color: Color, at: Offset, radius: Float, alpha: Float) =
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)), at, radius), radius, at)
