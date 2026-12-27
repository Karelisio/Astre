package com.karelisio.astre.sky

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.core.graphics.withRotation
import com.karelisio.astre.R
import com.karelisio.astre.astro.Catalog
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.SolarBody
import kotlin.math.abs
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
    internal val font: Typeface = context.resources.getFont(R.font.jost)
}

private val Cardinals = arrayOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")

// Teintes perçues à l'œil nu ou au télescope, dans l'ordre de SolarBody.
private val BodyColors = intArrayOf(0xFFF1C4, 0xF4EFE2, 0xD9C3AE, 0xFFF3D2, 0xFF8658, 0xF6DDB4, 0xEFCB86, 0xA6E8E4, 0x82A6FF)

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
    private val covered: Array<Rect?>,
) {
    private val catalog = assets.catalog
    private val dp = density.density
    val mesh = SkyMesh(catalog, assets.relief, dp, red)

    /** Constellation à mettre en valeur, ou -1. */
    var focus = -1

    private val background = RuntimeShader(SKY_SHADER)
    private val backgroundPaint = Paint()
    private var light: BitmapShader? = null
    private val starPaint = Paint().apply {
        blendMode = BlendMode.PLUS
        shader = BitmapShader(haloSprite(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
            setLocalMatrix(Matrix().apply { setScale(1f / SPRITE, 1f / SPRITE) })
        }
    }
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
    private val starWidths = FloatArray(catalog.size) // mesurées à la première apparition
    private val bodyWidths = FloatArray(bodyNames.size) { bodyText.measureText(bodyNames[it]) }
    private val constellationWidths = FloatArray(assets.constellationNames.size) { constellationText.measureText(assets.constellationNames[it]) }
    private val labels = Labels(catalog.size + bodyNames.size + constellationWidths.size + Cardinals.size, 5 * dp, animate)

    private val polaris = assets.starNames.indexOf("Étoile polaire")
    private val glow = FloatArray(constellationWidths.size)
    private val sun = FloatArray(3)
    private val moon = FloatArray(3)
    private val moonLight = FloatArray(3)
    private val bodyX = FloatArray(bodyNames.size)
    private val bodyY = FloatArray(bodyNames.size)
    private val bodyRadius = FloatArray(bodyNames.size)
    private val bodyAlpha = FloatArray(bodyNames.size)
    private val ticks = FloatArray(4 * 144)
    private var lastNanos = 0L

    /** Rayon de l'ombre qui détache les noms de ce qui passe dessous ; nul le jour, où elle les noircirait. */
    private var shadow = 0f

    init {
        background.setInputBuffer("relief", floatShader(assets.relief.heights, Relief.SIZE, Shader.TileMode.REPEAT))
        background.setInputBuffer(
            "milkyWay",
            BitmapShader(assets.milkyWay, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR },
        )
        background.setFloatUniform("red", if (red) 1f else 0f)
    }

    /** `nanos` : horloge des images, pour les animations. La vue doit avoir la taille du canevas. */
    fun draw(canvas: Canvas, view: Viewpoint, ephemeris: Ephemeris, place: Place, epochMillis: Long, nanos: Long) {
        val seconds = ((nanos - lastNanos) / 1e9f).coerceIn(0f, .1f)
        lastNanos = nanos
        val sky = ephemeris.sky
        sky.orient(epochMillis, place)
        mesh.aim(view, sky, ephemeris.faintest)
        // De nuit 1 ; en plein jour, constellations et planètes restent devinées.
        val ghost = ((ephemeris.faintest + 1) / 4).coerceIn(.34f, 1f)
        locateBodies(view, sky, ephemeris.faintest, ghost)
        val moonIndex = SolarBody.MOON.ordinal
        // L'horloge du scintillement repart toutes les heures : au-delà, un Float perdrait en finesse.
        val clock = if (animate) nanos % 3_600_000_000_000 / 1e9f else -1f
        mesh.prepare(view, sky, clock, bodyX[moonIndex], bodyY[moonIndex], if (bodyAlpha[moonIndex] > 0) bodyRadius[moonIndex] else 0f)
        for (i in moonIndex + 1 until bodyNames.size) {
            mesh.add(bodyX[i], bodyY[i], bodyRadius[i] * 6, if (red) 0xFF0000 else BodyColors[i], bodyAlpha[i] * .75f)
        }
        drawBackground(canvas, view, ephemeris)
        drawLines(canvas, seconds, ghost)
        canvas.drawVertices(
            Canvas.VertexMode.TRIANGLES, 6 * mesh.triangles, mesh.vertices, 0, mesh.texture, 0, mesh.colors, 0, null, 0, 0, starPaint,
        )
        drawBodies(canvas, view, sky)
        shadow = if (ghost < .6f) 0f else 3 * dp
        labels.begin(seconds)
        for (i in covered.indices) covered[i]?.let { labels.reserve(it.left, it.top, it.right, it.bottom) }
        drawHorizon(canvas, view)
        drawLabels(canvas, view, sky, ghost)
    }

    private fun locateBodies(view: Viewpoint, sky: Sky, faintest: Float, ghost: Float) {
        val moonIndex = SolarBody.MOON.ordinal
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
            bodyRadius[i] = max(real, least * dp)
            // Uranus et Neptune n'apparaissent qu'en zoomant.
            val seen = ((max(faintest, mesh.limit) + 1.6f * mesh.zoom - magnitude) / 1.5f).coerceIn(if (magnitude < 4) ghost else 0f, 1f)
            // Un astre caché par le relief ne transparaît pas derrière les commandes.
            val clear = mesh.clearance(sky.matrix, x, y, z, up)
            if (view.project(east, north, up) && (clear > .5f || !isCovered(view.x, view.y))) {
                bodyX[i] = view.x
                bodyY[i] = view.y
                bodyAlpha[i] = clear * if (i <= moonIndex) 1f else seen
            } else {
                bodyAlpha[i] = 0f
            }
        }
    }

    private fun isCovered(x: Float, y: Float): Boolean {
        for (i in covered.indices) covered[i]?.let { if (x > it.left && x < it.right && y > it.top && y < it.bottom) return true }
        return false
    }

    private fun drawBackground(canvas: Canvas, view: Viewpoint, ephemeris: Ephemeris) {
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
        background.setFloatUniform("toSky", view.axes)
        background.setFloatUniform("toEquator", mesh.camera)
        background.setFloatUniform("sun", sun)
        background.setFloatUniform("sunTint", ephemeris.sunTint)
        background.setFloatUniform("sunRadius", bodyRadius[0] * pixel)
        background.setFloatUniform("moon", moon)
        background.setFloatUniform("moonLight", moonLight)
        background.setFloatUniform("moonTint", ephemeris.moonTint)
        background.setFloatUniform("moonRadius", bodyRadius[moonIndex] * pixel)
        background.setFloatUniform("moonGlow", ephemeris.sky.illumination[moonIndex] * (1 - day))
        background.setFloatUniform("dark", dark * dark)
        background.setFloatUniform("day", day * day)
        if (light !== ephemeris.light) {
            light = ephemeris.light
            background.setInputBuffer("light", ephemeris.light)
        }
        backgroundPaint.shader = background
        canvas.drawPaint(backgroundPaint)
    }

    private fun drawLines(canvas: Canvas, seconds: Float, ghost: Float) {
        val ease = if (animate) 1 - exp(-seconds / .25f) else 1f
        val ink = if (red) 0xE00000 else if (ghost < .6f) 0xFFFFFF else 0xA9BCF5
        for (c in glow.indices) {
            glow[c] += ((if (c == focus) 1f else 0f) - glow[c]) * ease
            val strength = max(rankStrength(catalog.constellations[c].rank), glow[c]) * ghost * (.27f + .33f * glow[c])
            if (strength < .01f) continue
            linePaint.color = shade(ink, strength)
            canvas.drawLines(mesh.lines, 4 * mesh.starts[c], 4 * mesh.visible[c], linePaint)
            linePaint.color = shade(ink, strength * .4f)
            canvas.drawLines(mesh.lines, 4 * (mesh.starts[c + 1] - mesh.buried[c]), 4 * mesh.buried[c], linePaint)
        }
    }

    /** Les constellations discrètes n'arrivent qu'en zoomant. */
    private fun rankStrength(rank: Int) = when (rank) {
        1 -> 1f
        2 -> ((mesh.zoom - .7f) / .4f).coerceIn(0f, 1f)
        else -> ((mesh.zoom - 1.3f) / .4f).coerceIn(0f, 1f)
    }

    private fun drawBodies(canvas: Canvas, view: Viewpoint, sky: Sky) {
        for (i in bodyNames.indices) {
            if (bodyAlpha[i] < .01f) continue
            val radius = bodyRadius[i]
            if (i < SolarBody.MERCURY.ordinal) {
                // Le fond dessine le Soleil et la Lune ; sous l'horizon, il n'en reste que le contour.
                ringPaint.color = shade(if (red) 0xFF0000 else BodyColors[i], .5f * (1 - bodyAlpha[i]))
                ringPaint.strokeWidth = dp
                canvas.drawCircle(bodyX[i], bodyY[i], radius, ringPaint)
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
                val k = view.scale / (1 + c[6] * x + c[7] * y + c[8] * z)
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

    /** Horizon gradué comme un instrument, avec les points cardinaux. */
    private fun drawHorizon(canvas: Canvas, view: Viewpoint) {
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
        linePaint.color = shade(if (red) 0xFF0000 else 0xE6ECFF, .3f)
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
            val alpha = labels.place(id, cx - 10 * dp, cy - 8 * dp, cx + 10 * dp, cy + 8 * dp, if (i % 2 == 0) .95f else .7f)
            text.color = shade(if (red) 0xFF0000 else if (i == 0) 0xF5BE4F else 0xE6ECFF, alpha)
            canvas.withRotation(angle * DEGREES, x, y) {
                canvas.drawText(Cardinals[i], x, y + depth, text)
            }
        }
    }

    private fun drawLabels(canvas: Canvas, view: Viewpoint, sky: Sky, ghost: Float) {
        for (i in bodyNames.indices) if (bodyAlpha[i] > 0) {
            val gap = bodyRadius[i] * (if (i == SolarBody.SATURN.ordinal) 2.4f else 1f) + 6 * dp
            val alpha = placeBeside(view, catalog.size + i, bodyX[i], bodyY[i], gap, bodyWidths[i], bodyText, bodyAlpha[i].coerceAtLeast(.45f))
            if (alpha < .01f) continue
            bodyText.ink(if (red) 0xFF0000 else if (ghost < .6f) 0xFFFFFF else BodyColors[i], alpha)
            canvas.drawText(bodyNames[i], bodyX[i] + gap, bodyY[i] + .34f * bodyText.textSize, bodyText)
        }
        val reach = 1.4f + 1.1f * mesh.zoom
        // L'étoile Polaire indique le nord : toujours nommée.
        drawStarName(canvas, view, sky, polaris, 9f)
        val next = drawStarNames(canvas, view, sky, 0, 1.6f, reach)
        drawConstellationNames(canvas, view, sky, 1, ghost)
        val last = drawStarNames(canvas, view, sky, next, 3f, reach)
        drawConstellationNames(canvas, view, sky, 2, ghost)
        drawConstellationNames(canvas, view, sky, 3, ghost)
        drawStarNames(canvas, view, sky, last, 10f, reach)
    }

    /** Écrit les noms des étoiles à partir de `first`, jusqu'à la magnitude `until`. Rend la première étoile non traitée. */
    private fun drawStarNames(canvas: Canvas, view: Viewpoint, sky: Sky, first: Int, until: Float, reach: Float): Int {
        for (i in first until catalog.size) {
            if (catalog.magnitude[i] > min(until, reach)) return i
            if (i != polaris) drawStarName(canvas, view, sky, i, reach)
        }
        return catalog.size
    }

    private fun drawStarName(canvas: Canvas, view: Viewpoint, sky: Sky, i: Int, reach: Float) {
        val name = assets.starNames[i] ?: return
        val c = mesh.camera
        val magnitude = catalog.magnitude[i]
        val x = catalog.directions[3 * i]
        val y = catalog.directions[3 * i + 1]
        val z = catalog.directions[3 * i + 2]
        val depth = c[6] * x + c[7] * y + c[8] * z
        if (depth < 0) return
        val k = view.scale / (1 + depth)
        val sx = view.centerX + k * (c[0] * x + c[1] * y + c[2] * z)
        val sy = view.centerY - k * (c[3] * x + c[4] * y + c[5] * z)
        if (sx < 0 || sy < 0 || sx > view.width || sy > view.height) return
        val up = sky.matrix[6] * x + sky.matrix[7] * y + sky.matrix[8] * z
        val seen = ((mesh.limit - magnitude) / 1.5f).coerceIn(0f, 1f)
        val unnamed = if (assets.isProper[i]) 1f else (mesh.zoom - 2).coerceIn(0f, 1f)
        val wanted = ((reach - magnitude) / .25f).coerceAtMost(1f) * seen * unnamed * mesh.clearance(sky.matrix, x, y, z, up)
        val gap = (7 + (2.2f - magnitude).coerceAtLeast(0f) * 1.6f + mesh.zoom) * dp
        if (starWidths[i] == 0f) starWidths[i] = starText.measureText(name)
        val alpha = .82f * placeBeside(view, i, sx, sy, gap, starWidths[i], starText, wanted)
        if (alpha < .01f) return
        starText.ink(if (red) 0xE00000 else 0xE9EDFF, alpha)
        canvas.drawText(name, sx + gap, sy + .34f * starText.textSize, starText)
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
            val wanted = max(rankStrength(rank), glow[i]) * ghost * mesh.clearance(m, x, y, z, up).coerceAtLeast(.4f) * inside
            val alpha = labels.place(catalog.size + bodyNames.size + i, left, view.y - half, right, view.y + half, wanted)
            if (alpha < .01f) continue
            constellationText.ink(if (red) 0xC00000 else if (ghost < .6f) 0xFFFFFF else 0xAFC0FA, alpha * (.62f + .38f * glow[i]))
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

    private fun Paint.ink(rgb: Int, alpha: Float) {
        color = shade(rgb, alpha)
        setShadowLayer(shadow, 0f, 0f, shade(0, .9f * alpha))
    }

    private fun shade(rgb: Int, alpha: Float) = (alpha.coerceIn(0f, 1f) * 255).toInt() shl 24 or rgb

    private fun Density.text(weight: Int, size: TextUnit) = textPaint(assets.font, weight, size)

    private companion object {
        const val SPRITE = 128

        /** Halo rond : un cœur net dans une lueur qui s'éteint au bord. */
        fun haloSprite(): Bitmap {
            val pixels = IntArray(SPRITE * SPRITE) { i ->
                val x = (i % SPRITE + .5f) / SPRITE * 2 - 1
                val y = (i / SPRITE + .5f) / SPRITE * 2 - 1
                val r = hypot(x, y)
                val fade = (1 - r).coerceAtLeast(0f)
                val light = 1.25f * exp(-(r / .19f) * (r / .19f)) + .30f * exp(-r / .22f) * fade
                (light.coerceAtMost(1f) * 255).toInt() shl 24 or 0xFFFFFF
            }
            return Bitmap.createBitmap(pixels, SPRITE, SPRITE, Bitmap.Config.ARGB_8888)
        }
    }
}

/** Pinceau de texte pour les dessins refaits à chaque image. */
internal fun Density.textPaint(font: Typeface, weight: Int, size: TextUnit) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
    typeface = font
    fontVariationSettings = "'wght' $weight"
    textSize = size.toPx()
}
