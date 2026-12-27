package com.karelisio.astre.sky

import com.karelisio.astre.astro.Sky
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

internal const val DEGREES = (180 / PI).toFloat()

const val MIN_FIELD = 3f
const val MAX_FIELD = 110f

/**
 * Ce que montre l'écran : une direction de visée, un roulis et un champ. Projection stéréographique, vue de l'intérieur de la
 * sphère : face au sud, l'est est à gauche ; ou celle d'un objectif, selon [bend]. Repère du ciel : x est, y nord, z haut, comme
 * [com.karelisio.astre.astro.Sky.matrix].
 */
class Viewpoint {
    /** Par lignes, dans le repère du ciel : la droite de l'écran, son haut, la direction de visée. */
    val axes = FloatArray(9)

    /** Angle couvert par le grand côté de l'écran, en degrés. */
    var field = 75f
        set(value) {
            field = value.coerceIn(MIN_FIELD, MAX_FIELD)
            updateScale()
        }

    /**
     * Distance du point d'où la sphère est projetée à son centre : 1 pour la projection stéréographique, 0 pour celle d'un appareil
     * photo, où les droites restent droites. Entre les deux, l'une devient l'autre sans saut.
     */
    var bend = 1f
        set(value) {
            field = value
            updateScale()
        }
    var width = 1f
        private set
    var height = 1f
        private set
    val centerX get() = width / 2
    val centerY get() = height / 2

    /** Pixels par unité du plan de projection, où un astre à l'angle a du centre tombe à la distance sin a / ([bend] + cos a). */
    var scale = 1f
        private set
    val pixelsPerDegree get() = scale / (1 + bend) / DEGREES

    /** Cosinus de l'écart au centre au-delà duquel plus rien ne se projette. */
    val farthest get() = .1f - .6f * bend

    val azimuth get() = (atan2(axes[6], axes[7]) * DEGREES).let { if (it < 0) it + 360 else it }
    val altitude get() = asin(axes[8].coerceIn(-1f, 1f)) * DEGREES
    val roll get() = atan2(axes[2], axes[5]) * DEGREES

    /** Dernier point calculé par [project]. */
    var x = 0f
        private set
    var y = 0f
        private set

    init {
        updateScale()
    }

    fun resize(width: Float, height: Float) {
        this.width = width
        this.height = height
        updateScale()
    }

    private fun updateScale() {
        val half = field / DEGREES / 2
        scale = max(width, height) / 2 * (bend + cos(half)) / sin(half)
    }

    /** Oriente la vue. `q` amène le repère de l'écran (x droite, y haut, z vers l'observateur) dans celui du ciel. */
    fun orient(q: FloatArray) {
        val (x, y, z, w) = q
        axes[0] = 1 - 2 * (y * y + z * z)
        axes[1] = 2 * (x * y + z * w)
        axes[2] = 2 * (x * z - y * w)
        axes[3] = 2 * (x * y - z * w)
        axes[4] = 1 - 2 * (x * x + z * z)
        axes[5] = 2 * (y * z + x * w)
        axes[6] = -2 * (x * z + y * w)
        axes[7] = -2 * (y * z - x * w)
        axes[8] = 2 * (x * x + y * y) - 1
    }

    /** Place la direction du ciel (est, nord, haut) sur l'écran, dans [x] et [y]. Faux si elle est derrière l'observateur. */
    fun project(east: Float, north: Float, up: Float): Boolean {
        val depth = axes[6] * east + axes[7] * north + axes[8] * up
        if (depth < farthest) return false
        val k = scale / (bend + depth)
        x = centerX + k * (axes[0] * east + axes[1] * north + axes[2] * up)
        y = centerY - k * (axes[3] * east + axes[4] * north + axes[5] * up)
        return true
    }

    /** Même chose pour le vecteur `index` d'un tableau équatorial J2000. */
    fun project(sky: Sky, vectors: FloatArray, index: Int): Boolean {
        val m = sky.matrix
        val x = vectors[3 * index]
        val y = vectors[3 * index + 1]
        val z = vectors[3 * index + 2]
        return project(m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z)
    }

    /** Cosinus de l'écart au centre d'un point du plan de projection, `s` étant le carré de sa distance au centre. */
    fun depth(s: Float) = (sqrt(1 + s - s * bend * bend) - s * bend) / (1 + s)

    /** Direction du ciel (est, nord, haut) sous un point de l'écran. */
    fun unproject(x: Float, y: Float, out: FloatArray) {
        val right = (x - centerX) / scale
        val up = (centerY - y) / scale
        val depth = depth(right * right + up * up)
        val k = bend + depth
        for (i in 0 until 3) out[i] = k * right * axes[i] + k * up * axes[3 + i] + depth * axes[6 + i]
    }

    /** Hauteur de visée, en degrés, qui amène sous le point (x, y) une direction de hauteur `altitude`, sans roulis. */
    fun altitudeToPlace(altitude: Float, x: Float, y: Float): Float {
        val right = (x - centerX) / scale
        val up = (centerY - y) / scale
        val depth = depth(right * right + up * up)
        val k = bend + depth
        val length = hypot(k * up, depth)
        return (asin((sin(altitude / DEGREES) / length).coerceIn(-1f, 1f)) - atan2(k * up, depth)) * DEGREES
    }

    /** Écart d'azimut, en degrés, entre le point (x, y) et le centre de l'écran quand on vise la hauteur `aim`, sans roulis. */
    fun azimuthOffset(aim: Float, x: Float, y: Float): Float {
        val right = (x - centerX) / scale
        val up = (centerY - y) / scale
        val depth = depth(right * right + up * up)
        val k = bend + depth
        return atan2(k * right, depth * cos(aim / DEGREES) - k * up * sin(aim / DEGREES)) * DEGREES
    }
}
