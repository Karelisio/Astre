package com.karelisio.astre

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.window.SplashScreenView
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.karelisio.astre.alerts.Alerts
import com.karelisio.astre.astro.Clouds
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.Place
import com.karelisio.astre.data.Online
import com.karelisio.astre.data.Received
import com.karelisio.astre.data.Settings
import com.karelisio.astre.data.SettingsStore
import com.karelisio.astre.sky.Compass
import com.karelisio.astre.sky.SkyAssets
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.ui.NightTheme
import com.karelisio.astre.ui.SkyScreen
import com.karelisio.astre.ui.WelcomeScreen
import com.karelisio.astre.ui.kindle
import com.karelisio.astre.ui.vibrate
import com.karelisio.astre.update.Updater
import com.karelisio.astre.widget.previewWidget
import com.karelisio.astre.widget.refreshWidgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Paris, tant qu'aucun lieu n'est choisi. */
private val DefaultPlace = Place(48.8566, 2.3522)

class MainActivity : ComponentActivity() {
    private var settings by mutableStateOf<Settings?>(null)

    /** L'écran de démarrage, que le système nous confie quand il a fini. */
    private var splash by mutableStateOf<SplashScreenView?>(null)

    /** Demandé par une notification ou le widget. */
    private var link by mutableStateOf<Link?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Le ciel reste sombre même en thème clair : icônes système toujours claires.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        super.onCreate(savedInstanceState)
        // Le ciel tourne avec le téléphone : l'écran bascule sans animation.
        window.attributes = window.attributes.apply { rotationAnimation = WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS }
        val store = SettingsStore(this)
        fun save(change: suspend SettingsStore.() -> Unit) {
            lifecycleScope.launch { store.change() }
        }
        lifecycleScope.launch { store.settings.collect { settings = it } }
        waitForSettings()
        splashScreen.setOnExitAnimationListener { splash = it }
        // Rouverte depuis les applis récentes, elle reçoit encore la vieille demande.
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) link = intent.takeLink()
        setContent {
            val settings = settings ?: return@setContent
            // Décidé une fois : choisir son lieu à l'accueil ne doit pas le refermer. Qui vient d'une notification ou du widget voit ce qu'il a demandé.
            var welcoming by rememberSaveable { mutableStateOf(!settings.welcomed && link == null) }
            vibrate = settings.vibrate
            val updater = remember { Updater.of(this) }
            LaunchedEffect(Unit) {
                updater.start()
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (true) {
                        updater.check()
                        delay(3_600_000)
                    }
                }
            }
            val density = LocalDensity.current
            val sky by produceState<SkyState?>(null) {
                value = withContext(Dispatchers.Default) {
                    SkyState(SkyAssets.of(applicationContext), settings.spot?.place ?: DefaultPlace, ValueAnimator.areAnimatorsEnabled()).apply {
                        prepare(density, settings.redNight)
                        rise()
                    }
                }
            }
            LaunchedEffect(splash, sky != null || welcoming) {
                if (sky == null && !welcoming) return@LaunchedEffect
                // Une image d'abord : dessous, le ciel est là.
                withFrameNanos {}
                splash?.kindle(settings.redNight) { splash = null }
            }
            LaunchedEffect(sky, settings.spot) { settings.spot?.let { sky?.moveTo(it.place) } }
            LaunchedEffect(sky, settings.spot) { sky?.let { keepFresh(it, settings.spot?.place ?: DefaultPlace) } }
            LaunchedEffect(link) { if (link != null) welcoming = false }
            LaunchedEffect(settings.alerts, settings.spot) { Alerts(applicationContext).plan() }
            LaunchedEffect(sky) { sky?.let { keepWidgets(it) } }
            LaunchedEffect(settings.redNight) {
                splashScreen.setSplashScreenTheme(if (settings.redNight) R.style.Theme_Astre_Red else R.style.Theme_Astre)
                window.setBackgroundDrawableResource(if (settings.redNight) android.R.color.black else R.color.night)
            }
            NightTheme(settings.redNight, animate = sky?.animate == true) {
                // Le ciel se lève sur le bleu nuit de l'écran de démarrage.
                Crossfade(sky.takeUnless { welcoming } to welcoming, animationSpec = tween(700)) { (state, welcome) ->
                    if (welcome) {
                        WelcomeScreen(settings, ::save, ValueAnimator.areAnimatorsEnabled()) { welcoming = false }
                    } else if (state != null) {
                        SkyScreen(
                            state, remember(state) { Compass(applicationContext) }, settings, ::save, link, onLinked = { link = null }, onWelcome = { welcoming = true },
                        )
                    }
                }
            }
        }
    }

    /** Une notification touchée alors que l'appli est déjà ouverte. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        link = intent.takeLink() ?: link
    }

    /** Le widget suit l'appli : lieu, nuit rouge, orbite et nuages. */
    private suspend fun keepWidgets(state: SkyState) {
        previewWidget(applicationContext)
        snapshotFlow { listOf(settings?.spot, settings?.redNight, state.orbit?.epoch, state.clouds?.epochMillis) }.collectLatest {
            // Les réponses du réseau arrivent souvent ensemble.
            delay(1000)
            refreshWidgets(applicationContext)
        }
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
