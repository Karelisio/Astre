package com.karelisio.astre.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import androidx.collection.intSetOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.karelisio.astre.Link
import com.karelisio.astre.R
import com.karelisio.astre.alerts.RefreshWorker
import com.karelisio.astre.astro.NightEvent
import com.karelisio.astre.astro.NightKind
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.Tonight
import com.karelisio.astre.astro.heading
import com.karelisio.astre.astro.tonight
import com.karelisio.astre.data.Online
import com.karelisio.astre.data.SettingsStore
import com.karelisio.astre.intent
import com.karelisio.astre.sky.PortraitPainter
import com.karelisio.astre.sky.SkyAssets
import com.karelisio.astre.ui.STALE
import com.karelisio.astre.ui.asHour
import com.karelisio.astre.ui.durationText
import com.karelisio.astre.ui.phrases
import com.karelisio.astre.ui.target
import com.karelisio.astre.ui.text
import com.karelisio.astre.ui.theme.RedNightColors
import com.karelisio.astre.ui.title
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** Tout ce que montre le widget. `tonight` : null tant qu'aucun lieu n'est choisi. */
internal class WidgetNight(val assets: SkyAssets, val tonight: Tonight?, val red: Boolean) {
    val painter = PortraitPainter(assets, red)
    private val sheets = ConcurrentHashMap<Any, Sheet>()

    /** La page de cette taille. Longue à peindre la première fois : à demander d'abord hors du fil principal, où Glance compose. */
    fun sheet(size: DpSize, context: Context): Sheet {
        val fontScale = context.resources.configuration.fontScale
        val density = context.resources.displayMetrics.density
        return sheets.computeIfAbsent(Triple(size, fontScale, density)) { Sheet(this, size.width.value, size.height.value, fontScale, density) }
    }
}

/** Ce que le widget montre dans `width` sur `height` dp, mesuré et peint. */
internal class Sheet(night: WidgetNight, val width: Float, val height: Float, val fontScale: Float, private val density: Float) {
    val layout = layoutFor(width, height, fontScale)
    private val tonight = night.tonight

    /** Petit : la phase s'écrit sous la Lune s'il y a la place, sur deux lignes plutôt que coupée. Une lettre fait un peu plus d'une demi-hauteur de large. */
    val roomy = width >= 92 && height >= 92
    val phaseLines = if ((tonight?.moon?.label?.length ?: 15) * 7f * fontScale < width - 14) 1 else 2

    val moonSide = when {
        layout == Layout.MOON -> minOf(width - 16, height - if (roomy) 20 + 16 * fontScale * phaseLines else 12f)
        tonight == null -> minOf(height - 20, width * .36f, 132f)
        layout == Layout.LINE -> minOf(height - 20, width * .3f, 104f)
        else -> HEADER.toFloat()
    }
    val moon = image(moonSide, moonSide) {
        if (tonight == null) placeArt(night.red) else moonArt(night.painter, Sky(Instant.ofEpochMilli(tonight.now), tonight.arc.night.place), night.red)
    }
    val band = tonight?.takeIf { layout == Layout.BAND }?.let { Band(night, it) }

    /** Grand : la nuit de gauche à droite, puis les rendez-vous à venir s'il reste de la hauteur. */
    inner class Band(night: WidgetNight, tonight: Tonight) {
        private val free = this@Sheet.height - 2 * MARGIN - HEADER - GAP - bandHeight(fontScale)
        private val events = tonight.meetings(free - GAP, fontScale)
        val width = this@Sheet.width - 2 * MARGIN

        /** Ce qui reste élargit la bande, assez pour y lire les heures du Soleil. */
        val height = bandHeight(fontScale) + (free - if (events.isEmpty()) 0f else GAP + rowHeight(fontScale) * events.size).coerceIn(0f, 30f)
        val sunHours = height >= bandHeight(fontScale) + 16 * fontScale && tonight.arc.night.kind == NightKind.NORMAL
        val bead = beadWidth(fontScale)
        val scale = BandScale(tonight, width, bead)
        val beads = tonight.beads(scale, bead)
        val art = image(width, height) { bandArt(tonight, beads, scale, night.painter, night.red) }
        val rows = events.map { it to image(artWidth(it), ART) { eventArt(it, tonight, night.painter, night.red) } }
    }

    private fun image(width: Float, height: Float, draw: DrawScope.() -> Unit) = ImageProvider(picture(width, height, density, draw))
}

/** Taille des dessins des rendez-vous, en dp : la voûte de l'ISS est plus large que haute. */
private const val ART = 40f
private fun artWidth(event: NightEvent) = if (event is NightEvent.Station) 60f else ART

private suspend fun widgetNight(context: Context): WidgetNight = withContext(Dispatchers.Default) {
    val settings = SettingsStore(context).settings.first()
    val assets = SkyAssets.of(context)
    val place = settings.spot?.place ?: return@withContext WidgetNight(assets, null, settings.redNight)
    val online = Online(context)
    val now = System.currentTimeMillis()
    // Le widget lit ce que le téléphone a déjà : le réseau est l'affaire de RefreshWorker.
    val clouds = online.lastClouds(place)?.takeIf { now - it.epochMillis < STALE }?.value
    WidgetNight(assets, tonight(assets.catalog, place, now, online.lastOrbit(), clouds), settings.redNight)
}

/** Une séance de Glance ouverte garde ses données : ce compteur lui dit de les relire. */
private val Changes = MutableStateFlow(0)

/** À appeler quand change ce que montre le widget. Sans widget posé, ne fait rien. */
internal suspend fun refreshWidgets(context: Context) {
    Changes.update { it + 1 }
    TonightWidget().updateAll(context)
}

/** Donne au sélecteur de widgets d'Android 15 un aperçu vivant, une fois ; avant, il montre l'image fixe. */
internal suspend fun previewWidget(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
    val receiver = ComponentName(context, TonightReceiver::class.java)
    val known = AppWidgetManager.getInstance(context).installedProviders.firstOrNull { it.provider == receiver } ?: return
    if (known.generatedPreviewCategories != 0) return
    // Refusé s'il est demandé trop souvent : ce sera pour la prochaine ouverture.
    GlanceAppWidgetManager(context).setWidgetPreviews(TonightReceiver::class, intSetOf(AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)).let {}
}

/** Le widget « Ce soir ». */
class TonightReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TonightWidget()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // Une fois par heure, quand le téléphone veille déjà ; KEEP ne repousse pas le travail prévu.
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(HOURLY, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<RefreshWorker>(Duration.ofHours(1)).build())
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WorkManager.getInstance(context).cancelUniqueWork(HOURLY)
    }

    internal companion object {
        const val HOURLY = "widget"
    }
}

class TonightWidget : GlanceAppWidget() {
    /** Chaque chose est posée à son heure : la largeur exacte compte. */
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode: SizeMode.Responsive = SizeMode.Responsive(setOf(DpSize(130.dp, 130.dp), DpSize(250.dp, 110.dp), DpSize(340.dp, 190.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val seen = Changes.value
        val first = painted(context, id)
        provideContent {
            val changes by Changes.collectAsState()
            val night by produceState(first, changes) { if (changes != seen) value = painted(context, id) }
            WidgetContent(night)
        }
    }

    /** Calculé et peint hors du fil principal, pour chaque taille que l'écran d'accueil demande. */
    private suspend fun painted(context: Context, id: GlanceId) = withContext(Dispatchers.Default) {
        widgetNight(context).also { night -> GlanceAppWidgetManager(context).getAppWidgetSizes(id).filter { it != DpSize.Zero }.forEach { night.sheet(it, context) } }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val night = withContext(Dispatchers.Default) { sampleNight(SkyAssets.of(context)).also { night -> previewSizeMode.sizes.forEach { night.sheet(it, context) } } }
        provideContent { WidgetContent(night) }
    }
}

/** Une belle nuit d'hiver à Paris, pour l'aperçu. */
internal fun sampleNight(assets: SkyAssets) =
    WidgetNight(assets, tonight(assets.catalog, Place(48.8566, 2.3522), Instant.parse("2027-01-15T19:40:00Z").toEpochMilli(), null, null), false)

@Composable
internal fun WidgetContent(night: WidgetNight) = GlanceTheme(if (night.red) ColorProviders(RedNightColors) else GlanceTheme.colors) {
    val context = LocalContext.current
    val sheet = night.sheet(LocalSize.current, context)
    val open = if (night.tonight == null) Link.Place else Link.Tonight
    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground().background(GlanceTheme.colors.widgetBackground).cornerRadius(android.R.dimen.system_app_widget_background_radius)
            .clickable(actionStartActivity(open.intent(context))),
        Alignment.Center,
    ) {
        val tonight = night.tonight
        when {
            sheet.layout == Layout.MOON -> Moon(tonight, sheet)
            tonight == null -> NoPlace(sheet)
            sheet.band == null -> Line(night, tonight, sheet)
            else -> Night(night, tonight, sheet, sheet.band)
        }
    }
}

@Composable
private fun MoonArt(sheet: Sheet, tonight: Tonight?) = Image(sheet.moon, tonight?.moon?.label, GlanceModifier.size(sheet.moonSide.dp))

/** Petit : la Lune et sa phase ; seule quand il n'y a pas la place d'écrire. */
@Composable
private fun Moon(tonight: Tonight?, sheet: Sheet) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        MoonArt(sheet, tonight)
        if (sheet.roomy) {
            Label(
                tonight?.moon?.label ?: LocalContext.current.getString(R.string.widget_place), GlanceModifier.padding(start = 6.dp, top = 4.dp, end = 6.dp), 13f, FontWeight.Medium,
                lines = sheet.phaseLines, align = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun NoPlace(sheet: Sheet) {
    val context = LocalContext.current
    Row(GlanceModifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        MoonArt(sheet, null)
        Column(GlanceModifier.defaultWeight().padding(start = 14.dp)) {
            val most = if (sheet.width * .6f < 170 * sheet.fontScale) 17f else 20f
            Label(context.getString(R.string.widget_place), size = fitting(2, sheet.height - 14, most, sheet.fontScale), weight = FontWeight.Medium, lines = 2)
            if (sheet.height >= 90 * sheet.fontScale) Label(context.getString(R.string.widget_place_text), GlanceModifier.padding(top = 2.dp), 14f, color = GlanceTheme.colors.onSurfaceVariant, lines = 3)
        }
    }
}

/** Ce que vaut la nuit, dans la phrase la plus complète qui tienne en `lines` lignes de `width` dp : jamais coupée. */
private fun WidgetNight.phrase(tonight: Tonight, context: Context, size: Float, lines: Int, width: Float): String {
    val metrics = context.resources.displayMetrics
    val paint = TextPaint().apply {
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, metrics)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    val phrases = tonight.phrases(context.resources, assets.catalog)
    // Une marge : l'écran d'accueil peut avoir une police un peu plus large.
    return phrases.firstOrNull { StaticLayout.Builder.obtain(it, 0, it.length, paint, (.94f * width * metrics.density).toInt()).build().lineCount <= lines } ?: phrases.last()
}

/** Moyen : la Lune, ce que vaut la nuit, et le prochain rendez-vous s'il reste de la place. */
@Composable
private fun Line(night: WidgetNight, tonight: Tonight, sheet: Sheet) {
    val context = LocalContext.current
    val fontScale = sheet.fontScale
    Row(GlanceModifier.fillMaxSize().padding(horizontal = MARGIN.dp), verticalAlignment = Alignment.CenterVertically) {
        MoonArt(sheet, tonight)
        Column(GlanceModifier.defaultWeight().padding(start = 12.dp)) {
            val room = sheet.height - 14
            val meeting = room >= 84 * fontScale
            val title = if (meeting) fitting(2, room - 40 * fontScale, 17f, fontScale) else fitting(2, room, 16f, fontScale)
            val lines = if (meeting) 2 else (room / (title * 1.22f * fontScale)).toInt().coerceIn(2, 3)
            Label(night.phrase(tonight, context, title, lines, sheet.width - 2 * MARGIN - sheet.moonSide - 12), size = title, weight = FontWeight.Medium, lines = lines)
            if (meeting) {
                val next = tonight.coming().firstOrNull()
                val target = if (next == null) GlanceModifier else GlanceModifier.clickable(next.visit(context, night))
                Column(target.fillMaxWidth().padding(top = 5.dp)) {
                    if (next == null) Label(context.getString(R.string.widget_quiet), size = 13f, color = GlanceTheme.colors.onSurfaceVariant, lines = 2)
                    else {
                        Label(next.epochMillis.asHour() + "  " + next.title(context.resources, night.assets.catalog), size = 14f, weight = FontWeight.Medium, color = GlanceTheme.colors.primary)
                        Label(next.where(context), size = 13f, color = GlanceTheme.colors.onSurfaceVariant, lines = if (room >= 100 * fontScale) 2 else 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Night(night: WidgetNight, tonight: Tonight, sheet: Sheet, band: Sheet.Band) {
    val context = LocalContext.current
    val catalog = night.assets.catalog
    Column(GlanceModifier.fillMaxSize().padding(horizontal = MARGIN.dp), Alignment.CenterVertically) {
        Row(GlanceModifier.fillMaxWidth().height(HEADER.dp), verticalAlignment = Alignment.CenterVertically) {
            MoonArt(sheet, tonight)
            val title = fitting(2, HEADER - 2f, 16f, sheet.fontScale)
            Label(night.phrase(tonight, context, title, 2, sheet.width - 2 * MARGIN - HEADER - 10), GlanceModifier.defaultWeight().padding(start = 10.dp), title, FontWeight.Medium, lines = 2)
        }
        Spacer(GlanceModifier.height(GAP.dp))
        BandArt(night, tonight, band)
        if (band.rows.isNotEmpty()) Spacer(GlanceModifier.height(GAP.dp))
        for ((event, art) in band.rows) {
            Row(GlanceModifier.fillMaxWidth().height(rowHeight(sheet.fontScale).dp).clickable(event.visit(context, night)), verticalAlignment = Alignment.CenterVertically) {
                Box(GlanceModifier.width(60.dp), Alignment.Center) { Image(art, null, GlanceModifier.size(artWidth(event).dp, ART.dp)) }
                Column(GlanceModifier.defaultWeight().padding(start = 10.dp)) {
                    Label(event.epochMillis.asHour() + "  " + event.title(context.resources, catalog), size = 15f, weight = FontWeight.Medium)
                    Label(event.where(context), size = 13f, color = GlanceTheme.colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun BandArt(night: WidgetNight, tonight: Tonight, band: Sheet.Band) {
    val context = LocalContext.current
    val ink = ColorProvider(if (night.red) Color.Red else Color.White)
    Box(GlanceModifier.size(band.width.dp, band.height.dp).cornerRadius(android.R.dimen.system_app_widget_inner_radius)) {
        Image(band.art, null, GlanceModifier.fillMaxSize(), ContentScale.FillBounds)
        // Le coucher et le lever du Soleil, sur les collines.
        if (band.sunHours) {
            Row(GlanceModifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
                Label(context.getString(R.string.widget_sunset, tonight.arc.start.asHour()), GlanceModifier.defaultWeight(), 11f, color = ink)
                Label(context.getString(R.string.widget_sunrise, tonight.arc.end.asHour()), size = 11f, color = ink)
            }
        }
        for (event in band.beads) {
            // Posé à son heure exacte par la marge de gauche.
            Box(GlanceModifier.padding(start = (band.scale.x(event.epochMillis) - band.bead / 2).dp)) {
                Column(
                    GlanceModifier.width(band.bead.dp).height(band.height.dp).padding(top = (PEARL_TOP + PEARL + 3).dp).clickable(event.visit(context, night))
                        .semantics { contentDescription = context.getString(R.string.widget_event, event.title(context.resources, night.assets.catalog), event.epochMillis.asHour()) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Label(event.shortName(context, night), size = 12f, weight = FontWeight.Medium, color = ink, align = TextAlign.Center)
                    Label(event.epochMillis.asHour(), size = 12f, color = ink, align = TextAlign.Center)
                }
            }
        }
    }
}

private fun NightEvent.shortName(context: Context, night: WidgetNight) = when (this) {
    is NightEvent.Best -> title(context.resources, night.assets.catalog)
    is NightEvent.MoonRise, is NightEvent.MoonSet -> context.getString(R.string.widget_moon)
    is NightEvent.Station -> "ISS"
    is NightEvent.Meteors -> peak.shower.label
}

/** Où regarder, en une ligne. */
private fun NightEvent.where(context: Context) =
    if (this is NightEvent.Station) context.getString(R.string.iss_pass, durationText(sight.duration), altitude.roundToInt(), heading(azimuth)) else text(context.resources)

private fun NightEvent.visit(context: Context, night: WidgetNight) = actionStartActivity(Link.Visit(target(night.assets.catalog), epochMillis).intent(context))

@Composable
private fun Label(
    text: String, modifier: GlanceModifier = GlanceModifier, size: Float, weight: FontWeight = FontWeight.Normal, color: ColorProvider = GlanceTheme.colors.onSurface, lines: Int = 1,
    align: TextAlign = TextAlign.Start,
) = Text(text, modifier, TextStyle(color, size.sp, weight, textAlign = align), lines)
