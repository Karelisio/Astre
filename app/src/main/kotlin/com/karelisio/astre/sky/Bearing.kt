package com.karelisio.astre.sky

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Par où tourner pour passer de ce que l'on vise à un astre. Réutilisé d'une image à l'autre, sans allocation. */
class Bearing {
    /** Écart sur la sphère, en degrés, de 0 à 180. */
    var distance = 0f
        private set

    /** Direction de la flèche sur l'écran, en radians, comme les angles de Canvas : 0 à droite, π/2 vers le bas. */
    var arrow = 0f
        private set

    // Part de l'écart vers la droite et vers le haut, horizon droit, quel que soit le roulis du téléphone.
    private var right = 0f
    private var up = 0f

    /**
     * `axes` : voir [Viewpoint.axes] ; puis la direction de l'astre (est, nord, haut). Le chemin est le plus court sur la sphère, mais
     * de moins en moins par-dessus la tête quand l'astre passe derrière soi : on se retourne, on ne bascule pas en arrière.
     */
    fun aim(axes: FloatArray, east: Float, north: Float, height: Float) {
        val fx = axes[6]
        val fy = axes[7]
        val fz = axes[8]
        val ahead = fx * east + fy * north + fz * height
        val flat = hypot(fx, fy).coerceAtLeast(1e-4f)
        val toRight = (fy * east - fx * north) / flat
        val toUp = (height - fz * ahead) / flat
        distance = atan2(hypot(toRight, toUp), ahead) * DEGREES
        val turning = if (ahead < 0) (1 + ahead).coerceIn(0f, 1f) else 1f
        right = toRight
        up = toUp * turning * turning
        // Pile derrière soi, les deux côtés se valent : à droite.
        if (abs(right) < 1e-3f && ahead < 0) right = 1e-3f
        val length = hypot(right, up).coerceAtLeast(1e-6f)
        right /= length
        up /= length
        // L'écran peut être penché : l'horizon y suit le roulis.
        val roll = atan2(axes[2], axes[5])
        arrow = atan2(-up * cos(roll) + right * sin(roll), right * cos(roll) + up * sin(roll))
    }

    /** « encore 40° vers la gauche et un peu plus haut ». `coarse` : par grands paliers, pour ne pas lasser TalkBack. */
    fun words(coarse: Boolean = false): String {
        val step = if (coarse) (if (distance > 30) 30 else 10) else if (distance > 20) 5 else 1
        val degrees = ((distance / step).roundToInt() * step).coerceAtLeast(step)
        val side = if (right > 0) "droite" else "gauche"
        if (distance > 120) return "derrière toi, tourne-toi par la $side"
        val sideways = abs(right) > .26f
        val vertical = abs(up) > .26f
        val height = if (up > 0) "haut" else "bas"
        return "encore $degrees° " + when {
            !vertical -> "vers la $side"
            !sideways -> "vers le $height"
            abs(right) >= abs(up) -> "vers la $side et un peu plus $height"
            else -> "vers le $height et un peu à $side"
        }
    }
}

/** Écart, en degrés, sous lequel l'astre est dans le viseur, puis au-delà duquel il en sort : d'autant plus fin que l'on zoome. */
fun lockAngle(field: Float, locked: Boolean): Float = (field * .03f).coerceIn(.3f, 2.5f) * if (locked) 1.7f else 1f

/** Angle ramené entre -180 et 180 degrés. */
internal fun turn(degrees: Float) = (degrees + 180).mod(360f) - 180
