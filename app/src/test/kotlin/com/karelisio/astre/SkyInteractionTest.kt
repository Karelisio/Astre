package com.karelisio.astre

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Picture
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Looper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.activity.BackEventCompat
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.datastore.preferences.core.edit
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.captureRoboImage
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Orbit2024
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.name
import com.karelisio.astre.astro.nextSight
import com.karelisio.astre.astro.vectors
import com.karelisio.astre.data.Cities
import com.karelisio.astre.data.City
import com.karelisio.astre.data.Settings as AppSettings
import com.karelisio.astre.data.SettingsStore
import com.karelisio.astre.data.fetch
import com.karelisio.astre.data.store
import com.karelisio.astre.sky.Compass
import com.karelisio.astre.sky.Lens
import com.karelisio.astre.sky.SkyAssets
import com.karelisio.astre.sky.SkyState
import com.karelisio.astre.sky.turnBefore
import com.karelisio.astre.ui.Access
import com.karelisio.astre.ui.Accesses
import com.karelisio.astre.ui.Answer
import com.karelisio.astre.ui.CameraChoice
import com.karelisio.astre.ui.Locating
import com.karelisio.astre.ui.PlacePanel
import com.karelisio.astre.ui.SkyContent
import com.karelisio.astre.ui.SkyScreen
import com.karelisio.astre.ui.WELCOME_PAGES
import com.karelisio.astre.ui.WelcomePages
import com.karelisio.astre.ui.WelcomeScreen
import com.karelisio.astre.ui.feel
import com.karelisio.astre.ui.refusesForGood
import com.karelisio.astre.ui.rememberAccesses
import com.karelisio.astre.ui.theme.AstreTheme
import com.karelisio.astre.ui.vibrate
import com.karelisio.astre.update.Updater
import java.io.File
import java.net.UnknownHostException
import java.time.Duration
import java.time.Instant
import java.util.function.LongSupplier
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowSensor

/** L'écran vivant : boussole, doigts, bouton de suivi et cycle de vie. */
class SkyInteractionTest : CaptureTest() {
    private val app = RuntimeEnvironment.getApplication()
    private val sensors = shadowOf(app.getSystemService(SensorManager::class.java))
    private val sensor = ShadowSensor.newInstance(Sensor.TYPE_ROTATION_VECTOR)
    private var nanos = 1L
    private var opened: ActivityController<MainActivity>? = null

    /** Par petits pas : un grand saut ne donnerait qu'une seule image. */
    private fun idle(millis: Long) = repeat(((millis + 7) / 8).toInt()) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(8)) }

    /** Le téléphone vise un azimut magnétique, à 10° de hauteur, pendant une durée. */
    private fun hold(azimuth: Float, millis: Int, accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_HIGH) {
        val q = floatArrayOf(0f, 0f, 0f, 1f, .1f)
        turnBefore(q, 2, -azimuth)
        turnBefore(q, 0, 100f)
        repeat(millis / 8) {
            nanos += 8_000_000
            sensors.sendSensorEventToListeners(
                SensorEventBuilder.newBuilder().setSensor(sensor).setValues(q).setTimestamp(nanos).setAccuracy(accuracy).build(),
            )
            idle(8)
        }
    }

    /** Les coroutines qui attendent (`delay`, autres fils) suivent l'horloge réelle et non le temps simulé : on leur laisse le temps. */
    private fun await(what: String, ready: () -> Boolean) {
        val limit = System.nanoTime() + 20_000_000_000
        while (!ready() && System.nanoTime() < limit) {
            Thread.sleep(5)
            idle(8)
        }
        assertTrue(what, ready())
    }

    private fun open(intent: Intent? = null): ActivityController<MainActivity> {
        // Des images toutes les 8 ms de temps simulé ; sinon l'horloge avance d'elle-même et la boucle d'images ne rend jamais la main.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(8))
        return Robolectric.buildActivity(MainActivity::class.java, intent).setup().also { opened = it }
    }

    /** Hors ligne : aucun test ne touche au réseau. */
    @Before
    fun unplug() {
        fetch = { _, _ -> throw UnknownHostException() }
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
    }

    /** L'horloge d'images de Compose survit au test : une image restée en attente la bloquerait pour le suivant. */
    @After
    fun close() {
        opened?.close()
        // Les calculs en cours dans d'autres fils finissent aussi par rendre la main à cette horloge.
        repeat(100) {
            Thread.sleep(10)
            idle(8)
        }
    }

    private fun Window.touch(action: Int, first: Offset, second: Offset? = null) {
        val at = listOfNotNull(first, second)
        val now = SystemClock.uptimeMillis()
        val properties = Array(at.size) { MotionEvent.PointerProperties().apply { id = it } }
        val coordinates = Array(at.size) { i -> MotionEvent.PointerCoords().apply { x = at[i].x; y = at[i].y; pressure = 1f } }
        superDispatchTouchEvent(MotionEvent.obtain(now, now, action, at.size, properties, coordinates, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0))
        idle(16)
    }

    private fun Window.tap(at: Offset) {
        touch(MotionEvent.ACTION_DOWN, at)
        touch(MotionEvent.ACTION_UP, at)
        idle(16)
    }

    private fun View.roots(): Sequence<RootForTest> = sequence {
        if (this@roots is RootForTest) yield(this@roots)
        if (this@roots is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).roots())
    }

    /** L'élément de l'écran que TalkBack annonce ainsi. */
    private fun Window.find(label: String): SemanticsNode? = decorView.roots().flatMap {
        // Robolectric ne redessine pas les fenêtres : la mise en page attendrait la prochaine image.
        it.measureAndLayoutForTest()
        it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }.firstOrNull { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it.startsWith(label) } ||
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label }
    }

    private fun Window.center(label: String): Offset {
        await(label) { find(label) != null }
        return find(label)!!.boundsInRoot.center
    }

    @Test
    fun `suit le telephone, puis le doigt, puis revient`() {
        sensors.addSensor(sensor)
        val state = SkyState(SkyAssets(app), Grenoble)
        val compass = Compass(app)
        val activity = open()
        val window = activity.get().window
        activity.get().setContent { AstreTheme { SkyScreen(state, compass, AppSettings(null, false), {}) } }
        app.resources.displayMetrics.run { state.view.resize(widthPixels.toFloat(), heightPixels.toFloat()) }
        idle(100)
        assertTrue(sensors.hasListener(compass))

        hold(270f, 2500)
        // Déclinaison d'environ 3° est à Grenoble : azimut vrai = azimut magnétique + 3°.
        assertEquals(273f, state.view.azimuth, 1f)
        assertEquals(10f, state.view.altitude, .2f)
        await("Plein ouest") { state.aim.direction == "Plein ouest" }
        assertFalse(compass.needsCalibration)

        hold(270f, 2000, SensorManager.SENSOR_STATUS_UNRELIABLE)
        assertTrue(compass.needsCalibration)
        hold(270f, 2000)
        assertFalse(compass.needsCalibration)
        // Redevenue mauvaise bien plus tard, la boussole le redemande ; mauvaise sans cesse, elle renonce.
        hold(270f, 22_000)
        hold(270f, 2000, SensorManager.SENSOR_STATUS_UNRELIABLE)
        assertTrue(compass.needsCalibration)
        hold(270f, 20_000, SensorManager.SENSOR_STATUS_UNRELIABLE)
        assertFalse(compass.needsCalibration)

        // Un pincement zoome sans quitter le suivi, même quand un seul doigt reste et bouge.
        val field = state.view.field
        val second = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        window.touch(MotionEvent.ACTION_DOWN, Offset(500f, 1000f))
        window.touch(second, Offset(500f, 1000f), Offset(700f, 1000f))
        for (i in 1..10) window.touch(MotionEvent.ACTION_MOVE, Offset(500f - 20 * i, 1000f), Offset(700f + 20 * i, 1000f))
        window.touch(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), Offset(300f, 1000f), Offset(900f, 1000f))
        for (i in 1..10) window.touch(MotionEvent.ACTION_MOVE, Offset(300f + 40 * i, 1000f))
        window.touch(MotionEvent.ACTION_UP, Offset(700f, 1000f))
        assertTrue(state.view.field < field / 2)
        assertTrue(state.pilot.following)

        window.touch(MotionEvent.ACTION_DOWN, Offset(300f, 1000f))
        for (i in 1..10) window.touch(MotionEvent.ACTION_MOVE, Offset(300f + 40 * i, 1000f))
        window.touch(MotionEvent.ACTION_UP, Offset(700f, 1000f))
        assertFalse(state.pilot.following)
        hold(270f, 1500)
        // Le ciel suit le doigt vers la droite : la visée part vers la gauche.
        assertTrue("${state.view.azimuth}", state.view.azimuth < 268)
        assertEquals(0f, state.view.roll, .1f)

        window.tap(window.center("Suivre le téléphone"))
        assertTrue(state.pilot.following)
        hold(270f, 2500)
        assertEquals(273f, state.view.azimuth, 1f)

        activity.pause().stop()
        assertFalse(sensors.hasListener(compass))
    }

    @Test
    fun `l'arc change l'heure, Maintenant y revient, le ciel reste libre`() {
        val state = SkyState(SkyAssets(app), Grenoble)
        val activity = open()
        val window = activity.get().window
        activity.get().setContent { AstreTheme { SkyScreen(state, Compass(app), AppSettings(null, false), {}) } }
        app.resources.displayMetrics.run { state.view.resize(widthPixels.toFloat(), heightPixels.toFloat()) }
        val arc = window.center("Heure du ciel").let { window.find("Heure du ciel")!!.boundsInRoot }
        assertEquals(null, window.find("Maintenant"))

        // Du sommet de la voûte vers la droite : après minuit solaire.
        val top = arc.topCenter + Offset(0f, 24 * window.context.resources.displayMetrics.density)
        val azimuth = state.view.azimuth
        window.touch(MotionEvent.ACTION_DOWN, top)
        idle(600)
        val midnight = state.arc.night.midnight.toEpochMilli()
        assertEquals(midnight.toDouble(), state.epochMillis.toDouble(), 20 * 60_000.0)
        for (i in 1..10) window.touch(MotionEvent.ACTION_MOVE, top + Offset(20f * i, 2f * i))
        window.touch(MotionEvent.ACTION_UP, top + Offset(200f, 20f))
        idle(600)
        assertTrue(state.epochMillis > midnight + 1_800_000)
        assertEquals(azimuth, state.view.azimuth, 0f)
        val shown = state.epochMillis
        await("éphéméride à jour") { abs(state.ephemeris.sky.moonElongation - Sky(Instant.ofEpochMilli(shown), Grenoble).moonElongation) < .05f }

        window.tap(window.center("Maintenant"))
        idle(3500)
        assertEquals(0L, state.shift)

        window.touch(MotionEvent.ACTION_DOWN, Offset(300f, 1000f))
        for (i in 1..10) window.touch(MotionEvent.ACTION_MOVE, Offset(300f + 40 * i, 1000f))
        window.touch(MotionEvent.ACTION_UP, Offset(700f, 1000f))
        assertTrue("${state.view.azimuth} au lieu de $azimuth", state.view.azimuth < azimuth - 5)
        assertEquals(0L, state.shift)
    }

    /** Robolectric ne dessine pas de lui-même, or on ne touche que ce qui est à l'écran. */
    private fun Window.drawOnce() {
        val picture = Picture()
        decorView.draw(picture.beginRecording(decorView.width, decorView.height))
        picture.endRecording()
    }

    private fun nightSky(): SkyState {
        val now = Instant.parse("2027-01-15T21:30:00Z").toEpochMilli()
        return SkyState(TestAssets, Grenoble, clock = LongSupplier { now })
    }

    @Test
    fun `toucher un astre ouvre sa fiche, puis guide, le retour defait dans l'ordre`() {
        val state = nightSky()
        val activity = open()
        val window = activity.get().window
        val back = activity.get().onBackPressedDispatcher
        activity.get().setContent { AstreTheme { SkyScreen(state, Compass(app), AppSettings(null, false), {}) } }
        app.resources.displayMetrics.run { state.view.resize(widthPixels.toFloat(), heightPixels.toFloat()) }
        window.center("Rechercher")
        val jupiter = Target.Body(SolarBody.JUPITER)
        val sky = state.ephemeris.sky
        state.pilot.look(sky.azimuth(sky.directions, jupiter.index) - 8, 25f)
        idle(100)
        fun at(target: Target): Offset {
            val sky = state.ephemeris.sky
            assertTrue(state.view.project(sky, target.vectors(TestAssets.catalog, sky), target.index))
            return Offset(state.view.x, state.view.y)
        }

        // À côté, mais assez près.
        window.drawOnce()
        window.tap(at(jupiter) + Offset(20f, 25f))
        assertEquals(jupiter, state.selection)
        window.center("Me guider")
        await("trajet") { state.course?.target == jupiter }
        // Le ciel glisse pour garder l'astre au-dessus de la fiche.
        idle(3000)
        assertEquals(state.view.width / 2, at(jupiter).x, 6f)
        assertEquals(state.view.height * state.holdAt, at(jupiter).y, 6f)

        // Toucher une heure y emmène le ciel.
        await("heures") { window.find("Au plus haut") != null }
        window.find("Au plus haut")!!.config[SemanticsActions.OnClick].action!!.invoke()
        idle(2500)
        assertEquals(state.course!!.passage.culmination.toEpochMilli(), state.epochMillis)
        assertEquals(state.view.width / 2, at(jupiter).x, 6f)

        window.find("Me guider")!!.config[SemanticsActions.OnClick].action!!.invoke()
        await("verrouillé") { state.locked }
        await("annonce") { window.find("Jupiter, Dans le viseur") != null }
        back.onBackPressed()
        idle(1500)
        assertFalse(state.guiding)
        assertEquals(jupiter, state.selection)
        back.onBackPressed()
        idle(1500)
        assertEquals(null, state.selection)

        // Le vide referme.
        window.drawOnce()
        window.tap(at(jupiter))
        assertEquals(jupiter, state.selection)
        idle(2500)
        window.drawOnce()
        window.tap(at(jupiter) + Offset(-330f, 90f))
        assertEquals(null, state.selection)
    }

    private fun Window.shoot(name: String, variant: Variant = Variant.DARK) {
        // Une image de plus : le ciel vient de bouger.
        idle(8)
        decorView.captureRoboImage(File("build/captures/$name-${variant.suffix}.png"))
    }

    @Test
    @Config(qualifiers = HALF)
    fun `l'astre touche quitte le ciel et devient son portrait`() {
        RuntimeEnvironment.setQualifiers("+night")
        val catalog = TestAssets.catalog
        val figure = Target.Figure(catalog.constellations.indexOfFirst { it.name == "Orion" })
        val betelgeuse = Target.Star(catalog.magnitude.indices.first { catalog.properName(it) == "Bételgeuse" })
        for ((name, target) in listOf("jupiter" to Target.Body(SolarBody.JUPITER), "etoile" to betelgeuse, "constellation" to figure)) {
            val state = nightSky()
            val activity = open()
            val window = activity.get().window
            activity.get().setContent { AstreTheme(dynamicColor = false) { SkyScreen(state, Compass(app), AppSettings(null, false), {}) } }
            app.resources.displayMetrics.run { state.view.resize(widthPixels.toFloat(), heightPixels.toFloat()) }
            window.center("Rechercher")
            val sky = state.ephemeris.sky
            val vectors = target.vectors(catalog, sky)
            state.pilot.look(sky.azimuth(vectors, target.index) - 8, sky.altitude(vectors, target.index) - 6)
            idle(800)
            window.drawOnce()
            state.select(target)
            var time = 0
            for (at in if (name == "jupiter") listOf(80, 144, 224) else listOf(144)) {
                while (time < at) {
                    idle(16)
                    window.drawOnce()
                    time += 16
                }
                window.shoot("mouvement-fiche-$name-$at")
            }
            if (name == "jupiter") {
                idle(800)
                window.drawOnce()
                val back = activity.get().onBackPressedDispatcher
                back.dispatchOnBackStarted(BackEventCompat(0f, 900f, 0f, BackEventCompat.EDGE_LEFT))
                back.dispatchOnBackProgressed(BackEventCompat(200f, 900f, .45f, BackEventCompat.EDGE_LEFT))
                idle(50)
                window.shoot("mouvement-fiche-retour")
                back.onBackPressed()
                idle(80)
                window.shoot("mouvement-fiche-retour-fin")
            }
            activity.close()
            opened = null
        }
    }

    /** L'ISS, la nuit rouge et la vue caméra, saisies à mi-vol. */
    @Test
    @Config(qualifiers = HALF)
    fun `l'envol vers la fiche, sous d'autres ciels`() {
        RuntimeEnvironment.setQualifiers("+night")
        val catalog = TestAssets.catalog
        val betelgeuse = Target.Star(catalog.magnitude.indices.first { catalog.properName(it) == "Bételgeuse" })
        val passing = Orbit2024.nextSight(Grenoble, Instant.parse("2024-05-14T19:00:00Z").toEpochMilli())!!.sight!!.start.epochMillis + 150_000
        val station = SkyState(TestAssets, Grenoble, clock = LongSupplier { passing }).apply { orbit = Orbit2024 }
        for ((name, state, target) in listOf(Triple("iss", station, Target.Iss), Triple("jupiter-144", nightSky(), Target.Body(SolarBody.JUPITER)), Triple("camera", nightSky(), betelgeuse))) {
            val filmed = name == "camera"
            val variant = if (target is Target.Body) Variant.RED else Variant.DARK
            val activity = open()
            val window = activity.get().window
            val metrics = app.resources.displayMetrics
            state.view.resize(metrics.widthPixels.toFloat(), metrics.heightPixels.toFloat())
            if (filmed) state.immersion.lens = Lens(6.81f, 9.8f, 4080, 4080, 3072, 1920, 1080, 1f..10f)
            activity.get().setContent {
                LaunchedEffect(Unit) { state.refresh() }
                AstreTheme(variant == Variant.RED, dynamicColor = false) {
                    SkyContent(state, false, false, "Grenoble", {}, {}, {}, {}, camera = CameraChoice(filmed) {
                        Canvas(Modifier.fillMaxSize()) { drawRect(Brush.verticalGradient(listOf(Color(0xFF07090F), Color(0xFF161A26), Color(0xFF4A3A2C)))) }
                    })
                }
            }
            fun frames(count: Int) = repeat(count) {
                nanos += 16_000_000
                state.advance(nanos, null)
                idle(16)
                window.drawOnce()
            }
            await("ciel") { target != Target.Iss || state.ephemeris.sky.iss.known && state.passes.isNotEmpty() }
            val sky = state.ephemeris.sky
            if (target == Target.Iss) state.pilot.look(sky.iss.azimuth.toFloat() - 8, sky.iss.altitude.toFloat() - 6)
            else target.vectors(catalog, sky).let { state.pilot.look(sky.azimuth(it, target.index) - 8, sky.altitude(it, target.index) - 6) }
            frames(if (filmed) 50 else 4)
            state.select(target)
            // Le trajet d'abord, sans laisser passer d'image.
            runBlocking {
                val work = launch { state.refreshCourse() }
                while (state.course?.target != target) delay(1)
                work.cancel()
            }
            frames(9)
            window.shoot("mouvement-fiche-$name", variant)
            activity.close()
            opened = null
        }
    }

    @Test
    fun `sous un ecran pose, les capteurs se taisent`() {
        sensors.addSensor(sensor)
        val compass = Compass(app)
        val activity = open()
        val window = activity.get().window
        activity.get().setContent { AstreTheme { SkyScreen(nightSky(), compass, AppSettings(null, false), {}) } }
        window.tap(window.center("Ce soir"))
        await("coupés") { !sensors.hasListener(compass) }
        activity.get().onBackPressedDispatcher.onBackPressed()
        await("repris") { sensors.hasListener(compass) }
    }

    @Test
    fun `ce soir s'ouvre, un evenement y emmene le ciel, le retour referme`() {
        val state = nightSky()
        val activity = open()
        val window = activity.get().window
        activity.get().setContent { AstreTheme { SkyScreen(state, Compass(app), AppSettings(null, false), {}) } }
        app.resources.displayMetrics.run { state.view.resize(widthPixels.toFloat(), heightPixels.toFloat()) }
        window.tap(window.center("Ce soir"))
        await("frise") { window.find("Coucher du Soleil") != null }
        activity.get().onBackPressedDispatcher.onBackPressed()
        idle(1500)
        await("refermé") { window.find("Coucher du Soleil") == null }
        window.tap(window.center("Ce soir"))
        fun jupiter() = window.decorView.roots().flatMap { it.measureAndLayoutForTest(); it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }
            .firstOrNull { node -> node.config.contains(SemanticsActions.OnClick) && node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == "Jupiter" } }
        await("Jupiter") { jupiter() != null }
        jupiter()!!.config[SemanticsActions.OnClick].action!!.invoke()
        idle(2500)
        assertEquals(Target.Body(SolarBody.JUPITER), state.selection)
        assertTrue(state.shifted)
    }

    @Test
    fun `le clavier ne valide pas la reponse d'avant`() {
        val chosen = ArrayList<City>()
        val lyon = Cities(app.assets.open("villes.bin")).search("Lyon").first()
        var query by mutableStateOf("Lyon")
        val window = open().also { it.get().setContent { AstreTheme { PlacePanel(null, query, {}, Answer("Lyon", listOf(lyon)), Locating.IDLE, false, {}, { city -> chosen += city }, {}) } } }.get().window
        fun search() = window.decorView.roots().flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }.firstNotNullOf { it.config.getOrNull(SemanticsActions.OnImeAction) }.action!!.invoke()
        await("champ") { window.find("Lyon") != null }
        query = "Paris"
        idle(100)
        search()
        assertTrue(chosen.isEmpty())
        query = "Lyon"
        idle(100)
        search()
        assertEquals(listOf(lyon), chosen)
    }

    @Test
    fun `une notification ouvre l'ISS`() {
        val soon = System.currentTimeMillis() + 600_000
        val activity = open(Link.Visit(Target.Iss, soon).intent(app))
        val window = activity.get().window
        await("fiche") { window.find("ISS") != null }
        assertNull(activity.get().intent.takeLink())
    }

    @Test
    fun `un lien ferme ce qui cache le ciel`() {
        val soon = System.currentTimeMillis() + 3_600_000
        val activity = open(Link.Tonight.intent(app))
        val window = activity.get().window
        await("ce soir") { window.find("Revenir au ciel") != null }
        activity.newIntent(Link.Visit(Target.Body(SolarBody.MOON), soon).intent(app))
        await("fiche") { window.find("Me guider") != null }
        await("refermé") { window.find("Revenir au ciel") == null }
        activity.newIntent(Link.Place.intent(app))
        await("lieu") { ShadowDialog.getLatestDialog()?.window?.find("Choisir une ville") != null }
        activity.newIntent(Link.Visit(null, soon).intent(app))
        await("lieu refermé") { !ShadowDialog.getLatestDialog().isShowing }
        // Une autre appli peut envoyer n'importe quoi.
        for (wrong in listOf(Link.Visit(Target.Body(SolarBody.MOON), 0), Link.Visit(Target.Star(-1), soon))) assertNull(wrong.intent(app).takeLink())
        assertNull(Link.Visit(Target.Body(SolarBody.MOON), soon).intent(app).putExtra("rang", 99).takeLink())
        activity.newIntent(Link.Visit(Target.Star(9_999_999), soon).intent(app))
        idle(500)
    }

    @Test
    fun `la camera demande la permission a l'entree`() {
        // Sans boussole, l'image ne dirait pas où l'on regarde : pas de bouton.
        sensors.addSensor(sensor)
        val state = nightSky()
        val activity = open()
        val window = activity.get().window
        activity.get().setContent { AstreTheme { SkyScreen(state, Compass(app), AppSettings(null, false), {}) } }
        window.tap(window.center("Vue caméra"))
        val asked = shadowOf(activity.get()).lastRequestedPermission
        assertEquals(listOf(Manifest.permission.CAMERA), asked.requestedPermissions.toList())
        activity.get().onRequestPermissionsResult(asked.requestCode, asked.requestedPermissions, intArrayOf(PackageManager.PERMISSION_DENIED))
        await("refus") { ShadowDialog.getLatestDialog()?.window?.find("Ouvrir les réglages") != null }
        assertNull(state.immersion.lens)
    }

    @Test
    fun `sur l'image, glisser recale le ciel, Recaler l'oublie`() {
        val state = nightSky()
        val activity = open()
        val window = activity.get().window
        var aligned = 0
        activity.get().setContent {
            AstreTheme { SkyContent(state, true, false, "Grenoble", {}, {}, {}, {}, camera = CameraChoice(true, hint = true, onAligned = { aligned++ })) }
        }
        app.resources.displayMetrics.run { state.view.resize(widthPixels.toFloat(), heightPixels.toFloat()) }
        state.pilot.look(180f, 20f)
        state.pilot.follow()
        state.immersion.lens = Lens(6.81f, 9.8f, 4080, 4080, 3072, 1920, 1080, 1f..10f)
        val phone = floatArrayOf(0f, 0f, 0f, 1f).also { turnBefore(it, 2, -180f); turnBefore(it, 0, 110f) }
        fun frames(count: Int) = repeat(count) {
            nanos += 8_000_000
            state.advance(nanos, phone)
            idle(8)
        }
        frames(300)
        assertEquals(1f, state.immersion.amount, 0f)
        val azimuth = state.view.azimuth
        val altitude = state.view.altitude
        assertNull(window.find("Recaler"))
        window.touch(MotionEvent.ACTION_DOWN, Offset(400f, 700f))
        for (i in 1..10) window.touch(MotionEvent.ACTION_MOVE, Offset(400f + 20 * i, 700f + 10 * i))
        window.touch(MotionEvent.ACTION_UP, Offset(600f, 800f))
        frames(200)
        assertTrue(state.pilot.following && state.pilot.corrected)
        assertEquals(1, aligned)
        // Le ciel suit le doigt vers la droite et le bas : la visée part vers la gauche et le haut.
        assertTrue("${state.view.azimuth} depuis $azimuth", state.view.azimuth < azimuth - 3)
        assertTrue("${state.view.altitude} depuis $altitude", state.view.altitude > altitude + 1)
        window.tap(window.center("Recaler"))
        frames(500)
        assertFalse(state.pilot.corrected)
        assertEquals(azimuth, state.view.azimuth, .3f)
        assertEquals(altitude, state.view.altitude, .3f)
    }

    /** L'image n'est pas encore là : le doigt ne doit pas déjà couper le suivi. */
    @Test
    fun `glisser pendant que la camera s'ouvre garde le suivi`() {
        val state = nightSky()
        val activity = open()
        val window = activity.get().window
        activity.get().setContent { AstreTheme { SkyContent(state, true, false, "Grenoble", {}, {}, {}, {}, camera = CameraChoice(true)) } }
        app.resources.displayMetrics.run { state.view.resize(widthPixels.toFloat(), heightPixels.toFloat()) }
        state.pilot.look(180f, 20f)
        state.pilot.follow()
        idle(100)
        assertNull(state.immersion.lens)
        window.touch(MotionEvent.ACTION_DOWN, Offset(400f, 700f))
        for (i in 1..10) window.touch(MotionEvent.ACTION_MOVE, Offset(400f + 20 * i, 700f))
        window.touch(MotionEvent.ACTION_UP, Offset(600f, 700f))
        idle(100)
        assertTrue(state.pilot.following)
    }

    @Test
    fun `le retour quitte la camera en suivant le doigt`() {
        val state = nightSky()
        val activity = open()
        var on by mutableStateOf(true)
        activity.get().setContent { AstreTheme { SkyContent(state, true, false, "Grenoble", {}, {}, {}, {}, camera = CameraChoice(on, onChange = { on = it })) } }
        app.resources.displayMetrics.run { state.view.resize(widthPixels.toFloat(), heightPixels.toFloat()) }
        state.immersion.lens = Lens(6.81f, 9.8f, 4080, 4080, 3072, 1920, 1080, 1f..10f)
        fun frame() = state.immersion.advance(.05f, true).also { idle(8) }
        await("caméra") { frame(); state.immersion.amount == 1f }
        val back = activity.get().onBackPressedDispatcher
        fun drag() {
            back.dispatchOnBackStarted(BackEventCompat(0f, 900f, 0f, BackEventCompat.EDGE_LEFT))
            back.dispatchOnBackProgressed(BackEventCompat(200f, 900f, .5f, BackEventCompat.EDGE_LEFT))
            await("sous le doigt") { frame(); state.immersion.amount in .75f..<.85f }
        }
        drag()
        back.dispatchOnBackCancelled()
        await("gardée") { frame(); state.immersion.amount == 1f }
        assertTrue(on)
        drag()
        back.onBackPressed()
        await("quittée") { frame(); !on }
        state.immersion.lens = null
        await("effacée") { frame(); state.immersion.amount == 0f }
        idle(500)
        assertEquals(0f, state.immersion.retreat, 0f)
    }

    @Test
    fun `revoir l'accueil, puis le geste retour, rend le ciel`() {
        val activity = open()
        var closed = false
        activity.get().setContent { AstreTheme { WelcomeScreen(AppSettings(null, false, welcomed = true), {}, false) { closed = true } } }
        idle(100)
        activity.get().onBackPressedDispatcher.onBackPressed()
        assertTrue(closed)
        assertFalse(activity.get().isFinishing)
    }

    @Test
    fun `chercher sa position ne bloque que la page du lieu`() {
        val asked = ArrayList<Access>()
        var page by mutableStateOf(1)
        val window = open().also {
            it.get().setContent { AstreTheme { key(page) { WelcomePages(PagerState(page) { WELCOME_PAGES }, Accesses(emptySet(), emptySet()) {}, null, Locating.SEARCHING, false, { access -> asked += access }, {}, {}, {}) } } }
        }.get().window
        await("page du lieu") { window.find("Recherche…") != null }
        window.click("Recherche…")
        assertTrue(asked.isEmpty())
        page = 2
        await("page des notifications") { window.find("Autoriser") != null }
        window.click("Autoriser")
        assertEquals(listOf(Access.NOTIFICATIONS), asked)
    }

    @Test
    fun `une autorisation donnee dans les reglages compte, meme si l'appli a ete tuee`() {
        val granted = ArrayList<Access>()
        lateinit var accesses: Accesses
        var alive by mutableStateOf(true)
        var registry by mutableStateOf(SaveableStateRegistry(null) { true })
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        val activity = open()
        activity.get().setContent { if (alive) CompositionLocalProvider(LocalSaveableStateRegistry provides registry) { accesses = rememberAccesses { granted += it } } }
        idle(100)
        accesses.ask(Access.EXACT)
        val kept = registry.performSave()
        alive = false
        idle(100)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        registry = SaveableStateRegistry(kept) { true }
        alive = true
        await("accordée") { granted == listOf(Access.EXACT) }
        // La retirer passe par le même écran : rien à annoncer au retour.
        accesses.ask(Access.EXACT)
        activity.pause().resume()
        idle(100)
        assertEquals(1, granted.size)
    }

    @Test
    fun `seul un refus immediat est definitif`() {
        val now = SystemClock.elapsedRealtime()
        assertTrue(null.refusesForGood(Manifest.permission.CAMERA, now))
        assertFalse("fermée d'un geste", null.refusesForGood(Manifest.permission.CAMERA, now - 1500))
    }

    @Test
    fun `une notification touchee pendant l'accueil ouvre ce qu'elle annonce`() {
        runBlocking { app.store.edit { it.clear() } }
        val activity = open()
        val window = activity.get().window
        await("accueil") { window.find("Lève la tête") != null }
        activity.newIntent(Link.Tonight.intent(app))
        await("ce soir") { window.find("Revenir au ciel") != null && window.find("Lève la tête") == null }
    }

    private fun Window.click(text: String) = assertTrue(text, find(text)!!.config[SemanticsActions.OnClick].action!!.invoke())

    @Test
    fun `l'accueil ne se montre qu'une fois`() {
        runBlocking { app.store.edit { it.clear() } }
        val first = open().get().window
        await("accueil") { first.find("Lève la tête") != null }
        first.click("Aller droit au ciel")
        await("ciel") { first.find("Paris, faute de lieu choisi") != null }
        await("retenu") { runBlocking { SettingsStore(app).settings.first().welcomed } }
        opened!!.close()
        val second = open().get().window
        await("ciel direct") { second.find("Paris, faute de lieu choisi") != null }
        assertNull(second.find("Lève la tête"))
    }

    @Test
    fun `un vieux lien rejoue par les applis recentes est ignore`() {
        runBlocking { SettingsStore(app).setWelcomed() }
        val window = open(Link.Tonight.intent(app).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)).get().window
        await("ciel") { window.find("Ce soir") != null }
        idle(1000)
        assertNull(window.find("Revenir au ciel"))
    }

    @Test
    fun `les autorisations sont relues au retour, le geste retour ferme un ecran a la fois`() {
        val activity = open()
        val window = activity.get().window
        shadowOf(app).denyPermissions(Manifest.permission.CAMERA)
        activity.get().setContent { AstreTheme { SkyScreen(nightSky(), Compass(app), AppSettings(null, false), {}) } }
        window.tap(window.center("Réglages"))
        await("réglages") { window.find("Dans ton ciel") != null }
        fun count() = (0..6).first { window.find("$it sur 6 accordées") != null }
        val before = count()
        activity.pause()
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        activity.resume()
        await("relues") { window.find("${before + 1} sur 6 accordées") != null }
        window.click("Autorisations")
        await("autorisations") { window.find("Appareil photo") != null }
        val back = activity.get().onBackPressedDispatcher
        back.onBackPressed()
        await("retour aux réglages") { window.find("Appareil photo") == null }
        assertTrue(window.find("Dans ton ciel") != null)
        back.onBackPressed()
        await("retour au ciel") { window.find("Dans ton ciel") == null }
    }

    @Test
    fun `une mise a jour se propose sur le ciel libre, plus tard se retient`() {
        val latest = """{"tag_name":"v9.0.0","body":"- Neuf","assets":[{"name":"a.apk","size":10,"browser_download_url":"https://github.com/Karelisio/Astre/releases/download/v9.0.0/a.apk"}]}"""
        fetch = { url, _ -> if ("api.github.com" in url) latest else throw UnknownHostException() }
        val state = nightSky().apply { select(Target.Body(SolarBody.JUPITER)) }
        val activity = open()
        val updater = Updater(app)
        val shown = ShadowDialog.getShownDialogs().size
        runBlocking { File(app.filesDir, "version").deleteRecursively(); SettingsStore(app).settings.first() }
        activity.get().setContent {
            val settings by SettingsStore(app).settings.collectAsState(null)
            settings?.let { AstreTheme { SkyScreen(state, Compass(app), it, { change -> runBlocking { SettingsStore(app).change() } }, updater = updater) } }
        }
        runBlocking { updater.check(urgent = true) }
        assertEquals("9.0.0", "${updater.release?.version}")
        fun sheet() = ShadowDialog.getShownDialogs().drop(shown).firstOrNull { it.isShowing }?.window
        val limit = System.nanoTime() + 2_000_000_000
        while (System.nanoTime() < limit) {
            Thread.sleep(5)
            idle(8)
        }
        assertNull("pas par-dessus une fiche", sheet())
        state.select(null)
        await("proposée") { sheet()?.find("Astre 9.0.0 est là") != null }
        sheet()!!.click("Plus tard")
        await("retenue") { runBlocking { SettingsStore(app).settings.first().postponed } == "9.0.0" }
        await("fermée") { sheet() == null }
    }

    @Test
    fun `sans vibrations, rien ne vibre`() {
        val view = View(app)
        try {
            vibrate = false
            view.feel(HapticFeedbackConstants.CONFIRM)
            assertEquals(-1, shadowOf(view).lastHapticFeedbackPerformed())
            vibrate = true
            view.feel(HapticFeedbackConstants.CONFIRM)
            assertEquals(HapticFeedbackConstants.CONFIRM, shadowOf(view).lastHapticFeedbackPerformed())
        } finally {
            vibrate = true
        }
    }

    @Test
    @Config(qualifiers = HALF)
    fun `chercher une etoile, puis la viser`() {
        RuntimeEnvironment.setQualifiers("+night")
        val state = nightSky()
        val activity = open()
        val window = activity.get().window
        activity.get().setContent { AstreTheme(dynamicColor = false) { SkyScreen(state, Compass(app), AppSettings(null, false), {}) } }
        app.resources.displayMetrics.run { state.view.resize(widthPixels.toFloat(), heightPixels.toFloat()) }
        window.tap(window.center("Rechercher"))
        await("panneau") { ShadowDialog.getLatestDialog()?.window?.find("Visible maintenant") != null }
        val sheet = ShadowDialog.getLatestDialog().window!!
        fun type(text: String) = sheet.decorView.roots().flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }
            .firstNotNullOf { it.config.getOrNull(SemanticsActions.SetText) }.action!!.invoke(AnnotatedString(text))
        type("zzxqk")
        await("rien") { sheet.find("Rien de ce nom dans le ciel") != null }
        type("betelgeuze")
        await("résultat") { sheet.find("Bételgeuse") != null }
        // Déjà à l'écran, l'étoile trouvée part du ciel, sous le panneau qui se referme.
        val betelgeuse = TestAssets.catalog.magnitude.indices.first { TestAssets.catalog.properName(it) == "Bételgeuse" }
        state.pilot.look(state.ephemeris.sky.azimuth(TestAssets.catalog.directions, betelgeuse) - 8, state.ephemeris.sky.altitude(TestAssets.catalog.directions, betelgeuse) - 6)
        idle(100)
        window.drawOnce()
        sheet.find("Bételgeuse")!!.config[SemanticsActions.OnClick].action!!.invoke()
        repeat(9) {
            idle(16)
            window.drawOnce()
        }
        window.shoot("mouvement-fiche-recherche")
        await("fiche") { window.find("Me guider") != null }
        assertEquals("Bételgeuse", state.selection?.name(TestAssets.catalog))
        window.find("Me guider")!!.config[SemanticsActions.OnClick].action!!.invoke()
        await("verrouillé") { state.locked }
        window.find("Quitter le guidage")!!.config[SemanticsActions.OnClick].action!!.invoke()
        assertEquals(null, state.selection)
        assertFalse(state.guiding)
    }

    @Test
    fun `une ville choisie et la nuit rouge sont retenues`() {
        runBlocking { SettingsStore(app).setWelcomed() }
        val activity = open()
        val window = activity.get().window
        window.tap(window.center("Paris, faute de lieu choisi"))
        await("panneau") { ShadowDialog.getLatestDialog()?.window?.find("Choisir une ville") != null }
        val sheet = ShadowDialog.getLatestDialog().window!!
        idle(1000)
        sheet.find("Choisir une ville")!!.config[SemanticsActions.OnClick].action!!.invoke().let(::assertTrue)
        await("champ") { sheet.find("Lyon") != null }
        sheet.find("Lyon")!!.config[SemanticsActions.OnClick].action!!.invoke().let(::assertTrue)
        await("lieu affiché") { window.find("Lyon") != null }
        window.tap(window.center("Nuit rouge"))

        val store = SettingsStore(app)
        var kept = AppSettings(null, false)
        await("réglages") {
            kept = runBlocking { store.settings.first() }
            kept.spot != null && kept.redNight
        }
        assertEquals("Lyon", kept.spot!!.name)
        assertEquals(45.75, kept.spot!!.place.latitude, .05)
    }
}
