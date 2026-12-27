package com.karelisio.astre.sky

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.karelisio.astre.astro.IssPass
import com.karelisio.astre.astro.IssPass.Companion.TRACK
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Le passage de l'ISS dans le ciel : un ruban de lumière là où on la voit, des tirets là où elle est dans l'ombre, et une traîne
 * derrière elle. Redessiné à chaque image, sans allocation tant que le passage ne change pas.
 */
internal class Trail(private val dp: Float, private val red: Boolean) {
    /** Passage à montrer, ou null ; un changement se fait en fondu. */
    var pass: IssPass? = null
    private var shown: IssPass? = null
    private var strength = 0f

    /** Heures du début et de la fin de ce que l'on voit, et leur place sur l'écran si elle y est. */
    val hours = arrayOf("", "")
    val hourX = FloatArray(2)
    val hourY = FloatArray(2)
    val hourAlpha = FloatArray(2)

    private val vertices = FloatArray(4 * TRACK)
    private val texture = FloatArray(4 * TRACK) { if (it % 4 == 2) 1f else 0f }
    private val colors = IntArray(2 * TRACK)
    private val x = FloatArray(TRACK)
    private val y = FloatArray(TRACK)
    private val seen = BooleanArray(TRACK)
    private val paint = Paint().apply {
        blendMode = BlendMode.PLUS
        // En travers du ruban : un cœur net dans une lueur.
        shader = LinearGradient(
            0f, 0f, 1f, 0f, IntArray(33) { (255 * (.70f * exp(-square((it / 16f - 1) / .13f)) + .30f * square(1 - abs(it / 16f - 1)))).toInt() shl 24 or 0xFFFFFF }, null, Shader.TileMode.CLAMP,
        )
    }

    /** `ghost` : 1 la nuit, moins en plein jour. */
    fun draw(canvas: Canvas, view: Viewpoint, epochMillis: Long, seconds: Float, ghost: Float, animate: Boolean) {
        val same = shown === pass
        if (!same && (strength < .02f || !animate)) {
            shown = pass
            strength = 0f
            pass?.let(::nameHours)
        }
        val goal = if (shown === pass) 1f else 0f
        strength += (goal - strength) * if (animate) 1 - exp(-seconds / .25f) else 1f
        hourAlpha.fill(0f)
        val pass = shown ?: return
        for (i in 0 until TRACK) {
            seen[i] = view.project(pass.track[3 * i], pass.track[3 * i + 1], pass.track[3 * i + 2])
            x[i] = view.x
            y[i] = view.y
        }
        for (i in 0 until TRACK) {
            val time = pass.time(i)
            val lit = pass.isVisible(time)
            // Depuis combien de secondes elle est passée là.
            val since = (epochMillis - time) / 1000f
            val comet = if (since < 0) 0f else exp(-since / 18)
            val low = (pass.track[3 * i + 2] / .16f).coerceIn(0f, 1f)
            val a = if (i == 0 || !seen[i - 1]) i else i - 1
            val b = if (i == TRACK - 1 || !seen[i + 1]) i else i + 1
            val dx = x[b] - x[a]
            val dy = y[b] - y[a]
            val half = (if (lit) 11f else 4f) * dp / hypot(dx, dy).coerceAtLeast(1e-3f)
            vertices[4 * i] = x[i] + dy * half
            vertices[4 * i + 1] = y[i] - dx * half
            vertices[4 * i + 2] = x[i] - dy * half
            vertices[4 * i + 3] = y[i] + dx * half
            val alpha = if (!seen[i]) 0f else if (lit) .55f + .45f * comet else if (i / 2 % 2 == 0) .42f else 0f
            val color = (255 * alpha * low * strength * ghost).toInt() shl 24 or if (red) 0xFF0000 else if (lit) STATION else 0xA9BCF5
            colors[2 * i] = color
            colors[2 * i + 1] = color
        }
        canvas.drawVertices(Canvas.VertexMode.TRIANGLE_STRIP, 4 * TRACK, vertices, 0, texture, 0, colors, 0, null, 0, 0, paint)
        val sight = pass.sight ?: return
        for (k in 0..1) {
            val time = (if (k == 0) sight.start else sight.end).epochMillis
            val i = ((time - pass.time(0)).toFloat() / (pass.time(1) - pass.time(0))).toInt().coerceIn(0, TRACK - 1)
            if (!seen[i]) continue
            hourX[k] = x[i]
            hourY[k] = y[i]
            hourAlpha[k] = strength * ghost
        }
    }

    private fun nameHours(pass: IssPass) {
        val sight = pass.sight ?: return
        hours[0] = HourFormat.format(Instant.ofEpochMilli(sight.start.epochMillis).atZone(ZoneId.systemDefault()))
        hours[1] = HourFormat.format(Instant.ofEpochMilli(sight.end.epochMillis).atZone(ZoneId.systemDefault()))
    }

    private fun square(x: Float) = x * x

    private companion object {
        val HourFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
