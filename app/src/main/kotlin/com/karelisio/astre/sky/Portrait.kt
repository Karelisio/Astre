package com.karelisio.astre.sky

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RuntimeShader
import android.graphics.Shader
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Le portrait de chaque astre, tel que l'observateur le voit : zénith en haut, vraie phase, vraie inclinaison. Un même objet sert
 * à plusieurs portraits. Sur fond sombre seulement.
 */
class PortraitPainter(private val assets: SkyAssets, private val red: Boolean) {
    internal val catalog = assets.catalog
    private val paint = Paint()
    private val rock by lazy { RuntimeShader(ROCK_SHADER) }
    private val cloud by lazy { RuntimeShader(CLOUD_SHADER).apply { setInputBuffer("rings", strip(512, RingStops, 1.2f, 2.3f)) } }
    private val star by lazy { RuntimeShader(STAR_SHADER) }
    private val station by lazy { StationPortrait(red) }
    private val toGlobe = FloatArray(9)
    private val light = FloatArray(3)
    private val tint = FloatArray(3)

    /** Dessine l'astre dans un carré. `sky` : l'instant et le lieu ; `seconds` : horloge des remous, constante pour figer. */
    fun draw(canvas: Canvas, target: Target, sky: Sky, left: Float, top: Float, size: Float, seconds: Float) {
        val x = left + size / 2
        val y = top + size / 2
        val shader = when (target) {
            is Target.Figure -> return drawFigure(canvas, target.index, sky, x, y, size, seconds)
            Target.Iss -> return station.draw(canvas, x, y, size, seconds)
            is Target.Star -> sun(target.index)
            is Target.Body -> if (target.body == SolarBody.SUN) sun(-1) else globe(target.body, sky, size)
        }
        shader.setFloatUniform("center", x, y)
        shader.setFloatUniform("radius", size * discShare(target))
        shader.setFloatUniform("reach", size / 2)
        shader.setFloatUniform("seconds", seconds)
        shader.setFloatUniform("red", if (red) 1f else 0f)
        paint.shader = shader
        canvas.drawRect(left, top, left + size, top + size, paint)
    }

    private fun globe(body: SolarBody, sky: Sky, size: Float): RuntimeShader {
        sky.pose(body, toGlobe, light)
        val shader = when (body) {
            SolarBody.MOON -> rock("lune", size, .55f, 3.6f).apply {
                // Lumière cendrée : la Terre éclaire d'autant plus la Lune que son croissant est fin.
                setFloatUniform("ash", .035f * (1 - sky.illumination[body.ordinal]).pow(2))
                setFloatUniform("air", 0f, 0f, 0f)
            }
            SolarBody.MERCURY -> rock("mercure", size, .5f, 2.9f).apply {
                setFloatUniform("ash", .02f)
                setFloatUniform("air", 0f, 0f, 0f)
            }
            SolarBody.MARS -> rock("mars", size, .25f, 2.3f).apply {
                setFloatUniform("ash", 0f)
                setFloatUniform("air", .26f, .22f, .22f)
            }
            else -> cloud.apply {
                val look = CloudLooks.getValue(body)
                setInputBuffer("bands", look.bands)
                setFloatUniform("polar", look.flat)
                setFloatUniform("churn", look.churn)
                setFloatUniform("spot", if (body == SolarBody.JUPITER) 1f else 0f)
                setFloatUniform("veil", if (body == SolarBody.VENUS) 1f else 0f)
                setFloatUniform("ringed", if (body == SolarBody.SATURN) 1f else 0f)
            }
        }
        shader.setFloatUniform("toGlobe", toGlobe)
        shader.setFloatUniform("light", light)
        return shader
    }

    private fun rock(map: String, size: Float, bumps: Float, gain: Float) = rock.apply {
        // Une carte trop fine pour un petit portrait scintillerait.
        val (ground, width, height) = (if (size < 260) small else large).getValue(map)
        setInputBuffer("ground", ground)
        setFloatUniform("groundSize", width, height)
        setFloatUniform("bumps", bumps)
        setFloatUniform("gain", gain)
    }

    private val large by lazy { assets.grounds.mapValues { ground(it.value) } }
    private val small by lazy { assets.grounds.mapValues { ground(Bitmap.createScaledBitmap(it.value, 256, 128, true)) } }

    private fun ground(map: Bitmap) = Triple(
        BitmapShader(map, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }, map.width.toFloat(), map.height.toFloat(),
    )

    /** Le Soleil (-1) ou l'étoile `index`. */
    private fun sun(index: Int): RuntimeShader {
        val color = if (index < 0) 0xFFD27A else catalog.color[index]
        val kelvin = if (index < 0) 5772f else catalog.temperature(index)
        // Teinte renforcée pour les plus froides, sinon toutes les géantes se ressemblent.
        val vivid = 2.2f + if (kelvin.isNaN()) 0f else 2.2f * ((4700 - kelvin) / 1100).coerceIn(0f, 1f)
        for (i in 0 until 3) tint[i] = ((color shr (16 - 8 * i) and 255) / 255f).pow(vivid)
        val radius = if (index < 0) 1f else catalog.radius(index)
        // Plus une étoile est grande et froide, plus ses bulles de gaz sont larges.
        val giant = if (radius.isNaN()) 0f else ((radius - 8) / 150).coerceIn(0f, 1f)
        val cool = if (kelvin.isNaN()) .5f else ((8000 - kelvin) / 3000).coerceIn(0f, 1f)
        star.setFloatUniform("tint", tint)
        star.setFloatUniform("cells", if (index < 0) 26f else 12 - 8.6f * sqrt(giant))
        star.setFloatUniform("contrast", if (index < 0) .55f else .22f + .55f * cool)
        star.setFloatUniform("spots", if (index < 0) 1f else 0f)
        star.setFloatUniform("corona", if (index < 0) 1f else .35f)
        return star
    }

    // La constellation affichée, préparée une fois par changement d'orientation.
    private val halos = Halos(260)
    private val haloPaint = haloPaint()
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val segments = FloatArray(4 * 64)
    private val axes = FloatArray(9)
    private var planeX = 0f
    private var planeY = 0f

    private fun drawFigure(canvas: Canvas, index: Int, sky: Sky, x: Float, y: Float, size: Float, seconds: Float) {
        val lines = catalog.constellations[index].lines
        // Cadre : le centre du nom, zénith en haut quand elle est levée ; sinon le nord, ou le sud dans l'autre hémisphère.
        val m = sky.matrix
        val centers = catalog.centers
        val fx = centers[3 * index]
        val fy = centers[3 * index + 1]
        val fz = centers[3 * index + 2]
        val up = m[6] * fx + m[7] * fy + m[8] * fz > 0
        frame(fx, fy, fz, if (up) m[6] else 0f, if (up) m[7] else 0f, if (up) m[8] else if (m[8] < 0) -1f else 1f)
        var low = 9f
        var high = -9f
        var first = 9f
        var last = -9f
        for (line in lines) for (s in line) {
            project(s)
            first = min(first, planeX)
            last = max(last, planeX)
            low = min(low, planeY)
            high = max(high, planeY)
        }
        val scale = .84f * size / max(last - first, high - low)
        val dx = x - scale * (first + last) / 2
        val dy = y + scale * (low + high) / 2
        val unit = size / 300
        var count = 0
        for (line in lines) for (i in 1 until line.size) {
            project(line[i - 1])
            val x0 = dx + scale * planeX
            val y0 = dy - scale * planeY
            project(line[i])
            val x1 = dx + scale * planeX
            val y1 = dy - scale * planeY
            val length = hypot(x1 - x0, y1 - y0)
            val gap = 5.5f * unit / length
            if (gap > .4f || count == segments.size) continue
            segments[count++] = x0 + (x1 - x0) * gap
            segments[count++] = y0 + (y1 - y0) * gap
            segments[count++] = x1 - (x1 - x0) * gap
            segments[count++] = y1 - (y1 - y0) * gap
        }
        linePaint.strokeWidth = max(1.5f * unit, 1.5f)
        linePaint.color = if (red) 0xA0E00000.toInt() else 0xA0A9BCF5.toInt()
        canvas.drawLines(segments, 0, count, linePaint)
        halos.clear()
        // Les étoiles voisines de la même constellation, en retrait, puis celles du dessin.
        for (s in 0 until catalog.size) {
            if (catalog.magnitude[s] > 5.2f) break
            if (catalog.constellation[s].toInt() == index) addStar(s, dx, dy, scale, unit, .45f, x, y, size, seconds)
        }
        for (line in lines) for (s in line) addStar(s, dx, dy, scale, unit, 1f, x, y, size, seconds)
        canvas.drawVertices(Canvas.VertexMode.TRIANGLES, 6 * halos.triangles, halos.vertices, 0, halos.texture, 0, halos.colors, 0, null, 0, 0, haloPaint)
    }

    private fun addStar(s: Int, dx: Float, dy: Float, scale: Float, unit: Float, alpha: Float, x: Float, y: Float, size: Float, seconds: Float) {
        project(s)
        val sx = dx + scale * planeX
        val sy = dy - scale * planeY
        val far = max(abs(sx - x), abs(sy - y)) / size
        if (far > .5f) return
        val magnitude = catalog.magnitude[s]
        val flicker = 1 + .10f * sin(seconds * (1.5f + s % 7 * .3f) + s)
        val radius = unit * (4 + 30 * 10f.pow(-.17f * (magnitude + 1.4f))) * (.4f + .6f * alpha) * flicker
        halos.add(sx, sy, radius, if (red) 0xFF0000 else vivid(catalog.color[s]), alpha * ((.5f - far) / .06f).coerceAtMost(1f))
    }

    /** Repère de la visée f (équatorial J2000), avec cette direction vers le haut. */
    private fun frame(fx: Float, fy: Float, fz: Float, ux: Float, uy: Float, uz: Float) {
        val rx = fy * uz - fz * uy
        val ry = fz * ux - fx * uz
        val rz = fx * uy - fy * ux
        val length = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(1e-6f)
        axes[0] = rx / length
        axes[1] = ry / length
        axes[2] = rz / length
        axes[3] = axes[1] * fz - axes[2] * fy
        axes[4] = axes[2] * fx - axes[0] * fz
        axes[5] = axes[0] * fy - axes[1] * fx
        axes[6] = fx
        axes[7] = fy
        axes[8] = fz
    }

    /** Projection stéréographique de l'étoile `s`, comme dans le ciel, dans [planeX] et [planeY]. */
    private fun project(s: Int) {
        val x = catalog.directions[3 * s]
        val y = catalog.directions[3 * s + 1]
        val z = catalog.directions[3 * s + 2]
        val k = 1 / (1 + (axes[6] * x + axes[7] * y + axes[8] * z).coerceAtLeast(-.5f))
        planeX = k * (axes[0] * x + axes[1] * y + axes[2] * z)
        planeY = k * (axes[3] * x + axes[4] * y + axes[5] * z)
    }

    /** Une image du portrait, pour ce qui ne sait pas dessiner avec la carte graphique, comme un widget. */
    fun bitmap(target: Target, sky: Sky, size: Int): Bitmap {
        val picture = Picture()
        draw(picture.beginRecording(size, size), target, sky, 0f, 0f, size.toFloat(), STILL)
        picture.endRecording()
        return Bitmap.createBitmap(picture)
    }

    companion object {
        /** Horloge d'un portrait figé. */
        const val STILL = 40f

        /** Rayon du disque d'un astre, en part du côté du carré : les lueurs et les anneaux prennent le reste. */
        fun discShare(target: Target) = when {
            target is Target.Star || target == Target.Body(SolarBody.SUN) -> .29f
            target == Target.Body(SolarBody.SATURN) -> .216f
            else -> .47f
        }
    }
}

private class CloudLook(val flat: Float, val churn: Float, vararg stops: Pair<Float, Int>) {
    val bands = strip(256, stops.asList().map { (latitude, color) -> latitude to (0xFF000000.toInt() or color) }, -90f, 90f)
}

// Couleurs selon la latitude, du pôle sud au pôle nord. Jupiter et Saturne : zones claires et bandes sombres à leur vraie place.
private val CloudLooks by lazy {
    mapOf(
        SolarBody.JUPITER to CloudLook(
            .935f, 1f, -90f to 0x77787C, -66f to 0x93887E, -55f to 0xA8937B, -48f to 0xBFA88A, -42f to 0xCDB999, -37f to 0xB99A78, -31f to 0xC9AE8A,
            -27f to 0xEADFCB, -21.5f to 0xEFE5D3, -19f to 0xB07C55, -14f to 0xA36B47, -11f to 0xC39A72, -8f to 0x9C6340, -6f to 0xE4D3B4, -2f to 0xF1E8D6,
            0f to 0xE6D3AC, 4f to 0xF2EAD9, 7f to 0xDCC49F, 9f to 0x95552F, 14f to 0xA2623B, 17.5f to 0xBC8A62, 19.5f to 0xEDE1CC, 23f to 0xEFE6D6,
            25.5f to 0xB98860, 29f to 0xC49A72, 32f to 0xE0D0B4, 36f to 0xD3BE9F, 40f to 0xAE977F, 46f to 0xBBA48A, 54f to 0x9C8E80, 66f to 0x87827F, 90f to 0x6E7379,
        ),
        SolarBody.SATURN to CloudLook(
            .902f, .28f, -90f to 0x9A8C6C, -70f to 0xB09A6E, -55f to 0xC8AE78, -42f to 0xD8BD82, -34f to 0xC4A46A, -26f to 0xE2C98E, -18f to 0xD2B377,
            -10f to 0xEBD6A0, 0f to 0xF6E8BE, 9f to 0xEBD49C, 15f to 0xCDAA6C, 22f to 0xE3C98C, 30f to 0xCFB177, 38f to 0xDCC289, 48f to 0xC2A56E,
            60f to 0xB59B69, 72f to 0x9C9272, 80f to 0x8C9080, 90f to 0x7C8478,
        ),
        SolarBody.URANUS to CloudLook(
            .977f, .03f, -90f to 0x9CCFD6, -45f to 0x93D2DA, 0f to 0x98D6DC, 30f to 0xA2DCE0, 48f to 0xB4E5E7, 62f to 0xC8EFEE, 90f to 0xD8F5F2,
        ),
        SolarBody.NEPTUNE to CloudLook(
            .983f, .30f, -90f to 0x6A9BDD, -72f to 0x86B2EC, -60f to 0x6394DA, -44f to 0x7DACEA, -36f to 0xA9CCF5, -31f to 0x6E9FE2, -12f to 0x6B9CE0,
            8f to 0x7FAEEA, 26f to 0x6C9BE0, 45f to 0x7AA8E8, 90f to 0x5F8ED6,
        ),
        SolarBody.VENUS to CloudLook(
            1f, .55f, -90f to 0xF4E6C2, -62f to 0xD9B982, -44f to 0xF0DDB0, -28f to 0xDFC08A, -12f to 0xF6EACB, 0f to 0xE8CD9A, 12f to 0xF6EACB,
            28f to 0xDFC08A, 44f to 0xF0DDB0, 62f to 0xD9B982, 90f to 0xF4E6C2,
        ),
    )
}

// Anneaux de Saturne, en rayons de la planète : C, B, division de Cassini, A avec la division d'Encke.
private val RingStops = listOf(
    1.2f to 0, 1.235f to 0, 1.25f to 0x28A08C70, 1.40f to 0x38A89474, 1.51f to 0x50B09A78, 1.53f to 0xC0C8AE84.toInt(), 1.60f to 0xD8D2B78C.toInt(),
    1.64f to 0xC8C2A67C.toInt(), 1.72f to 0xF2E6CFA4.toInt(), 1.78f to 0xE8D8BE92.toInt(), 1.85f to 0xF8EFDBB4.toInt(), 1.94f to 0xF0E2CAA0.toInt(),
    1.952f to 0x189A8868, 1.975f to 0x0C9A8868, 1.99f to 0x209A8868, 2.022f to 0x189A8868, 2.030f to 0xB4C2AC86.toInt(), 2.09f to 0xA8BBA680.toInt(),
    2.15f to 0xB0C4AF8A.toInt(), 2.20f to 0xA8BEA984.toInt(), 2.214f to 0x68A89878, 2.228f to 0xA0B8A480.toInt(), 2.262f to 0x98B4A07C.toInt(),
    2.272f to 0, 2.3f to 0,
)

/** Une ligne de `size` cases où les couleurs glissent d'un repère à l'autre. */
private fun strip(size: Int, stops: List<Pair<Float, Int>>, from: Float, to: Float): BitmapShader {
    val pixels = IntArray(size) {
        val at = from + (to - from) * (it + .5f) / size
        val next = stops.indexOfFirst { stop -> stop.first >= at }.coerceAtLeast(1)
        val (low, a) = stops[next - 1]
        val (high, b) = stops[next]
        val t = ((at - low) / (high - low)).coerceIn(0f, 1f)
        fun channel(shift: Int) = ((a ushr shift and 255) + ((b ushr shift and 255) - (a ushr shift and 255)) * t).toInt() shl shift
        channel(24) or channel(16) or channel(8) or channel(0)
    }
    return BitmapShader(Bitmap.createBitmap(pixels, size, 1, Bitmap.Config.ARGB_8888), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        .apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
}
