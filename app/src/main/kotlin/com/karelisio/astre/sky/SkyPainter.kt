package com.karelisio.astre.sky

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.core.graphics.withRotation
import androidx.core.graphics.withSave
import com.karelisio.astre.R
import com.karelisio.astre.astro.Catalog
import com.karelisio.astre.astro.LOWEST_PASS
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.data.Layer
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Tout ce que le ciel charge ou calcule une fois. Long : hors du fil principal. */
class SkyAssets(context: Context) {
    val catalog = Catalog(context.assets::open)
    val relief = Relief()
    val atmosphere = Atmosphere()
    internal val milkyWay: Bitmap = context.assets.open("voie_lactee.webp").use(BitmapFactory::decodeStream)

    /** Nom à écrire à côté de chaque étoile : nom propre, sinon désignation ; null pour un simple numéro de catalogue. */
    internal val starNames = Array(catalog.size) { catalog.properName(it) ?: catalog.designation(it).takeUnless { name -> name.startsWith("HR ") } }
    internal val isProper = BooleanArray(catalog.size) { catalog.properName(it) != null }
    internal val constellationNames = Array(catalog.constellations.size) { catalog.constellations[it].name.uppercase() }
    internal val grounds = arrayOf("lune", "mars", "mercure").associateWith { context.assets.open("$it.webp").use(BitmapFactory::decodeStream) }

    /** Texture des montagnes, prête à être lue par le fond. */
    internal val ridges = floatShader(relief.heights, Relief.SIZE, Shader.TileMode.REPEAT)
    internal val tracings = catalog.constellations.map { Tracing(it.lines, catalog::separation) }
    internal val font: Typeface = context.resources.getFont(R.font.jost)

    companion object {
        private var shared: SkyAssets? = null

        /** Longs à lire et lourds : les mêmes pour l'appli et son widget. Hors du fil principal. */
        @Synchronized
        fun of(context: Context) = shared ?: SkyAssets(context.applicationContext).also { shared = it }
    }
}

/** L'or de l'icône. */
internal const val GOLD = 0xFFD98A

/** Blanc chaud : la lumière du Soleil sur les panneaux de l'ISS. */
internal const val STATION = 0xFFF0CC

/** Magnitude des étoiles les plus faibles montrées sur l'image de l'appareil photo, même quand le ciel est trop clair pour en voir. */
private const val CITY_SKY = 4.2f

private val Cardinals = arrayOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")

// Teintes perçues à l'œil nu ou au télescope, dans l'ordre de SolarBody.
private val BodyColors = intArrayOf(0xFFF1C4, 0xF4EFE2, 0xD9C3AE, 0xFFF3D2, 0xFF8658, 0xF6DDB4, 0xEFCB86, 0xA6E8E4, 0x82A6FF)

/** Teinte opaque d'un astre, telle que le ciel la montre ; bleu des tracés pour une constellation. */
internal fun vividColor(target: Target, catalog: Catalog): Int = 0xFF000000.toInt() or when (target) {
    is Target.Body -> BodyColors[target.index]
    is Target.Star -> vivid(catalog.color[target.index])
    is Target.Figure -> 0xA9BCF5
    Target.Iss -> STATION
}

/** Pôle nord de Saturne (équatorial J2000, UAI) : l'axe des anneaux. */
private val SaturnPole = floatArrayOf(.0853f, .0732f, .9937f)

/**
 * Dessine le ciel. À refaire quand la densité, la taille de police, la nuit rouge ou les animations changent.
 * `covered` : zones de l'écran prises par l'habillage, en pixels, lues à chaque image : aucun nom n'y est écrit.
 */
class SkyPainter(
    private val assets: SkyAssets,
    density: Density,
    private val red: Boolean,
    private val animate: Boolean,
    val covered: Array<Rect?> = arrayOfNulls(3),
) {
    private val catalog = assets.catalog
    private val dp = density.density
    private val fontScale = density.fontScale
    val mesh = SkyMesh(catalog, assets.relief, dp, red)

    private val trail = Trail(dp, red)

    /** Constellation au centre de l'écran, ou -1. Quand elle y reste, elle se trace. */
    var focus = -1
    private val gaze = Focus()

    /** Poids de la Lune et des planètes, et de l'ISS : voir [SkyState.wander]. */
    var wander = 1f
    var orbiting = 1f

    /** Astre parti vers sa fiche, et ce qu'il en reste dans le ciel, de 0 à 1. */
    var gone: Target? = null
    var left = 1f

    /** Astre choisi, entouré d'un repère. */
    var selected: Target? = null
        set(value) {
            if (value != field) settle = if (animate) 0f else 1f
            field = value
        }

    /** Passage de l'ISS à tracer, ou null. */
    var pass by trail::pass

    /** Couches à cacher, sauf pour l'astre choisi ; un changement se fait en fondu. */
    var hidden: Set<Layer> = emptySet()
    private val shown = FloatArray(Layer.entries.size)

    /** L'astre choisi est dans le viseur du guidage, qui le nomme déjà : son nom s'efface. */
    var aimed = false
    private var settle = 0f // du repère qui arrive (0) au repère posé (1)
    private val spikes = FloatArray(16)

    private val background = RuntimeShader(SKY_SHADER)
    private val backgroundPaint = Paint()
    private var light: BitmapShader? = null
    private val starPaint = haloPaint()
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 1.1f * dp
    }
    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private val starText = density.text(500, 12.5.sp)
    private val bodyText = density.text(600, 14.sp)
    private val constellationText = density.text(500, 11.sp).apply { letterSpacing = .2f }
    private val cardinalText = density.text(600, 19.sp).apply { textAlign = Paint.Align.CENTER }
    private val halfCardinalText = density.text(600, 12.sp).apply { textAlign = Paint.Align.CENTER }

    private val bodyNames = Array(SolarBody.entries.size) { SolarBody.entries[it].label }
    /** Côté où est écrit le nom d'une étoile : rang dans [SideX] et [SideY], négatif quand il s'efface pour en changer. */
    private val sides = IntArray(catalog.size)

    /** Noms qu'aucun côté ne sauve d'un trait : le trait s'ouvre alors sous eux, de 0 à 1 dans [cut], par les zones [gaps] de l'image d'avant. */
    private val struck = BooleanArray(catalog.size)
    private val cut = FloatArray(catalog.size)
    private val gaps = FloatArray(4 * 8)
    private var gapCount = 0

    /** Longueur de traits sous le nom, du côté que [freeSide] vient de choisir. */
    private var least = 0f
    private var nameX = 0f
    private var nameY = 0f
    private var round = 0
    private val starWidths = FloatArray(catalog.size) // mesurées à la première apparition
    private val bodyWidths = FloatArray(bodyNames.size) { bodyText.measureText(bodyNames[it]) }
    private val constellationWidths = FloatArray(assets.constellationNames.size) { constellationText.measureText(assets.constellationNames[it]) }
    private val hourText = density.text(500, 12.sp)
    private val stationId = catalog.size + bodyNames.size + constellationWidths.size + Cardinals.size
    private val stationWidth = bodyText.measureText("ISS")
    private val labels = Labels(stationId + 3, 5 * dp, animate)

    private val polaris = assets.starNames.indexOf("Étoile polaire")
    private val glow = FloatArray(constellationWidths.size)

    /** Depuis combien de secondes chaque constellation se trace. */
    private val traced = FloatArray(glow.size)
    private val pen = FloatArray(4 * 64)
    private val ripple = FloatArray(3)
    private val wavePaint = Paint().apply { blendMode = BlendMode.PLUS }
    private val waveMatrix = Matrix()
    private val waveShader = RadialGradient(
        0f, 0f, 1f, intArrayOf(0, shade(if (red) 0xFF0000 else 0x5C7CFF, .10f), shade(if (red) 0xFF0000 else GOLD, .38f), shade(if (red) 0xFF0000 else 0xFFF6E4, .95f), shade(if (red) 0xFF0000 else GOLD, .3f), 0),
        floatArrayOf(.45f, .78f, .915f, .945f, .965f, 1f), Shader.TileMode.CLAMP,
    )
    private val sun = FloatArray(3)
    private val moon = FloatArray(3)
    private val moonLight = FloatArray(3)
    private val toMoon = FloatArray(9)
    private val bodyX = FloatArray(bodyNames.size)
    private val bodyY = FloatArray(bodyNames.size)
    private val bodyRadius = FloatArray(bodyNames.size)
    private val bodyAlpha = FloatArray(bodyNames.size)

    /** Ce qu'en laissent voir le relief et le jour, puis ce qu'il en reste pendant un long voyage ou un départ vers sa fiche : [bodyAlpha] est leur produit. */
    private val bodyClear = FloatArray(bodyNames.size)
    private val bodyThere = FloatArray(bodyNames.size)
    private var stationX = 0f
    private var stationY = 0f
    private var stationAlpha = 0f
    private var stationThere = 1f
    private val ticks = FloatArray(4 * 144)
    private var lastNanos = 0L

    /** Rayon de l'ombre qui détache les noms de ce qui passe dessous ; nul le jour, où elle les noircirait. */
    private var shadow = 0f

    init {
        background.setInputBuffer("relief", assets.ridges)
        background.setInputBuffer(
            "milkyWay",
            BitmapShader(assets.milkyWay, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR },
        )
        val ground = assets.grounds.getValue("lune")
        background.setInputBuffer("ground", BitmapShader(ground, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
        background.setFloatUniform("groundSize", ground.width.toFloat(), ground.height.toFloat())
        background.setFloatUniform("red", if (red) 1f else 0f)
    }

    internal fun fits(density: Density, red: Boolean, animate: Boolean) = density.density == dp && density.fontScale == fontScale && red == this.red && animate == this.animate

    /** Le ciel tel que le montre l'écran. */
    fun draw(canvas: Canvas, state: SkyState) {
        focus = state.aim.constellation
        selected = state.selection
        // L'astre vient d'être trouvé : l'onde part de lui.
        if (state.locked && !aimed && animate) mesh.wave.start(state.direction[0], state.direction[1], state.direction[2])
        aimed = state.locked
        pass = state.pass
        wander = state.wander
        mesh.peopled = state.peopled
        orbiting = state.orbiting
        mesh.sweep = if (animate) state.spin * EXPOSURE else 0f
        draw(canvas, state.view, state.ephemeris, state.shownPlace, state.epochMillis, state.frameNanos, state.immersion.amount, state.skyMillis)
    }

    /**
     * `nanos` : horloge des images, pour les animations. `image` : de 0, tout dessiner, à 1, ne rien peindre sous les tracés, posés sur
     * l'image de l'appareil photo ; ils s'y montrent même en plein jour. `skyMillis` : voir [SkyState]. La vue doit avoir la taille du
     * canevas.
     */
    fun draw(canvas: Canvas, view: Viewpoint, ephemeris: Ephemeris, place: Place, epochMillis: Long, nanos: Long, image: Float = 0f, skyMillis: Long = epochMillis) {
        val seconds = ((nanos - lastNanos) / 1e9f).coerceIn(0f, .1f)
        val ease = if (animate && lastNanos != 0L) 1 - exp(-seconds / .12f) else 1f
        lastNanos = nanos
        for (i in shown.indices) {
            val goal = if (Layer.entries[i] in hidden) 0f else 1f
            shown[i] += (goal - shown[i]) * ease
            if (abs(goal - shown[i]) < .004f) shown[i] = goal
        }
        mesh.land = shown[Layer.LAND.ordinal]
        val sky = ephemeris.sky
        sky.orient(skyMillis, place)
        // Parti vers sa fiche, l'astre laisse sa place vide.
        mesh.gone = (gone as? Target.Star)?.index ?: -1
        mesh.left = left
        val faintest = ephemeris.faintest + (CITY_SKY - ephemeris.faintest).coerceAtLeast(0f) * image
        mesh.open = image > .5f
        mesh.aim(view, sky, faintest)
        // De nuit 1 ; en plein jour, constellations et planètes restent devinées.
        val ghost = ((faintest + 1) / 4).coerceIn(.34f, 1f)
        locateBodies(view, sky, faintest, ghost)
        val moonIndex = SolarBody.MOON.ordinal
        // L'horloge du scintillement repart toutes les heures : au-delà, un Float perdrait en finesse.
        val clock = if (animate) nanos % 3_600_000_000_000 / 1e9f else -1f
        mesh.prepare(view, sky, clock, bodyX[moonIndex], bodyY[moonIndex], if (bodyAlpha[moonIndex] > 0) bodyRadius[moonIndex] else 0f)
        for (i in moonIndex + 1 until bodyNames.size) {
            mesh.streak(view, sky.directions[3 * i], sky.directions[3 * i + 1], sky.directions[3 * i + 2], bodyX[i], bodyY[i], bodyRadius[i] * 2.4f, bodyAlpha[i], if (red) 0xFF0000 else BodyColors[i])
            mesh.add(bodyX[i], bodyY[i], bodyRadius[i] * 6, if (red) 0xFF0000 else BodyColors[i], bodyAlpha[i] * .75f)
        }
        val lit = locateStation(view, sky, epochMillis)
        if (lit) {
            val shine = dp * (17 - 2.2f * sky.iss.magnitude) * (1 + .1f * mesh.zoom)
            mesh.add(stationX, stationY, shine, if (red) 0xFF0000 else STATION, stationThere)
            mesh.add(stationX, stationY, 2.4f * shine, if (red) 0xFF0000 else STATION, .35f * stationThere)
        }
        if (image < 1) drawBackground(canvas, view, ephemeris, image)
        if (mesh.wave.running) {
            mesh.wave.advance(seconds)
            if (image > 0) drawWave(canvas, view, image)
        }
        canvas.withSave {
            for (i in 0 until gapCount step 4) clipOutRect(gaps[i], gaps[i + 1], gaps[i + 2], gaps[i + 3])
            drawLines(this, view, seconds, ghost, image)
        }
        gapCount = 0
        if (Layer.STATION in hidden && selected != Target.Iss) trail.pass = null
        trail.draw(canvas, view, epochMillis, seconds, ghost, animate)
        val streaks = mesh.streaks
        if (streaks.count > 0) canvas.drawVertices(
            Canvas.VertexMode.TRIANGLES, 12 * streaks.count, streaks.vertices, 0, streaks.texture, 0, streaks.colors, 0, null, 0, 0, starPaint,
        )
        canvas.drawVertices(
            Canvas.VertexMode.TRIANGLES, 6 * mesh.triangles, mesh.vertices, 0, mesh.texture, 0, mesh.colors, 0, null, 0, 0, starPaint,
        )
        drawBodies(canvas, view, sky, image)
        if (stationAlpha > 0 && !lit) {
            ringPaint.color = shade(if (red) 0xFF0000 else 0xE9EDFF, .8f * stationAlpha)
            ringPaint.strokeWidth = 1.4f * dp
            canvas.drawCircle(stationX, stationY, 4 * dp, ringPaint)
        }
        drawMark(canvas, view, sky, seconds, nanos)
        shadow = if (ghost < .6f) 0f else (3 + 2 * image) * dp
        labels.begin(seconds)
        round++
        for (i in covered.indices) covered[i]?.let { labels.reserve(it.left, it.top, it.right, it.bottom) }
        drawHorizon(canvas, view, image)
        drawLabels(canvas, view, sky, ghost)
    }

    private fun locateBodies(view: Viewpoint, sky: Sky, faintest: Float, ghost: Float) {
        val moonIndex = SolarBody.MOON.ordinal
        val away = (gone as? Target.Body)?.index ?: -1
        for (i in bodyNames.indices) {
            val x = sky.directions[3 * i]
            val y = sky.directions[3 * i + 1]
            val z = sky.directions[3 * i + 2]
            val east = sky.matrix[0] * x + sky.matrix[1] * y + sky.matrix[2] * z
            val north = sky.matrix[3] * x + sky.matrix[4] * y + sky.matrix[5] * z
            val up = sky.matrix[6] * x + sky.matrix[7] * y + sky.matrix[8] * z
            if (i <= moonIndex) {
                val out = if (i == 0) sun else moon
                out[0] = east
                out[1] = north
                out[2] = up
            }
            val real = sky.diameter[i] / 2 * view.pixelsPerDegree
            val magnitude = sky.magnitude[i]
            // Les planètes sont grossies, d'autant plus qu'elles sont brillantes, jusqu'à ce que le zoom les montre en vrai.
            val least = if (i == 0) 9f else if (i == moonIndex) 11f else (2.9f - .42f * magnitude).coerceIn(1.5f, 4.6f) * (1 + .1f * mesh.zoom)
            bodyRadius[i] = max(real, least * dp) * (if (i == moonIndex) wander.coerceAtLeast(.001f) else 1f) * if (i == away) left.coerceAtLeast(.001f) else 1f
            // Uranus et Neptune n'apparaissent qu'en zoomant.
            val seen = ((max(faintest, mesh.limit) + 1.6f * mesh.zoom - magnitude) / 1.5f).coerceIn(if (magnitude < 4) ghost else 0f, 1f)
            // Un astre caché par le relief ne transparaît pas derrière les commandes.
            val clear = mesh.clearance(sky.matrix, x, y, z, up)
            if (view.project(east, north, up) && (clear > .5f || !isCovered(view.x, view.y))) {
                bodyX[i] = view.x
                bodyY[i] = view.y
                bodyClear[i] = clear * if (i <= moonIndex) 1f else seen
                bodyThere[i] = (if (i == 0) 1f else wander) * if (i == away) left else 1f
                bodyAlpha[i] = bodyClear[i] * bodyThere[i]
            } else {
                bodyAlpha[i] = 0f
            }
        }
    }

    /** Place l'ISS sur l'écran. Vrai si on la voit briller ; sinon elle est dans l'ombre, ou dans un ciel trop clair. */
    private fun locateStation(view: Viewpoint, sky: Sky, epochMillis: Long): Boolean {
        stationAlpha = 0f
        if (Layer.STATION in hidden && selected != Target.Iss) return false
        val (east, north, up) = sky.iss.direction
        // Sous l'horizon, l'ISS n'est nulle part.
        stationThere = orbiting * if (gone == Target.Iss) left else 1f
        stationAlpha = if (up > 0 && view.project(east, north, up)) stationThere * mesh.clearance(sky.matrix, sky.station[0], sky.station[1], sky.station[2], up) else 0f
        if (stationAlpha == 0f) return false
        stationX = view.x
        stationY = view.y
        return sky.iss.lit && sky.iss.sunAltitude < 0 && (trail.pass?.isVisible(epochMillis) != false || sky.iss.altitude < LOWEST_PASS)
    }

    private fun isCovered(x: Float, y: Float): Boolean {
        for (i in covered.indices) covered[i]?.let { if (x > it.left && x < it.right && y > it.top && y < it.bottom) return true }
        return false
    }

    private fun drawBackground(canvas: Canvas, view: Viewpoint, ephemeris: Ephemeris, image: Float) {
        val moonIndex = SolarBody.MOON.ordinal
        // Direction de la Lune vers le Soleil : la phase vient de la fraction éclairée, le côté éclairé de la position du Soleil.
        val along = sun[0] * moon[0] + sun[1] * moon[1] + sun[2] * moon[2]
        val across = sqrt((1 - along * along).coerceAtLeast(1e-9f))
        val phase = 2 * ephemeris.sky.illumination[moonIndex] - 1
        val side = sqrt((1 - phase * phase).coerceAtLeast(0f))
        for (i in 0 until 3) moonLight[i] = side * (sun[i] - along * moon[i]) / across - phase * moon[i]

        val pixel = 1 / view.pixelsPerDegree / DEGREES
        val dark = ((ephemeris.faintest - 3.8f) / 2.6f).coerceIn(0f, 1f)
        val day = ((ephemeris.sunAltitude + 5) / 12).coerceIn(0f, 1f)
        background.setFloatUniform("center", view.centerX, view.centerY)
        background.setFloatUniform("scale", view.scale)
        background.setFloatUniform("bend", view.bend)
        background.setFloatUniform("toSky", view.axes)
        background.setFloatUniform("toEquator", mesh.camera)
        background.setFloatUniform("sun", sun)
        background.setFloatUniform("sunTint", ephemeris.sunTint)
        background.setFloatUniform("sunRadius", bodyRadius[0] * pixel)
        background.setFloatUniform("moon", moon)
        background.setFloatUniform("moonLight", moonLight)
        ephemeris.sky.globe(SolarBody.MOON, toMoon)
        background.setFloatUniform("moonFrame", toMoon)
        background.setFloatUniform("moonTint", ephemeris.moonTint)
        background.setFloatUniform("moonRadius", bodyRadius[moonIndex] * pixel)
        background.setFloatUniform("moonGlow", ephemeris.sky.illumination[moonIndex] * (1 - day) * (view.field / 24).coerceIn(.2f, 1f) * wander)
        background.setFloatUniform("dark", dark * dark * shown[Layer.MILKY_WAY.ordinal] * mesh.peopled * mesh.peopled)
        background.setFloatUniform("land", shown[Layer.LAND.ordinal])
        background.setFloatUniform("day", day * day)
        val wave = mesh.wave
        if (wave.running) for (i in 0 until 3) ripple[i] = view.axes[3 * i] * wave.center[0] + view.axes[3 * i + 1] * wave.center[1] + view.axes[3 * i + 2] * wave.center[2]
        background.setFloatUniform("wave", ripple)
        background.setFloatUniform("crest", if (wave.running) wave.radius else 0f, wave.width, if (wave.running) wave.light else 0f, wave.push)
        if (light !== ephemeris.light) {
            light = ephemeris.light
            background.setInputBuffer("light", ephemeris.light)
        }
        backgroundPaint.shader = background
        backgroundPaint.alpha = (255 * (1 - image)).toInt()
        canvas.drawPaint(backgroundPaint)
    }

    private fun drawLines(canvas: Canvas, view: Viewpoint, seconds: Float, ghost: Float, image: Float) {
        val ink = if (red) 0xE00000 else if (ghost < .6f) 0xFFFFFF else if (image > .5f) 0xD6E0FF else 0xA9BCF5
        val figure = (selected as? Target.Figure)?.index ?: -1
        val risen = ((mesh.peopled - .66f) / .34f).coerceIn(0f, 1f)
        // Quand la voûte file, les figures s'effacent derrière le filé ; elles se retracent à l'arrivée.
        val calm = 1 - ((abs(mesh.sweep) - .02f) / .1f).coerceIn(0f, 1f)
        gaze.advance(if (calm < 1) -1 else focus, if (animate) seconds else 10f)
        val chosen = if (figure >= 0) figure else gaze.current
        for (c in glow.indices) {
            val goal = if (c == chosen) 1f else 0f
            glow[c] = if (!animate) goal else glow[c] + (goal - glow[c]) * (1 - exp(-seconds / if (goal > glow[c]) .14f else .32f))
            if (glow[c] < .02f) traced[c] = 0f
            val constellation = catalog.constellations[c]
            val kept = if (figure == c) 1f else shown[Layer.LINES.ordinal]
            val strength = kept * rankStrength(constellation.rank) * ghost * (.27f + .33f * image) * (.25f + .75f * calm) * risen
            if (strength > .01f) {
                if (image > 0) shadeLines(canvas, mesh.lines, 4 * mesh.starts[c], 4 * mesh.visible[c], strength * image)
                linePaint.color = shade(ink, strength)
                canvas.drawLines(mesh.lines, 4 * mesh.starts[c], 4 * mesh.visible[c], linePaint)
                linePaint.color = shade(ink, strength * .4f)
                canvas.drawLines(mesh.lines, 4 * (mesh.starts[c + 1] - mesh.buried[c]), 4 * mesh.buried[c], linePaint)
            }
            if (c == chosen) traced[c] += if (animate) seconds else 60f
            val lit = kept * glow[c] * ghost * risen * if ((gone as? Target.Figure)?.index == c) left else 1f
            if (lit > .01f) trace(canvas, view, c, lit, image, if (red) 0xFF0000 else if (figure == c) GOLD else 0xC6D3FF)
        }
    }

    /** La figure qui se trace : traits lumineux jusqu'à la plume, étoiles qui s'allument quand elle les atteint. */
    private fun trace(canvas: Canvas, view: Viewpoint, c: Int, strength: Float, image: Float, ink: Int) {
        val tracing = assets.tracings[c]
        val time = traced[c] / traceSeconds(tracing)
        val first = mesh.starts[c]
        val last = mesh.starts[c + 1] - mesh.buried[c]
        drawTrace(canvas, tracing, time, first, first + mesh.visible[c], strength, image, ink)
        drawTrace(canvas, tracing, time, last, mesh.starts[c + 1], .4f * strength, image, ink)
        for (i in tracing.stars.indices) {
            val since = (time - tracing.reached[i]) * traceSeconds(tracing)
            if (since !in 0f..1.2f) continue
            val star = tracing.stars[i]
            if (!mesh.locate(view, star)) continue
            // L'éclat monte d'un coup et retombe doucement.
            val flash = strength * (since / .05f).coerceAtMost(1f) * exp(-since / .3f)
            val size = (26 - 3.2f * catalog.magnitude[star].coerceIn(0f, 5f)) * dp
            mesh.add(mesh.foundX, mesh.foundY, size * (.75f + .5f * flash), if (red) 0xFF0000 else 0xFFF3D9, flash)
        }
    }

    private fun drawTrace(canvas: Canvas, tracing: Tracing, time: Float, from: Int, until: Int, strength: Float, image: Float, ink: Int) {
        var count = 0
        for (slot in from until until) {
            val link = mesh.links[slot]
            val share = tracing.share(link, time)
            if (share == 0f || count == pen.size) continue
            val back = if (tracing.backward[link]) 2 else 0
            val x = mesh.lines[4 * slot + back]
            val y = mesh.lines[4 * slot + back + 1]
            val headX = x + (mesh.lines[4 * slot + 2 - back] - x) * share
            val headY = y + (mesh.lines[4 * slot + 3 - back] - y) * share
            pen[count++] = x
            pen[count++] = y
            pen[count++] = headX
            pen[count++] = headY
            // Une lueur autour du trait, de la texture des étoiles : elle se fond dans le ciel.
            mesh.streaks.add(x, y, .34f * strength, headX, headY, .34f * strength, 7 * dp, ink)
            if (share < 1) mesh.add(headX, headY, 13 * dp, if (red) 0xFF0000 else 0xFFF3D9, .9f * strength)
        }
        if (count == 0) return
        if (image > 0) shadeLines(canvas, pen, 0, count, strength * image)
        linePaint.strokeWidth = 1.3f * dp
        linePaint.color = shade(ink, .66f * strength)
        canvas.drawLines(pen, 0, count, linePaint)
        linePaint.strokeWidth = 1.1f * dp
    }

    /** Sur l'image de l'appareil photo, il n'y a pas de fond à soulever : l'onde est un anneau de lumière. */
    private fun drawWave(canvas: Canvas, view: Viewpoint, image: Float) {
        val wave = mesh.wave
        if (!view.project(wave.center[0], wave.center[1], wave.center[2])) return
        val angle = min(wave.radius + wave.width, 1.4f)
        val radius = view.scale * sin(angle) / (view.bend + cos(angle)).coerceAtLeast(.1f)
        waveMatrix.setScale(radius, radius)
        waveMatrix.postTranslate(view.x, view.y)
        waveShader.setLocalMatrix(waveMatrix)
        wavePaint.shader = waveShader
        wavePaint.alpha = (255 * wave.light * image).toInt()
        canvas.drawCircle(view.x, view.y, radius, wavePaint)
    }

    /** Un liseré sombre détache les traits d'une image claire. */
    private fun shadeLines(canvas: Canvas, lines: FloatArray, from: Int, count: Int, strength: Float) {
        linePaint.color = shade(0, .42f * strength)
        linePaint.strokeWidth = 3.6f * dp
        canvas.drawLines(lines, from, count, linePaint)
        linePaint.strokeWidth = 1.1f * dp
    }

    /** Les constellations discrètes n'arrivent qu'en zoomant. */
    private fun rankStrength(rank: Int) = when (rank) {
        1 -> 1f
        2 -> ((mesh.zoom - .7f) / .4f).coerceIn(0f, 1f)
        else -> ((mesh.zoom - 1.3f) / .4f).coerceIn(0f, 1f)
    }

    private fun drawBodies(canvas: Canvas, view: Viewpoint, sky: Sky, image: Float) {
        for (i in bodyNames.indices) {
            if (bodyAlpha[i] < .01f) continue
            val radius = bodyRadius[i]
            if (i < SolarBody.MERCURY.ordinal) {
                // Le fond dessine le Soleil et la Lune ; sous l'horizon, il n'en reste que le contour. Sur l'image, il entoure les vrais.
                if (image > 0) {
                    ringPaint.color = shade(0, .4f * image * bodyAlpha[i])
                    ringPaint.strokeWidth = 4.5f * dp
                    canvas.drawCircle(bodyX[i], bodyY[i], radius + 4 * dp * image, ringPaint)
                }
                ringPaint.color = shade(if (red) 0xFF0000 else BodyColors[i], max(.5f * (1 - bodyClear[i]), image * bodyClear[i]) * bodyThere[i])
                ringPaint.strokeWidth = (1 + image) * dp
                canvas.drawCircle(bodyX[i], bodyY[i], radius + 4 * dp * image, ringPaint)
                continue
            }
            val color = shade(if (red) 0xFF0000 else BodyColors[i], bodyAlpha[i])
            discPaint.color = color
            canvas.drawCircle(bodyX[i], bodyY[i], radius, discPaint)
            if (i == SolarBody.SATURN.ordinal) {
                val x = sky.directions[3 * i] + .01f * SaturnPole[0]
                val y = sky.directions[3 * i + 1] + .01f * SaturnPole[1]
                val z = sky.directions[3 * i + 2] + .01f * SaturnPole[2]
                val c = mesh.camera
                val k = view.scale / (view.bend + c[6] * x + c[7] * y + c[8] * z)
                val toPoleX = view.centerX + k * (c[0] * x + c[1] * y + c[2] * z) - bodyX[i]
                val toPoleY = view.centerY - k * (c[3] * x + c[4] * y + c[5] * z) - bodyY[i]
                // Anneaux A et B, de 1,5 à 2,3 rayons.
                val flat = 1.9f * radius * sin(abs(sky.ringTilt) / DEGREES)
                ringPaint.color = color
                ringPaint.strokeWidth = .5f * radius
                canvas.withRotation(atan2(toPoleY, toPoleX) * DEGREES + 90, bodyX[i], bodyY[i]) {
                    canvas.drawOval(bodyX[i] - 1.9f * radius, bodyY[i] - flat, bodyX[i] + 1.9f * radius, bodyY[i] + flat, ringPaint)
                }
            }
        }
    }

    /** Repère de l'astre choisi : quatre éclats de lumière convergent, dans un anneau rompu qui tourne lentement. */
    private fun drawMark(canvas: Canvas, view: Viewpoint, sky: Sky, seconds: Float, nanos: Long) {
        val target = selected ?: return
        settle += (1 - settle) * (1 - exp(-seconds / .16f))
        if (target is Target.Figure || !locate(view, sky, target)) return
        val x = spotX
        val y = spotY
        val body = spotRadius
        val inner = body + (7 + 26 * (1 - settle)) * dp
        val ink = if (red) 0xFF0000 else GOLD
        for (i in 0 until 4) {
            val c = if (i == 0) 1f else if (i == 2) -1f else 0f
            val s = if (i == 1) 1f else if (i == 3) -1f else 0f
            spikes[4 * i] = x + inner * c
            spikes[4 * i + 1] = y + inner * s
            spikes[4 * i + 2] = x + (inner + 11 * dp) * c
            spikes[4 * i + 3] = y + (inner + 11 * dp) * s
        }
        linePaint.color = shade(ink, .95f * settle)
        linePaint.strokeWidth = 1.8f * dp
        canvas.drawLines(spikes, linePaint)
        linePaint.strokeWidth = 1.1f * dp
        val turn = (if (animate) nanos % 36_000_000_000 / 1e8f else 0f) + 120 * (1 - settle)
        ringPaint.color = shade(ink, .6f * settle)
        ringPaint.strokeWidth = 1.2f * dp
        val ring = inner + 4 * dp
        for (i in 0 until 4) canvas.drawArc(x - ring, y - ring, x + ring, y + ring, turn + 90 * i + 14, 52f, false, ringPaint)
    }

    /** Place d'un astre sur l'écran, et son rayon, tels que [locate] vient de les trouver. */
    var spotX = 0f
        private set
    var spotY = 0f
        private set
    var spotRadius = 0f
        private set

    /** Cherche un astre selon la dernière image dessinée ; faux s'il est derrière ou caché. Pour une constellation, le rayon de sa figure. */
    fun locate(view: Viewpoint, sky: Sky, target: Target): Boolean {
        when (target) {
            is Target.Figure -> {
                if (!view.project(sky, catalog.centers, target.index)) return false
                spotRadius = 0f
                val x = view.x
                val y = view.y
                for (star in assets.tracings[target.index].stars) if (mesh.locate(view, star)) spotRadius = max(spotRadius, max(abs(mesh.foundX - x), abs(mesh.foundY - y)))
                spotX = x
                spotY = y
                return true
            }
            is Target.Body -> {
                if (bodyAlpha[target.index] <= 0f && target != gone) return false
                spotX = bodyX[target.index]
                spotY = bodyY[target.index]
                spotRadius = bodyRadius[target.index] * if (target.body == SolarBody.SATURN) 1.8f else 1f
            }
            is Target.Star -> {
                if (!view.project(sky, catalog.directions, target.index)) return false
                spotX = view.x
                spotY = view.y
                spotRadius = markBody(catalog.magnitude[target.index]) * dp
            }
            Target.Iss -> {
                if (stationAlpha <= 0f && target != gone) return false
                spotX = stationX
                spotY = stationY
                spotRadius = 5 * dp
            }
        }
        return true
    }

    /** L'astre affiché sous un doigt, ou null : un nom d'abord, puis l'astre le plus remarquable à portée. Selon la dernière image dessinée. */
    fun pick(view: Viewpoint, sky: Sky, x: Float, y: Float): Target? {
        val name = labels.at(x, y)
        if (name in 0 until catalog.size) return Target.Star(name)
        if (name == stationId || stationAlpha > 0 && hypot(stationX - x, stationY - y) < 24 * dp) return Target.Iss
        val other = name - catalog.size
        if (name >= 0 && other < bodyNames.size) return Target.Body(SolarBody.entries[other])
        if (other >= bodyNames.size && other - bodyNames.size < constellationWidths.size) return Target.Figure(other - bodyNames.size)
        val reach = 24 * dp
        val star = mesh.starAt(view, sky, x, y, reach)
        var best: Target? = if (star < 0) null else Target.Star(star)
        var least = if (star < 0) Float.MAX_VALUE else {
            view.project(sky, catalog.directions, star)
            touchScore(hypot(view.x - x, view.y - y) / reach, catalog.magnitude[star])
        }
        for (i in bodyNames.indices) {
            if (bodyAlpha[i] < .05f) continue
            val far = (hypot(bodyX[i] - x, bodyY[i] - y) - bodyRadius[i]).coerceAtLeast(0f) / reach
            // Un astre du Système solaire passe avant toute étoile de même éclat.
            val score = touchScore(far, min(sky.magnitude[i], 0f) - 3)
            if (far <= 1 && score < least) {
                least = score
                best = Target.Body(SolarBody.entries[i])
            }
        }
        return best
    }

    /** Horizon gradué comme un instrument, avec les points cardinaux. */
    private fun drawHorizon(canvas: Canvas, view: Viewpoint, image: Float) {
        val seen = shown[Layer.CARDINALS.ordinal]
        if (seen == 0f) return
        var count = 0
        for (i in 0 until 72) {
            val a = i * 5 / DEGREES
            val b = (i + 1) * 5 / DEGREES
            if (!view.project(sin(a), cos(a), 0f)) continue
            val x = view.x
            val y = view.y
            if (!view.project(sin(b), cos(b), 0f)) continue
            if (max(x, view.x) < 0 || min(x, view.x) > view.width) continue
            val length = hypot(view.x - x, view.y - y)
            val size = (if (i % 9 == 0) 9 else if (i % 3 == 0) 6 else 3) * dp / length
            ticks[count++] = x
            ticks[count++] = y
            ticks[count++] = view.x
            ticks[count++] = view.y
            // Perpendiculaire à l'horizon, vers le sol.
            ticks[count++] = x
            ticks[count++] = y
            ticks[count++] = x - (view.y - y) * size
            ticks[count++] = y + (view.x - x) * size
        }
        if (image > 0) shadeLines(canvas, ticks, 0, count, image * seen)
        linePaint.color = shade(if (red) 0xFF0000 else 0xE6ECFF, (.3f + .5f * image) * seen)
        canvas.drawLines(ticks, 0, count, linePaint)
        for (i in 0 until 8) {
            val a = i * 45 / DEGREES
            if (!view.project(sin(a), cos(a), 0f)) continue
            val x = view.x
            val y = view.y
            if (!view.project(sin(a + .02f), cos(a + .02f), 0f)) continue
            val angle = atan2(view.y - y, view.x - x)
            val text = if (i % 2 == 0) cardinalText else halfCardinalText
            val depth = 13 * dp + text.textSize * .72f
            // Le nord en or, comme l'étoile de l'icône.
            val cx = x - sin(angle) * depth * .7f
            val cy = y + cos(angle) * depth * .7f
            val id = catalog.size + bodyNames.size + constellationWidths.size + i
            val alpha = labels.place(id, cx - 10 * dp, cy - 8 * dp, cx + 10 * dp, cy + 8 * dp, seen * if (i % 2 == 0) .95f else .7f)
            text.ink(if (red) 0xFF0000 else if (i == 0) 0xF5BE4F else 0xE6ECFF, alpha, if (image > .5f) shadow else 0f)
            canvas.withRotation(angle * DEGREES, x, y) {
                canvas.drawText(Cardinals[i], x, y + depth, text)
            }
        }
    }

    private fun drawLabels(canvas: Canvas, view: Viewpoint, sky: Sky, ghost: Float) {
        // L'étoile choisie garde toujours son nom, à côté de son repère.
        val chosen = selected
        val star = if (chosen is Target.Star) chosen.index else -1
        if (star >= 0) drawStarName(canvas, view, sky, star, 9f, true)
        // Un ciel qui se peuple se tait encore.
        if (mesh.peopled < .8f) return
        val names = shown[Layer.NAMES.ordinal]
        for (i in bodyNames.indices) if (bodyAlpha[i] > 0) {
            val isChosen = chosen is Target.Body && chosen.index == i
            val gap = bodyRadius[i] * (if (i == SolarBody.SATURN.ordinal) 2.4f else 1f) + (if (isChosen) MARK else if (mesh.open && i <= SolarBody.MOON.ordinal) 13 else 6) * dp
            val alpha = placeBeside(view, catalog.size + i, bodyX[i], bodyY[i], gap, bodyWidths[i], bodyText, (if (!isChosen) names else if (aimed) 0f else 1f) * bodyClear[i].coerceAtLeast(.45f)) * bodyThere[i]
            if (alpha < .01f) continue
            bodyText.ink(if (red) 0xFF0000 else if (ghost < .6f) 0xFFFFFF else BodyColors[i], alpha)
            canvas.drawText(bodyNames[i], bodyX[i] + gap, bodyY[i] + .34f * bodyText.textSize, bodyText)
        }
        if (stationAlpha > 0) {
            val gap = (if (chosen == Target.Iss) MARK else 10) * dp
            val alpha = placeBeside(view, stationId, stationX, stationY, gap, stationWidth, bodyText, if (chosen == Target.Iss) (if (aimed) 0f else 1f) else names) * stationThere
            bodyText.ink(if (red) 0xFF0000 else if (ghost < .6f) 0xFFFFFF else STATION, alpha)
            canvas.drawText("ISS", stationX + gap, stationY + .34f * bodyText.textSize, bodyText)
        }
        for (k in 0..1) {
            if (trail.hourAlpha[k] == 0f) continue
            val x = trail.hourX[k]
            val y = trail.hourY[k]
            val alpha = placeBeside(view, stationId + 1 + k, x, y, 9 * dp, hourText.measureText(trail.hours[k]), hourText, trail.hourAlpha[k])
            hourText.ink(if (red) 0xE00000 else STATION, .9f * alpha)
            canvas.drawText(trail.hours[k], x + 9 * dp, y + .34f * hourText.textSize, hourText)
        }
        if (names == 0f && chosen !is Target.Figure) return
        val reach = 1.4f + 1.1f * mesh.zoom
        // L'étoile Polaire indique le nord : toujours nommée.
        if (star != polaris) drawStarName(canvas, view, sky, polaris, 9f)
        val next = drawStarNames(canvas, view, sky, 0, 1.6f, reach, star)
        drawConstellationNames(canvas, view, sky, 1, ghost)
        val last = drawStarNames(canvas, view, sky, next, 3f, reach, star)
        drawConstellationNames(canvas, view, sky, 2, ghost)
        drawConstellationNames(canvas, view, sky, 3, ghost)
        drawStarNames(canvas, view, sky, last, 10f, reach, star)
    }

    /** Écrit les noms des étoiles à partir de `first`, jusqu'à la magnitude `until`. Rend la première étoile non traitée. `done` : déjà écrite. */
    private fun drawStarNames(canvas: Canvas, view: Viewpoint, sky: Sky, first: Int, until: Float, reach: Float, done: Int): Int {
        for (i in first until catalog.size) {
            if (catalog.magnitude[i] > min(until, reach)) return i
            if (i != polaris && i != done) drawStarName(canvas, view, sky, i, reach)
        }
        return catalog.size
    }

    private fun drawStarName(canvas: Canvas, view: Viewpoint, sky: Sky, i: Int, reach: Float, marked: Boolean = false) {
        val name = assets.starNames[i] ?: return
        val c = mesh.camera
        val magnitude = catalog.magnitude[i]
        val x = catalog.directions[3 * i]
        val y = catalog.directions[3 * i + 1]
        val z = catalog.directions[3 * i + 2]
        val depth = c[6] * x + c[7] * y + c[8] * z
        if (depth < max(0f, view.farthest)) return
        val k = view.scale / (view.bend + depth)
        val sx = view.centerX + k * (c[0] * x + c[1] * y + c[2] * z)
        val sy = view.centerY - k * (c[3] * x + c[4] * y + c[5] * z)
        if (sx < 0 || sy < 0 || sx > view.width || sy > view.height) return
        val up = sky.matrix[6] * x + sky.matrix[7] * y + sky.matrix[8] * z
        val seen = ((mesh.limit - magnitude) / 1.5f).coerceIn(0f, 1f)
        val unnamed = if (assets.isProper[i]) 1f else (mesh.zoom - 2).coerceIn(0f, 1f)
        // Sur une image, un nom à demi effacé serait illisible : il y est ou n'y est pas.
        val near = ((reach - magnitude) / .25f).coerceAtMost(1f)
        val wanted = if (marked) (if (aimed) 0f else 1f) else shown[Layer.NAMES.ordinal] * (if (!mesh.open) near else if (near < .5f) 0f else 1f) * seen * unnamed * mesh.clearance(sky.matrix, x, y, z, up)
        val gap = if (marked) (MARK + markBody(magnitude)) * dp else (7 + (2.2f - magnitude).coerceAtLeast(0f) * 1.6f + mesh.zoom) * dp
        if (starWidths[i] == 0f) starWidths[i] = starText.measureText(name)
        val width = starWidths[i]
        if (wanted > 0) {
            if (labels.isHidden(i)) {
                sides[i] = freeSide(view, sx, sy, gap, width, 0f)
                besideStar(sides[i], sx, sy, gap, width)
                struck[i] = crossing(width, 0f) > 0
                cut[i] = 0f
            }
            // Un trait est venu passer dessous : s'il y a mieux, le nom s'efface et revient ailleurs. Chacun son tour, c'est assez.
            else if (sides[i] >= 0 && (round + i) % 24 == 0) {
                besideStar(sides[i], sx, sy, gap, width)
                val crossed = crossing(width, 0f)
                struck[i] = crossed > 0
                // L'autre côté doit être meilleur même élargi : les deux ne se disputent jamais le nom.
                if (struck[i] && freeSide(view, sx, sy, gap, width, 2 * dp, i) != sides[i] && least < crossed) sides[i] = sides[i].inv()
            }
        }
        val leaving = sides[i] < 0
        besideStar(if (leaving) sides[i].inv() else sides[i], sx, sy, gap, width)
        val half = .6f * starText.textSize
        // Le point lui-même fait partie de la zone occupée : aucun autre nom ne le recouvre.
        val placed = labels.place(i, min(nameX, sx - half), min(nameY - half, sy), max(nameX + width, sx + half), max(nameY + half, sy), if (leaving) 0f else wanted * edge(nameX, nameX + width, view))
        // Un nom s'efface en douceur, mais jamais après son étoile.
        val alpha = .82f * if (marked) placed else min(placed, seen)
        if (alpha < .01f) return
        cut[i] += ((if (struck[i]) 1f else 0f) - cut[i]) * if (animate) .12f else 1f
        val open = .45f * starText.textSize * cut[i] * (alpha / .5f).coerceAtMost(1f)
        if (open > dp && gapCount < gaps.size) {
            gaps[gapCount++] = nameX - 2 * dp
            gaps[gapCount++] = nameY - open
            gaps[gapCount++] = nameX + width + 2 * dp
            gaps[gapCount++] = nameY + open
        }
        starText.ink(if (red) 0xE00000 else 0xE9EDFF, alpha)
        canvas.drawText(name, nameX, nameY + .34f * starText.textSize, starText)
    }

    /** Met dans [nameX] et [nameY] le bord gauche et le milieu d'un nom écrit de ce côté de son étoile. */
    private fun besideStar(side: Int, x: Float, y: Float, gap: Float, width: Float) {
        val across = SideX[side]
        val down = SideY[side]
        // En biais, le nom se rapproche de l'étoile, dont il ne touche que le coin.
        val away = if (across != 0 && down != 0) .7f * gap else gap
        nameX = if (across > 0) x + away else if (across < 0) x - away - width else x - width / 2
        nameY = y + down * (.7f * away + .5f * starText.textSize)
    }

    /** Le côté le moins traversé par les traits, parmi ceux qui sont libres et tiennent à l'écran ; à égalité, le premier. `id` : un nom déjà placé. */
    private fun freeSide(view: Viewpoint, x: Float, y: Float, gap: Float, width: Float, margin: Float, id: Int = -2): Int {
        // Un nom encore caché doit tenir avec la marge que Labels lui demande, sinon il choisirait un côté où il n'apparaît jamais.
        val spare = if (id < 0) labels.margin else 0f
        val half = .6f * starText.textSize + spare
        var best = 0
        least = Float.MAX_VALUE
        for (side in SideX.indices) {
            besideStar(side, x, y, gap, width)
            if (edge(nameX, nameX + width, view) < .6f || !labels.isFree(nameX - spare, nameY - half, nameX + width + spare, nameY + half, id)) continue
            val crossed = crossing(width, margin)
            if (crossed < least) {
                least = crossed
                best = side
            }
            if (crossed == 0f) return side
        }
        return best
    }

    /** Longueur des traits de constellation visibles sous le nom posé en [nameX], [nameY], élargi de `margin` ; une étoile de la figure cachée compte bien plus. */
    private fun crossing(width: Float, margin: Float): Float {
        val left = nameX - margin
        val right = nameX + width + margin
        val top = nameY - .42f * starText.textSize - margin
        val bottom = nameY + .42f * starText.textSize + margin
        val hidden = 5 * dp
        var sum = 0f
        for (c in glow.indices) {
            if (rankStrength(catalog.constellations[c].rank) == 0f && glow[c] < .1f) continue
            for (i in 4 * mesh.starts[c] until 4 * (mesh.starts[c] + mesh.visible[c]) step 4) {
                val x = mesh.lines[i]
                val y = mesh.lines[i + 1]
                val dx = mesh.lines[i + 2] - x
                val dy = mesh.lines[i + 3] - y
                if (max(x, x + dx) < left - hidden || min(x, x + dx) > right + hidden || max(y, y + dy) < top - hidden || min(y, y + dy) > bottom + hidden) continue
                // Part du trait dans la bande verticale, puis dans la bande horizontale.
                val a = if (dx == 0f) 0f else min((left - x) / dx, (right - x) / dx)
                val b = if (dx == 0f) 1f else max((left - x) / dx, (right - x) / dx)
                val e = if (dy == 0f) 0f else min((top - y) / dy, (bottom - y) / dy)
                val f = if (dy == 0f) 1f else max((top - y) / dy, (bottom - y) / dy)
                val length = hypot(dx, dy)
                // Le trait s'arrête avant ses étoiles : prolongé jusqu'à elles, il dit si le nom les couvre.
                val start = -hidden / length
                val from = max(a, e)
                val to = min(b, f)
                sum += (min(to, 1 - start) - max(from, start)).coerceAtLeast(0f) * length
                if (from <= to && (start in from..to || 1 - start in from..to)) sum += width
            }
        }
        return sum
    }

    private fun drawConstellationNames(canvas: Canvas, view: Viewpoint, sky: Sky, rank: Int, ghost: Float) {
        val m = sky.matrix
        val constellations = catalog.constellations
        for (i in constellations.indices) {
            val constellation = constellations[i]
            if (constellation.rank != rank) continue
            val x = constellation.x
            val y = constellation.y
            val z = constellation.z
            val up = m[6] * x + m[7] * y + m[8] * z
            if (!view.project(m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, up)) continue
            val left = view.x - constellationWidths[i] / 2
            val right = view.x + constellationWidths[i] / 2
            val half = constellationText.textSize * .6f
            if (right < 0 || left > view.width || view.y < -half || view.y > view.height + half) continue
            val inside = edge(left, right, view)
            val kept = if ((selected as? Target.Figure)?.index == i) 1f else shown[Layer.NAMES.ordinal]
            // Le nom s'allume une fois la figure tracée.
            val lit = glow[i] * ((traced[i] - traceSeconds(assets.tracings[i])) / .35f + .3f).coerceIn(0f, 1f)
            val wanted = kept * max(rankStrength(rank), lit) * ghost * mesh.clearance(m, x, y, z, up).coerceAtLeast(.4f) * inside
            val alpha = labels.place(catalog.size + bodyNames.size + i, left, view.y - half, right, view.y + half, wanted)
            if (alpha < .01f) continue
            constellationText.ink(if (red) 0xC00000 else if (ghost < .6f || mesh.open) 0xFFFFFF else 0xAFC0FA, alpha * if (mesh.open) .8f + .2f * lit else .55f + .45f * lit)
            canvas.drawText(assets.constellationNames[i], left, view.y + .35f * constellationText.textSize, constellationText)
        }
    }

    private fun placeBeside(view: Viewpoint, id: Int, x: Float, y: Float, gap: Float, width: Float, text: Paint, wanted: Float): Float {
        val half = text.textSize * .6f
        // Le point lui-même fait partie de la zone occupée : aucun autre nom ne le recouvre.
        return labels.place(id, x - gap, y - half, x + gap + width, y + half, wanted * edge(x, x + gap + width, view))
    }

    /** S'efface avant de toucher le bord de l'écran. */
    private fun edge(left: Float, right: Float, view: Viewpoint) =
        (min(left, view.width - right) / (12 * dp)).coerceIn(0f, 1f)

    private fun Paint.ink(rgb: Int, alpha: Float, shadow: Float = this@SkyPainter.shadow) {
        color = shade(rgb, alpha)
        setShadowLayer(shadow, 0f, 0f, shade(0, .9f * alpha))
    }

    private fun Density.text(weight: Int, size: TextUnit) = textPaint(assets.font, weight, size)
}

/** Une couleur 0xRRGGBB et son opacité. */
internal fun shade(rgb: Int, alpha: Float) = (alpha.coerceIn(0f, 1f) * 255).toInt() shl 24 or rgb

/** Durée du tracé d'une constellation : les plus grandes prennent leur temps. */
private fun traceSeconds(tracing: Tracing) = .8f + 1.1f * tracing.longest.coerceAtMost(1f)

/** Angle entre deux étoiles, en radians. */
internal fun Catalog.separation(a: Int, b: Int): Float {
    var along = 0f
    for (k in 0 until 3) along += directions[3 * a + k] * directions[3 * b + k]
    return acos(along.coerceIn(-1f, 1f))
}

private const val SPRITE = 128

/** Où écrire un nom autour de son étoile, du côté préféré au moins bon : à droite, à gauche, en biais, au-dessus, au-dessous. */
private val SideX = intArrayOf(1, -1, 1, 1, -1, -1, 0, 0)
private val SideY = intArrayOf(0, 0, -1, 1, -1, 1, -1, 1)

/** Place prise par le repère de l'astre choisi autour de son disque, en dp. */
private const val MARK = 24

/** Rayon laissé à une étoile par son repère, en dp. */
private fun markBody(magnitude: Float) = 3 + (3 - magnitude).coerceAtLeast(0f)

private val HaloShader by lazy {
    val pixels = IntArray(SPRITE * SPRITE) { i ->
        val x = (i % SPRITE + .5f) / SPRITE * 2 - 1
        val y = (i / SPRITE + .5f) / SPRITE * 2 - 1
        val r = hypot(x, y)
        val fade = (1 - r).coerceAtLeast(0f)
        val light = 1.25f * exp(-(r / .19f) * (r / .19f)) + .30f * exp(-r / .22f) * fade
        (light.coerceAtMost(1f) * 255).toInt() shl 24 or 0xFFFFFF
    }
    BitmapShader(Bitmap.createBitmap(pixels, SPRITE, SPRITE, Bitmap.Config.ARGB_8888), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        filterMode = BitmapShader.FILTER_MODE_LINEAR
        setLocalMatrix(Matrix().apply { setScale(1f / SPRITE, 1f / SPRITE) })
    }
}

/** Pinceau des [Halos] : un cœur net dans une lueur qui s'éteint au bord. */
internal fun haloPaint() = Paint().apply {
    blendMode = BlendMode.PLUS
    shader = HaloShader
}

/** Pinceau de texte pour les dessins refaits à chaque image. */
internal fun Density.textPaint(font: Typeface, weight: Int, size: TextUnit) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
    typeface = font
    fontVariationSettings = "'wght' $weight"
    textSize = size.toPx()
}
