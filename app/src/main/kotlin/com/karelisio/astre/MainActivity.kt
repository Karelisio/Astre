package com.karelisio.astre

import android.animation.ValueAnimator
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.karelisio.astre.astro.Place
import com.karelisio.astre.data.Settings
import com.karelisio.astre.data.SettingsStore
import com.karelisio.astre.sky.Compass
import com.karelisio.astre.sky.SkyAssets
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.NightTheme
import com.karelisio.astre.ui.SkyScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Paris, tant qu'aucun lieu n'est choisi. */
private val DefaultPlace = Place(48.8566, 2.3522)

class MainActivity : ComponentActivity() {
    private var settings by mutableStateOf<Settings?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Le ciel reste sombre même en thème clair : icônes système toujours claires.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        super.onCreate(savedInstanceState)
        // Le ciel tourne avec le téléphone : l'écran bascule sans animation.
        window.attributes = window.attributes.apply { rotationAnimation = WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS }
        val store = SettingsStore(this)
        lifecycleScope.launch { store.settings.collect { settings = it } }
        waitForSettings()
        setContent {
            val settings = settings ?: return@setContent
            val sky by produceState<SkyState?>(null) {
                value = withContext(Dispatchers.Default) {
                    SkyState(SkyAssets(applicationContext), settings.spot?.place ?: DefaultPlace, ValueAnimator.areAnimatorsEnabled())
                }
            }
            LaunchedEffect(sky, settings.spot) { settings.spot?.let { sky?.moveTo(it.place) } }
            LaunchedEffect(settings.redNight) {
                splashScreen.setSplashScreenTheme(if (settings.redNight) R.style.Theme_Astre_Red else R.style.Theme_Astre)
                window.setBackgroundDrawableResource(if (settings.redNight) android.R.color.black else R.color.night)
            }
            NightTheme(settings.redNight, animate = sky?.animate == true) {
                // Le ciel se lève sur le bleu nuit de l'écran de démarrage.
                Crossfade(sky, animationSpec = tween(700)) { state ->
                    if (state != null) {
                        SkyScreen(
                            state, remember(state) { Compass(applicationContext) }, settings.spot,
                            onSpot = { lifecycleScope.launch { store.setSpot(it) } },
                            onRedNight = { lifecycleScope.launch { store.setRedNight(it) } },
                        )
                    }
                }
            }
        }
    }

    /** L'écran de démarrage reste jusqu'à la lecture des réglages, quelques millisecondes : pas d'éclair bleu en nuit rouge. */
    private fun waitForSettings() {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (settings == null) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }
}
