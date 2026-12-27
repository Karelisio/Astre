package com.karelisio.astre.ui

import android.app.Activity
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import com.karelisio.astre.ui.theme.AstreTheme
import com.karelisio.astre.ui.theme.LocalRedNight

/** Le thème de l'appli. En changeant de nuit, tout vire au rouge en s'assombrissant, puis se rallume dans l'autre thème. */
@Composable
fun NightTheme(redNight: Boolean, animate: Boolean, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(redNight) }
    val veil = remember { Animatable(0f) }
    LaunchedEffect(redNight) {
        if (shown != redNight) {
            if (animate) veil.animateTo(1f, tween(260))
            shown = redNight
        }
        veil.animateTo(0f, tween(450))
    }
    AstreTheme(shown) {
        RedNightBars()
        Box(Modifier.graphicsLayer { renderEffect = if (veil.value > 0) reddened(veil.value).asComposeRenderEffect() else null }) { content() }
    }
}

/** De l'image telle quelle (0) à sa luminosité en rouge sombre (1). */
private fun reddened(amount: Float): RenderEffect {
    val light = 1 - .8f * amount
    val own = (1 - amount) * light
    val mixed = amount * light
    return RenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    own + .5f * mixed, .4f * mixed, .1f * mixed, 0f, 0f,
                    0f, own, 0f, 0f, 0f,
                    0f, 0f, own, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        ),
    )
}

/** Cache les barres système en nuit rouge : leurs icônes ne savent être que blanches ou noires. À appeler aussi dans chaque fenêtre de dialogue. */
@Composable
internal fun RedNightBars() {
    val view = LocalView.current
    val red = LocalRedNight.current
    LaunchedEffect(view, red) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: (view.context as? Activity)?.window
        window?.insetsController?.run {
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (red) hide(WindowInsets.Type.systemBars()) else show(WindowInsets.Type.systemBars())
        }
    }
}
