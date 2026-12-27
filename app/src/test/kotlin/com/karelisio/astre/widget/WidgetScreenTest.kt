package com.karelisio.astre.widget

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.composeForPreview
import androidx.glance.appwidget.provideContent
import com.karelisio.astre.CaptureTest
import com.karelisio.astre.Link
import com.karelisio.astre.R
import com.karelisio.astre.TestAssets
import com.karelisio.astre.astro.Clouds
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.Orbit2024
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.tonight
import com.karelisio.astre.data.SettingsStore
import com.karelisio.astre.data.Spot
import com.karelisio.astre.data.fetch
import com.karelisio.astre.takeLink
import com.karelisio.astre.ui.theme.LocalRedNight
import java.net.UnknownHostException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

private const val HOUR = 3_600_000L

/** Glance compose sur un seul fil, le principal ; ici il est pris par le test, et plusieurs fils à la fois liraient une page à moitié écrite. */
private val OneByOne = Dispatchers.Default.limitedParallelism(1)

/** Le widget tel que Glance le rend pour l'écran d'accueil, dans toutes ses tailles. */
class WidgetScreenTest : CaptureTest() {
    private class Fixed(private val night: WidgetNight) : GlanceAppWidget() {
        override val sizeMode = SizeMode.Exact
        override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { WidgetContent(night) }
    }

    @Composable
    private fun Widget(night: WidgetNight, width: Int, height: Int) {
        val context = LocalContext.current
        val views = remember(night) { runBlocking(OneByOne) { Fixed(night).compose(context, size = DpSize(width.dp, height.dp)) } }
        AndroidView({ FrameLayout(it).apply { addView(views.apply(it, this)) } }, Modifier.size(width.dp, height.dp))
    }

    private fun page(name: String, at: String?, place: Place = Grenoble, orbit: Orbit? = Orbit2024, cover: Int? = 12, vararg variants: Variant) {
        RuntimeEnvironment.setQualifiers("+w411dp-h1080dp-xhdpi")
        captureVariants("widget-$name", *variants) {
            val red = LocalRedNight.current
            val night = remember {
                val now = at?.let { Instant.parse(it).toEpochMilli() } ?: return@remember WidgetNight(TestAssets, null, red)
                val clouds = cover?.let { Clouds(LongArray(240) { i -> now / HOUR * HOUR + (i - 24) * HOUR }, IntArray(240) { cover }) }
                WidgetNight(TestAssets, tonight(TestAssets.catalog, place, now, orbit, clouds), red)
            }
            Box(Modifier.fillMaxSize().background(if (red) Brush.verticalGradient(listOf(Color.Black, Color.Black)) else Brush.verticalGradient(listOf(Color(0xFF7FA7A0), Color(0xFFD9A98B))))) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Widget(night, 72, 80)
                        Widget(night, 150, 160)
                        Widget(night, 110, 110)
                    }
                    Widget(night, 260, 64)
                    Widget(night, 300, 116)
                    Widget(night, 378, 184)
                    Widget(night, 378, 320)
                }
            }
        }
    }

    @Test
    fun `nuit avec l'ISS`() = page("nuit", "2024-05-14T20:40:00Z", variants = Variant.entries.toTypedArray())

    /** Maintenant tombe sur une perle : l'étoile passe au-dessus d'elle. */
    @Test
    fun `en plein passage`() = page("passage", "2024-05-14T21:32:00Z", variants = arrayOf(Variant.DARK, Variant.RED))

    @Test
    fun hiver() = page("hiver", "2027-01-15T16:10:00Z", orbit = null, cover = null, variants = arrayOf(Variant.DARK))

    @Test
    fun `sans lieu`() = page("sans-lieu", null, variants = arrayOf(Variant.LIGHT, Variant.RED, Variant.LARGE))

    @Test
    fun `soleil de minuit`() = page("soleil-de-minuit", "2024-06-12T16:00:00Z", Place(69.65, 18.96), variants = arrayOf(Variant.LIGHT))

    /** L'aperçu du sélecteur ; recadré, il sert aussi d'image fixe (drawable-nodpi/widget_preview.webp) avant Android 15. */
    @Test
    fun apercu() {
        RuntimeEnvironment.setQualifiers("+w411dp-h260dp-xhdpi")
        captureVariants("widget-apercu", Variant.DARK) { Box { Widget(sampleNight(TestAssets), 340, 190) } }
        val views = runBlocking(OneByOne) { TonightWidget().composeForPreview(app, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) }
        val shown = views.apply(app, FrameLayout(app))
        assertTrue(shown.texts().toString(), shown.texts().isNotEmpty())
    }

    @Test
    fun `du reglage au toucher`() {
        fetch = { _, _ -> throw UnknownHostException() }
        fun widget() = runBlocking(OneByOne) { TonightWidget().compose(app, size = DpSize(378.dp, 320.dp)) }.apply(app, FrameLayout(app))
        fun touch(view: View): Link? {
            assertTrue(view.performClick())
            return shadowOf(app).nextStartedActivity.takeLink()
        }
        val empty = widget()
        assertTrue(app.getString(R.string.widget_place) in empty.texts())
        assertEquals(Link.Place, touch(empty.all().first { it.hasOnClickListeners() }))
        runBlocking { SettingsStore(app).setSpot(Spot("Grenoble", Grenoble, false)) }
        val night = widget()
        assertFalse(app.getString(R.string.widget_place) in night.texts())
        val targets = night.all().filter { it.hasOnClickListeners() }.toList()
        assertEquals(Link.Tonight, touch(targets.first()))
        assertTrue(targets.drop(1).isNotEmpty() && targets.drop(1).all { touch(it) is Link.Visit })
        // Chaque perle se dit en entier à TalkBack.
        assertTrue(night.all().any { it.contentDescription?.contains(Regex(" à \\d\\d:\\d\\d$")) == true })
    }

    private val app = RuntimeEnvironment.getApplication()

    private fun View.all(): Sequence<View> = sequence {
        yield(this@all)
        if (this@all is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).all())
    }

    private fun View.texts() = all().filterIsInstance<TextView>().map { it.text.toString() }.toList()
}
