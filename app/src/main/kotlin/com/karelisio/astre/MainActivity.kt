package com.karelisio.astre

import android.animation.ValueAnimator
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.karelisio.astre.astro.Place
import com.karelisio.astre.sky.Compass
import com.karelisio.astre.sky.SkyAssets
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.SkyScreen
import com.karelisio.astre.ui.theme.AstreTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Grenoble, en attendant le choix du lieu. */
private val DefaultPlace = Place(45.1885, 5.7245)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Le ciel reste sombre même en thème clair : icônes système toujours claires.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        super.onCreate(savedInstanceState)
        // Le ciel tourne avec le téléphone : l'écran bascule sans animation.
        window.attributes = window.attributes.apply { rotationAnimation = WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS }
        setContent {
            val state by produceState<SkyState?>(null) {
                value = withContext(Dispatchers.Default) {
                    SkyState(SkyAssets(applicationContext), DefaultPlace, animate = ValueAnimator.areAnimatorsEnabled())
                }
            }
            AstreTheme {
                // Le ciel se lève sur le bleu nuit de l'écran de démarrage.
                Crossfade(state, animationSpec = tween(700)) { sky ->
                    if (sky != null) SkyScreen(sky, remember(sky) { Compass(applicationContext, sky.place) })
                }
            }
        }
    }
}
