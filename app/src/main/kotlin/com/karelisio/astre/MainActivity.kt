package com.karelisio.astre

import android.animation.ValueAnimator
import android.content.Intent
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
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.karelisio.astre.alerts.Alerts
import com.karelisio.astre.alerts.EXTRA_PASS
import com.karelisio.astre.astro.Clouds
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.Target
import com.karelisio.astre.data.Online
import com.karelisio.astre.data.Received
import com.karelisio.astre.data.Settings
import com.karelisio.astre.data.SettingsStore
import com.karelisio.astre.sky.Compass
import com.karelisio.astre.sky.SkyAssets
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.NightTheme
import com.karelisio.astre.ui.SkyScreen
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Paris, tant qu'aucun lieu n'est choisi. */
private val DefaultPlace = Place(48.8566, 2.3522)

class MainActivity : ComponentActivity() {
    private var settings by mutableStateOf<Settings?>(null)

    /** Début du passage de l'ISS à montrer, demandé par une notification. */
    private var passToShow by mutableStateOf<Long?>(null)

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
        if (savedInstanceState == null) showPassOf(intent)
        setContent {
            val settings = settings ?: return@setContent
            val sky by produceState<SkyState?>(null) {
                value = withContext(Dispatchers.Default) {
                    SkyState(SkyAssets(applicationContext), settings.spot?.place ?: DefaultPlace, ValueAnimator.areAnimatorsEnabled())
                }
            }
            LaunchedEffect(sky, settings.spot) { settings.spot?.let { sky?.moveTo(it.place) } }
            LaunchedEffect(sky, settings.spot) { sky?.let { keepFresh(it, settings.spot?.place ?: DefaultPlace) } }
            LaunchedEffect(settings.alerts, settings.spot) { Alerts(applicationContext).plan() }
            LaunchedEffect(sky, passToShow) {
                val state = sky ?: return@LaunchedEffect
                val start = passToShow ?: return@LaunchedEffect
                // L'orbite se relit d'abord : sans elle, l'ISS n'est nulle part.
                withTimeoutOrNull(2000) { snapshotFlow { state.orbit }.first { it != null } }
                state.visit(Target.Iss, start)
                passToShow = null
            }
            LaunchedEffect(settings.redNight) {
                splashScreen.setSplashScreenTheme(if (settings.redNight) R.style.Theme_Astre_Red else R.style.Theme_Astre)
                window.setBackgroundDrawableResource(if (settings.redNight) android.R.color.black else R.color.night)
            }
            NightTheme(settings.redNight, animate = sky?.animate == true) {
                // Le ciel se lève sur le bleu nuit de l'écran de démarrage.
                Crossfade(sky, animationSpec = tween(700)) { state ->
                    if (state != null) {
                        SkyScreen(
                            state, remember(state) { Compass(applicationContext) }, settings,
                            onSpot = { lifecycleScope.launch { store.setSpot(it) } },
                            onRedNight = { lifecycleScope.launch { store.setRedNight(it) } },
                            onAlerts = { lifecycleScope.launch { store.setAlerts(it) } },
                            onCloudLimit = { lifecycleScope.launch { store.setCloudLimit(it) } },
                        )
                    }
                }
            }
        }
    }

    /** Une notification touchée alors que l'appli est déjà ouverte. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        showPassOf(intent)
    }

    private fun showPassOf(intent: Intent) {
        // N'importe quelle appli peut ouvrir celle-ci : une date absurde est ignorée.
        passToShow = intent.getLongExtra(EXTRA_PASS, 0).takeIf { abs(it - System.currentTimeMillis()) < Orbit.VALID } ?: return
        intent.removeExtra(EXTRA_PASS)
    }

    /** L'orbite de l'ISS et les nuages : ceux du téléphone d'abord, puis ceux du réseau tant que l'appli est à l'écran. */
    private suspend fun keepFresh(state: SkyState, place: Place) {
        val online = Online(applicationContext)
        fun use(orbit: Orbit?) {
            if (orbit != null && orbit.epoch != state.orbit?.epoch) state.orbit = orbit
        }
        fun use(clouds: Received<Clouds>?) {
            if (clouds?.epochMillis != state.clouds?.epochMillis) state.clouds = clouds
        }
        use(online.lastOrbit())
        // Les nuages d'un autre lieu ne valent rien ici.
        state.clouds = online.lastClouds(place)
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch {
                while (true) {
                    val before = state.orbit
                    use(online.orbit(System.currentTimeMillis()))
                    if (state.orbit !== before) Alerts(applicationContext, online).plan()
                    delay(10 * 60_000)
                }
            }
            while (true) {
                use(online.clouds(place, System.currentTimeMillis()))
                delay(10 * 60_000)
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
