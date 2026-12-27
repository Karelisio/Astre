package com.karelisio.astre.ui

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.hardware.camera2.CameraCharacteristics
import android.util.Size
import android.view.Surface
import androidx.camera.camera2.interop.cameraCharacteristics
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.viewfinder.core.ImplementationMode
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.karelisio.astre.R
import com.karelisio.astre.sky.Immersion
import com.karelisio.astre.sky.Lens
import com.karelisio.astre.ui.theme.LocalRedNight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Ce qui empêche la vue caméra : refus, refus définitif, pas d'appareil photo, ou appareil pris ou en panne. */
internal enum class CameraTrouble { REFUSED, BLOCKED, MISSING, BUSY }

/** La vue caméra, telle que l'habillage la voit. `hint` : expliquer le recalage, jusqu'à `onAligned` ; `image` : l'aperçu, qui remplit l'écran. */
internal class CameraChoice(val on: Boolean, val hint: Boolean = false, val onChange: (Boolean) -> Unit = {}, val onAligned: () -> Unit = {}, val image: @Composable () -> Unit = {})

/**
 * L'image de l'appareil photo, plein écran : aperçu seul, rien n'est enregistré. Quand elle arrive, `immersion` reçoit son objectif ;
 * elle le perd dès que `on` devient faux, et l'image s'efface avec elle. L'appareil photo est rendu dès que ceci quitte l'écran ou que
 * l'appli passe en arrière-plan.
 */
@Composable
internal fun CameraImage(on: Boolean, immersion: Immersion, onTrouble: (CameraTrouble) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    val report by rememberUpdatedState(onTrouble)
    var request by remember { mutableStateOf<SurfaceRequest?>(null) }
    var lens by remember { mutableStateOf<Lens?>(null) }
    var streaming by remember { mutableStateOf(false) }
    LaunchedEffect(on, streaming, lens) { immersion.lens = lens.takeIf { on && streaming } }
    LaunchedEffect(owner) {
        val provider = try {
            ProcessCameraProvider.awaitInstance(context).also { if (!it.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) return@LaunchedEffect report(CameraTrouble.MISSING) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return@LaunchedEffect report(CameraTrouble.BUSY)
        }
        // 16:9 garde toute la largeur du capteur, comme 4:3, avec plus de détail sur un écran allongé.
        val preview = Preview.Builder().setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY).build())
            .setTargetRotation(view.display?.rotation ?: Surface.ROTATION_0).build()
        var stop = {}
        try {
            val about = provider.getCameraInfo(CameraSelector.DEFAULT_BACK_CAMERA)
            preview.setSurfaceProvider {
                lens = lensOf(about, it.resolution)
                if (lens == null) report(CameraTrouble.BUSY)
                request = it
            }
            val camera = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
            var patience: Job? = null
            val watch = Observer<CameraState> {
                // Rouvert au retour dans l'appli, l'appareil a oublié son grossissement.
                if (it.type == CameraState.Type.OPEN) camera.cameraControl.setZoomRatio(immersion.zoom)
                if (it.error == null) {
                    patience?.cancel()
                    patience = null
                } else if (it.type != CameraState.Type.OPENING) report(CameraTrouble.BUSY)
                else if (patience == null) patience = launch {
                    // CameraX réessaie de lui-même.
                    delay(3000)
                    report(CameraTrouble.BUSY)
                }
            }
            camera.cameraInfo.cameraState.observe(owner, watch)
            stop = { camera.cameraInfo.cameraState.removeObserver(watch) }
            launch { snapshotFlow { immersion.zoom }.collect { camera.cameraControl.setZoomRatio(it) } }
            // Le système ne prévient pas d'un demi-tour de l'écran.
            val onFrame = { _: Long ->
                val rotation = view.display?.rotation ?: Surface.ROTATION_0
                if (preview.targetRotation != rotation) preview.targetRotation = rotation
                lens?.turned = camera.cameraInfo.getSensorRotationDegrees(rotation) % 180 != 0
            }
            while (true) withFrameNanos(onFrame)
        } catch (_: IllegalArgumentException) {
            report(CameraTrouble.BUSY)
        } finally {
            stop()
            provider.unbind(preview)
            immersion.lens = null
        }
    }
    // Dans une vue du même plan que le reste (EMBEDDED) : seule façon de la fondre et de la rougir.
    request?.let { CameraXViewfinder(it, Modifier.fillMaxSize(), ImplementationMode.EMBEDDED, onStreamStateChanged = { state -> streaming = state == Preview.STREAM_STATE_STREAMING }) }
}

private fun lensOf(info: CameraInfo, image: Size): Lens? {
    val about = info.cameraCharacteristics
    // Le premier objectif est celui du grossissement 1 ; les autres en découlent.
    val focal = about.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: return null
    val sensor = about.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) ?: return null
    val pixels = about.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE) ?: return null
    val active = about.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) ?: return null
    val zooms = info.zoomState.value?.let { it.minZoomRatio..it.maxZoomRatio } ?: 1f..1f
    return Lens(focal, sensor.width, pixels.width, active.width(), active.height(), image.width, image.height, zooms)
}

/** L'image et son voile, qui rend lisible ce qu'on pose dessus. En nuit rouge, sa seule lumière en rouge sombre. */
@Composable
internal fun CameraLayer(immersion: Immersion, image: @Composable () -> Unit) {
    val red = LocalRedNight.current
    val effect = remember(red) { if (red) DarkRed.asComposeRenderEffect() else null }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = immersion.amount }.drawWithCache {
            val shade = if (red) Color.Black else Color(0xFF050918)
            val veil = Brush.verticalGradient(0f to shade.copy(alpha = .62f), .24f to shade.copy(alpha = .30f), .55f to shade.copy(alpha = .22f), 1f to shade.copy(alpha = .42f))
            onDrawWithContent {
                drawContent()
                drawRect(veil)
            }
        },
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { renderEffect = effect }) { image() }
    }
}

private val DarkRed by lazy {
    RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix(floatArrayOf(.24f, .26f, .08f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 1f, 0f))))
}

/** La première fois : un doigt amène l'étoile dessinée sur la vraie. */
@Composable
internal fun AlignHint(animate: Boolean, onHide: () -> Unit, modifier: Modifier = Modifier) {
    val slide = if (animate) rememberInfiniteTransition().animateFloat(-.15f, 1.35f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Restart)) else null
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier.widthIn(max = 480.dp).clickable(onClickLabel = stringResource(R.string.camera_hint_hide), onClick = onHide).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.extraLarge, color = colors.surfaceContainerHigh.copy(alpha = .94f),
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
            Canvas(Modifier.size(84.dp, 72.dp)) {
                val t = (slide?.value ?: .55f).coerceIn(0f, 1f)
                val real = Offset(size.width * .72f, size.height * .32f)
                val at = Offset(size.width * (.2f + .52f * t), size.height * (.62f - .3f * t))
                // La vraie étoile, floue comme sur une image.
                drawCircle(Brush.radialGradient(listOf(colors.onSurface, colors.onSurface.copy(alpha = .35f), Color.Transparent), real, 11.dp.toPx()), 11.dp.toPx(), real)
                drawLine(colors.outline, Offset(size.width * .2f, size.height * .62f), at, 1.5.dp.toPx(), StrokeCap.Round)
                drawPath(sparkle(at, 13.dp.toPx()), colors.tertiary)
                // Le doigt, qui se perd vers la main.
                val width = 23.dp.toPx()
                val length = 50.dp.toPx()
                val top = at.y + 7.dp.toPx()
                rotate(-32f, at) {
                    val finger = Path().apply {
                        moveTo(at.x - width * .56f, top + length)
                        cubicTo(at.x - width * .46f, top + length * .6f, at.x - width / 2, top + width * .7f, at.x - width / 2, top + width / 2)
                        arcTo(Rect(Offset(at.x, top + width / 2), width / 2), 180f, 180f, false)
                        cubicTo(at.x + width / 2, top + width * .7f, at.x + width * .46f, top + length * .6f, at.x + width * .56f, top + length)
                    }
                    fun fading(color: Color) = Brush.verticalGradient(0f to color, .55f to color, 1f to color.copy(alpha = 0f), startY = top, endY = top + length)
                    drawPath(finger, fading(colors.primaryContainer))
                    drawPath(finger, fading(colors.primary), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                    drawRoundRect(colors.primary, Offset(at.x - width * .25f, top + width * .2f), ComposeSize(width * .5f, width * .56f), CornerRadius(width * .22f), alpha = .55f)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.camera_hint), style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                Text(stringResource(R.string.camera_hint_text), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

/** Pourquoi la vue caméra ne s'ouvre pas, et quoi faire. `onAction` : autoriser, ouvrir les réglages ou réessayer. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CameraPanel(trouble: CameraTrouble, animate: Boolean, onAction: () -> Unit, onBack: () -> Unit) {
    val type = MaterialTheme.typography
    val (title, text, action) = when (trouble) {
        CameraTrouble.REFUSED -> Triple(R.string.camera_refused_title, R.string.camera_refused_text, R.string.camera_allow)
        CameraTrouble.BLOCKED -> Triple(R.string.camera_refused_title, R.string.camera_blocked_text, R.string.place_settings)
        CameraTrouble.MISSING -> Triple(R.string.camera_missing_title, R.string.camera_missing_text, 0)
        CameraTrouble.BUSY -> Triple(R.string.camera_busy_title, R.string.camera_busy_text, R.string.camera_retry)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        ShutArt(animate, Modifier.padding(bottom = 8.dp).size(232.dp))
        Text(stringResource(title), Modifier.semantics { heading() }, style = type.headlineMedium, textAlign = TextAlign.Center)
        Text(stringResource(text), Modifier.padding(bottom = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = type.bodyLarge, textAlign = TextAlign.Center)
        if (action != 0) Button(onAction, ButtonDefaults.shapes(), Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(action), style = type.titleMedium) }
        OutlinedButton(onBack, ButtonDefaults.shapes(), Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.camera_back), style = type.titleMedium) }
    }
}

/** Un téléphone tendu vers la Grande Ourse : dans son cadre, l'obturateur reste presque fermé et cache la moitié du dessin. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShutArt(animate: Boolean, modifier: Modifier) {
    val red = LocalRedNight.current
    val breath = if (animate) rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(2300, easing = FastOutSlowInEasing), RepeatMode.Reverse)) else null
    val stars = remember { nightStars() }
    Canvas(modifier.clip(MaterialShapes.Cookie12Sided.toShape())) { shutPhone(red, breath?.value ?: .5f, 0f, stars) }
}

/** `breath` : l'obturateur respire, de 0 à 1 ; `open` : il s'ouvre en grand. */
internal fun DrawScope.shutPhone(red: Boolean, breath: Float, open: Float, stars: List<Triple<Offset, Float, Float>>) {
    fun tint(color: Long, redLevel: Float) = if (red) Color(redLevel, 0f, 0f) else Color(color)
    val s = size.width
    nightLand(red, stars)
    val gold = tint(0xFFF5BE4F, 1f)
    val figure = listOf(.12f to .40f, .25f to .30f, .50f to .36f, .80f to .27f, .90f to .43f).map { (x, y) -> Offset(s * x, s * y) }
    for (i in 1 until figure.size) drawLine(tint(0xFFB9C3FE, .7f).copy(alpha = .75f), figure[i - 1], figure[i], s * .007f, StrokeCap.Round)
    for (star in figure) drawPath(sparkle(star, s * .036f), tint(0xFFFFF0C2, 1f))
    rotate(8f, center) {
        val frame = RoundRect(Rect(Offset(s * .34f, s * .17f), Offset(s * .72f, s * .87f)), CornerRadius(s * .06f))
        val phone = Path().apply { addRoundRect(frame) }
        drawPath(phone, tint(0xFF0B1024, 0f))
        clipPath(phone) { shutter(Offset(frame.left + frame.width / 2, frame.top + frame.height / 2), s * .5f, s * (.055f + .03f * breath + .16f * open), ::tint, gold) }
        drawPath(phone, Brush.verticalGradient(listOf(tint(0xFFFFF0C2, 1f), tint(0xFFF0B541, .75f)), frame.top, frame.bottom), style = Stroke(s * .017f))
    }
}

/** Six lames autour d'un trou de rayon `hole`, par où l'on devine une étoile. */
private fun DrawScope.shutter(at: Offset, reach: Float, hole: Float, tint: (Long, Float) -> Color, gold: Color) {
    drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = .6f), tint(0xFF16204E, .04f)), at, 1.3f * hole), 1.3f * hole, at)
    drawPath(sparkle(at, hole * .72f), tint(0xFFFFF0C2, 1f))
    fun corner(i: Int) = Offset(cos(i * PI.toFloat() / 3), sin(i * PI.toFloat() / 3))
    for (i in 0 until 6) {
        // Chaque lame va d'un coin du trou au suivant, et file au-delà dans le prolongement de son bord.
        val a = corner(i) * hole
        val b = corner(i + 1) * hole
        val before = a + (corner(i) - corner(i - 1)) * reach
        val after = b + (corner(i + 1) - corner(i)) * reach
        val blade = Path().apply {
            moveTo(at.x + a.x, at.y + a.y)
            for (p in listOf(b, after, before)) lineTo(at.x + p.x, at.y + p.y)
            close()
        }
        val light = (1 + corner(i).x * .4f - corner(i).y * .9f) / 2
        drawPath(blade, lerp(tint(0xFF141B3C, .04f), tint(0xFF3A4785, .19f), light.coerceIn(0f, 1f)))
        drawLine(tint(0xFF8E9BE0, .55f), at + a, at + after, size.width * .006f, StrokeCap.Round)
    }
}
