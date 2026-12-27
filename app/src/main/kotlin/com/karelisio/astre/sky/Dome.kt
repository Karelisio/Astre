package com.karelisio.astre.sky

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.karelisio.astre.astro.IssPass
import com.karelisio.astre.astro.IssPass.Companion.TRACK

/**
 * Un passage de l'ISS sur la voûte du ciel vue de face : l'horizon, de `x - radius` à `x + radius` à la hauteur `y`, et le chemin au-dessus,
 * clair et de plus en plus vif là où elle brille, en pointillé dans l'ombre. `ink` : couleur du chemin ; `faint` : celle de la voûte.
 */
internal fun drawDome(canvas: Canvas, pass: IssPass, x: Float, y: Float, radius: Float, dp: Float, ink: Int, faint: Int) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = dp
        color = faint
    }
    canvas.drawArc(x - radius, y - radius, x + radius, y + radius, 180f, 180f, false, paint)
    canvas.drawLine(x - radius * 1.04f, y, x + radius * 1.04f, y, paint)
    fun px(i: Int) = x + radius * pass.across(i)
    fun py(i: Int) = y - radius * pass.track[3 * i + 2]
    val rgb = ink and 0xFFFFFF
    val lit = (0 until TRACK).filter { pass.isVisible(pass.time(it)) }
    // Dans l'ombre de la Terre : des tirets.
    paint.color = 0x66000000 or rgb
    for (i in 1 until TRACK) {
        if (!pass.isVisible(pass.time(i)) && i / 4 % 2 == 1 && pass.track[3 * i + 2] > 0 && pass.track[3 * i - 1] > 0) canvas.drawLine(px(i - 1), py(i - 1), px(i), py(i), paint)
    }
    val end = lit.lastOrNull() ?: return
    val path = Path()
    for (i in lit) if (path.isEmpty) path.moveTo(px(i), py(i)) else path.lineTo(px(i), py(i))
    paint.color = -1
    for ((width, alpha) in listOf(7f to 0x30, 2.2f to 0xFF)) {
        paint.strokeWidth = width * dp
        paint.shader = LinearGradient(px(lit.first()), py(lit.first()), px(end), py(end), (alpha / 4) shl 24 or rgb, alpha shl 24 or rgb, Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)
    }
    paint.shader = null
    paint.style = Paint.Style.FILL
    paint.color = 0x40000000 or rgb
    canvas.drawCircle(px(end), py(end), 7 * dp, paint)
    paint.color = 0xFF000000.toInt() or rgb
    canvas.drawCircle(px(end), py(end), 3.4f * dp, paint)
}
