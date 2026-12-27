package com.karelisio.astre.sky

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.withTranslation
import kotlin.math.sin

/**
 * L'ISS vue du dessus, un peu de biais, à ses vraies proportions : une poutre de 109 m, huit ailes de panneaux solaires, des
 * radiateurs blancs et la file des modules. Dessinée en mètres. Sans allocation une fois créée.
 */
internal class StationPortrait(private val red: Boolean) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glint = haloPaint()
    private val halos = Halos(2)
    private val tilt = Matrix().apply {
        setPolyToPoly(floatArrayOf(-60f, -40f, 60f, -40f, 60f, 40f, -60f, 40f), 0, floatArrayOf(-50f, -27f, 50f, -27f, 58f, 31f, -58f, 31f), 0, 4)
    }

    // La lumière vient d'en haut à gauche. Deux teintes d'ailes : le reflet change d'une rangée à l'autre.
    private val warm = sweep(-58f, -40f, 58f, 44f, 0xFFE7B0, 0xE0A048, 0xA86A2A)
    private val deep = sweep(-58f, -40f, 58f, 44f, 0xF2C172, 0xC4853A, 0x86521F)
    private val metal = sweep(0f, -2.6f, 0f, 2.6f, 0xFFFFFF, 0xC9D0DE, 0x5C6579)
    private val hull = sweep(-2.6f, 0f, 2.6f, 0f, 0xFFFFFF, 0xCFD5E1, 0x4F586C)
    private val white = sweep(-20f, 4f, 20f, 30f, 0xFFFFFF, 0xDCE3EF, 0x99A3B8)

    fun draw(canvas: Canvas, x: Float, y: Float, size: Float, seconds: Float) {
        val scale = size / 128
        canvas.save()
        canvas.translate(x, y)
        // Inclinée vers nous : le bord du bas est plus proche.
        canvas.scale(scale, scale)
        canvas.rotate(-22f + 1.5f * sin(seconds * .25f))
        canvas.concat(tilt)
        // Les modules, de Zvezda à l'arrière jusqu'à Harmony et ses deux laboratoires, passent sous la poutre.
        canvas.module(-1.6f, 14f, 1.6f, 34f)
        canvas.panel(-13f, 27.4f, 11.4f, 2.8f, deep, 0)
        canvas.panel(1.6f, 27.4f, 11.4f, 2.8f, deep, 0)
        canvas.module(-2f, 3f, 2f, 15f)
        canvas.module(-2.2f, -24f, 2.2f, 3f)
        canvas.tube(-13f, -23f, -2.2f, -18.6f)
        canvas.tube(2.2f, -23.4f, 9f, -19f)
        canvas.tube(-9f, -11.6f, -2.2f, -8f)
        for (side in intArrayOf(-1, 1)) {
            // Radiateurs.
            for (i in 0..2) canvas.panel(side * 13f - 5.4f + 3.7f * i, 3f, 3.4f, 20f, white, 6)
            for (at in floatArrayOf(34f, 49f)) for (up in intArrayOf(-1, 1)) {
                val left = side * at - 5.8f
                val shader = if ((up == 1) == (at == 34f)) warm else deep
                canvas.panel(left, if (up == 1) 3f else -38f, 5.2f, 35f, shader, 16)
                canvas.panel(left + 6.4f, if (up == 1) 3f else -38f, 5.2f, 35f, shader, 16)
                fill(0xF2E8D2)
                canvas.drawRect(left + 5.5f, if (up == 1) 1f else -38.6f, left + 6.1f, if (up == 1) 38.6f else -1f, paint)
            }
        }
        // La poutre, en treillis.
        paint.shader = metal
        canvas.drawRoundRect(-54.5f, -2f, 54.5f, 2f, .8f, .8f, paint)
        fill(0x3A4356)
        paint.strokeWidth = .35f
        for (i in 0 until 36) canvas.drawLine(-54f + 3 * i, if (i % 2 == 0) -1.6f else 1.6f, -51f + 3 * i, if (i % 2 == 0) 1.6f else -1.6f, paint)
        paint.shader = null
        halos.clear()
        val shine = .75f + .25f * sin(seconds * .9f)
        halos.add(49f, -30f, 15 * shine, if (red) 0xFF0000 else 0xFFE9BC, .8f * shine)
        canvas.drawVertices(Canvas.VertexMode.TRIANGLES, 6 * halos.triangles, halos.vertices, 0, halos.texture, 0, halos.colors, 0, null, 0, 0, glint)
        canvas.restore()
    }

    /** Module cylindrique, dans la longueur de la station. */
    private fun Canvas.module(left: Float, top: Float, right: Float, bottom: Float) {
        paint.shader = hull
        drawRoundRect(left, top, right, bottom, 1f, 1f, paint)
        fill(0x4A5368)
        paint.strokeWidth = .3f
        var y = top + 4
        while (y < bottom - 1) {
            drawLine(left, y, right, y, paint)
            y += 5
        }
    }

    /** Module posé en travers. */
    private fun Canvas.tube(left: Float, top: Float, right: Float, bottom: Float) {
        withTranslation(0f, (top + bottom) / 2) {
            paint.shader = metal
            drawRoundRect(left, top - (top + bottom) / 2, right, bottom - (top + bottom) / 2, 1f, 1f, paint)
        }
    }

    /** Panneau plat, quadrillé en `cells` rangées. */
    private fun Canvas.panel(left: Float, top: Float, width: Float, height: Float, shader: Shader, cells: Int) {
        paint.shader = shader
        drawRect(left, top, left + width, top + height, paint)
        fill(0x1A0E06)
        paint.alpha = 110
        paint.strokeWidth = .28f
        for (i in 1 until cells) drawLine(left, top + height * i / cells, left + width, top + height * i / cells, paint)
        if (cells > 6) drawLine(left + width / 2, top, left + width / 2, top + height, paint)
    }

    private fun fill(rgb: Int) {
        paint.shader = null
        paint.color = tone(rgb)
    }

    private fun sweep(x0: Float, y0: Float, x1: Float, y1: Float, vararg colors: Int) =
        LinearGradient(x0, y0, x1, y1, IntArray(colors.size) { tone(colors[it]) }, null, Shader.TileMode.CLAMP)

    /** En nuit rouge, seule la clarté compte. */
    private fun tone(rgb: Int): Int {
        if (!red) return 0xFF000000.toInt() or rgb
        val light = (.30f * (rgb shr 16 and 255) + .59f * (rgb shr 8 and 255) + .11f * (rgb and 255)).toInt()
        return 0xFF000000.toInt() or (light shl 16)
    }
}
