package com.karelisio.astre.sky

import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// Quaternions unitaires x, y, z, w dans des FloatArray(4), comme ceux des capteurs Android. Aucune allocation ; `out` peut être une entrée.

/** Rotation `a` appliquée après `b`. */
internal fun multiply(a: FloatArray, b: FloatArray, out: FloatArray) {
    val x = a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1]
    val y = a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0]
    val z = a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3]
    val w = a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]
    out[0] = x
    out[1] = y
    out[2] = z
    out[3] = w
}

/** Tourne de `degrees` autour de l'axe x (0) ou z (2) du repère de départ, avant `q`. */
internal fun turnBefore(q: FloatArray, axis: Int, degrees: Float) {
    val half = Math.toRadians(degrees / 2.0)
    val s = sin(half).toFloat()
    val c = cos(half).toFloat()
    val (x, y, z, w) = q
    if (axis == 0) {
        q[0] = w * s + x * c
        q[1] = y * c + z * s
        q[2] = z * c - y * s
        q[3] = w * c - x * s
    } else {
        q[0] = x * c + y * s
        q[1] = y * c - x * s
        q[2] = w * s + z * c
        q[3] = w * c - z * s
    }
}

/** Du quaternion `from` (t = 0) à `to` (t = 1) par le plus court chemin : q et -q sont la même orientation. */
internal fun slerp(from: FloatArray, to: FloatArray, t: Float, out: FloatArray) {
    val dot = from[0] * to[0] + from[1] * to[1] + from[2] * to[2] + from[3] * to[3]
    val sign = if (dot < 0) -1 else 1
    val angle = acos((dot * sign).coerceAtMost(1f))
    val sine = sin(angle)
    val a = if (sine < 1e-4f) 1 - t else sin((1 - t) * angle) / sine
    val b = sign * if (sine < 1e-4f) t else sin(t * angle) / sine
    var norm = 0f
    for (i in 0 until 4) {
        out[i] = a * from[i] + b * to[i]
        norm += out[i] * out[i]
    }
    norm = sqrt(norm)
    for (i in 0 until 4) out[i] /= norm
}
