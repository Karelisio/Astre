package com.karelisio.astre.sky

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import android.util.Half
import androidx.core.graphics.createBitmap
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.SolarBody
import java.nio.ShortBuffer
import java.time.Instant
import kotlin.math.sin

/**
 * Le ciel et sa lumière à un instant donné. Construit hors du fil principal, puis lu par le dessin. `light` : hauteur du Soleil
 * à garder pour la lumière, quand le temps file trop vite pour montrer chaque jour.
 */
class Ephemeris(instant: Instant, place: Place, atmosphere: Atmosphere, light: Float? = null, orbit: Orbit? = null) {
    val sky = Sky(instant, place, orbit)

    /** Lumière du ciel autour du Soleil : voir [Atmosphere.fill]. */
    val light: BitmapShader
    val sunTint = FloatArray(3)
    val moonTint = FloatArray(3)
    val sunAltitude = light ?: sky.altitude(sky.directions, SolarBody.SUN.ordinal)

    /** Magnitude la plus faible visible au zénith. */
    val faintest: Float

    init {
        val moonAltitude = sky.altitude(sky.directions, SolarBody.MOON.ordinal)
        val grid = FloatArray(3 * Atmosphere.WIDTH * Atmosphere.HEIGHT)
        atmosphere.fill(sunAltitude, grid)
        this.light = floatShader(grid, Atmosphere.WIDTH, Shader.TileMode.CLAMP)
        atmosphere.tint(sunAltitude, sunTint)
        atmosphere.tint(moonAltitude, moonTint)
        val lit = sky.illumination[SolarBody.MOON.ordinal]
        faintest = faintestMagnitude(sunAltitude) - 1.4f * lit * lit * (3 * sin(moonAltitude / DEGREES)).coerceIn(0f, 1f)
    }
}

/** Texture de nombres rouge, vert, bleu à la suite, lue telle quelle par un RuntimeShader (`setInputBuffer`). */
@SuppressLint("HalfFloat") // copyPixelsFromBuffer attend justement des demi-flottants
internal fun floatShader(rgb: FloatArray, width: Int, tileX: Shader.TileMode): BitmapShader {
    val pixels = ShortBuffer.allocate(rgb.size / 3 * 4)
    for (i in rgb.indices step 3) {
        for (c in 0 until 3) pixels.put(Half.toHalf(rgb[i + c]))
        pixels.put(Half.toHalf(1f))
    }
    pixels.rewind()
    val bitmap = createBitmap(width, rgb.size / 3 / width, Bitmap.Config.RGBA_F16)
    bitmap.copyPixelsFromBuffer(pixels)
    return BitmapShader(bitmap, tileX, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
}
