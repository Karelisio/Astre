package com.karelisio.astre.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.window.SplashScreenView
import androidx.core.animation.doOnEnd
import androidx.core.graphics.withTranslation
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Le démarrage : l'étoile de l'icône s'allume, puis se fond dans le vrai ciel, qui se peuple derrière elle. Le ciel est déjà là : rien n'attend. */
internal fun SplashScreenView.kindle(red: Boolean, onEnd: () -> Unit) {
    fun end() {
        remove()
        onEnd()
    }
    val icon = iconView
    if (icon == null || !ValueAnimator.areAnimatorsEnabled()) return end()
    val spark = Spark(context, red, icon.width / 2f, icon.x + icon.width / 2f, icon.y + icon.height / 2f)
    addView(spark, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    val ground = background?.mutate()
    ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 900
        interpolator = LinearInterpolator()
        addUpdateListener {
            val t = it.animatedValue as Float
            spark.time = t
            ground?.alpha = (255 * (1 - eased((t - .15f) / .5f))).toInt()
            icon.kindle(t)
        }
        doOnEnd { end() }
        start()
    }
}

/** L'icône s'enfle en s'allumant, puis devient un point parmi les autres. */
internal fun View.kindle(time: Float) {
    val size = 1 + .10f * sin(PI.toFloat() * (time / .4f).coerceIn(0f, 1f)) - .92f * eased((time - .3f) / .6f)
    scaleX = size
    scaleY = size
    alpha = 1 - eased((time - .6f) / .35f)
}

/** La lumière de l'étoile de l'icône, autour de (`x`, `y`), à l'instant `time`, de 0 à 1. */
internal class Spark(context: Context, red: Boolean, private val radius: Float, private val centerX: Float, private val centerY: Float) : View(context) {
    var time = 0f
        set(value) {
            field = value
            invalidate()
        }
    private val gold = if (red) 0xFF0000 else 0xFFD98A
    private val white = if (red) 0xFF0000 else 0xFFF6E4
    private fun light(vararg stops: Pair<Float, Int>) = Paint().apply {
        blendMode = BlendMode.PLUS
        shader = RadialGradient(0f, 0f, 1f, stops.map { it.second }.toIntArray(), stops.map { it.first }.toFloatArray(), Shader.TileMode.CLAMP)
    }

    private fun tint(rgb: Int, alpha: Float) = (255 * alpha).toInt() shl 24 or rgb

    // Une chute douce, sans marche visible.
    private val halo = light(*Array(17) { i -> (i / 16f).let { r -> r to tint(if (i == 0) white else gold, (.75f * exp(-r / .13f) + .10f * exp(-r / .4f)) * (1 - r)) } })
    private val ring = light(0f to tint(gold, 0f), .55f to tint(gold, 0f), .80f to tint(gold, .03f), .92f to tint(gold, .12f), .965f to tint(gold, .7f), .98f to tint(gold, .95f), 1f to tint(gold, 0f))

    override fun onDraw(canvas: Canvas) = canvas.withTranslation(centerX, centerY) {
        // La lueur monte vite, déborde, puis se retire avec l'étoile.
        val lit = eased(time / .3f) * (1 - eased((time - .35f) / .6f))
        glow(halo, radius * (.6f + 1.4f * eased(time / .45f)) * (1 - .6f * eased((time - .4f) / .6f)), lit)
        val away = ((time - .22f) / .78f).coerceIn(0f, 1f)
        glow(ring, radius * (.3f + 5.5f * (1 - (1 - away) * (1 - away))), .7f * (1 - away) * eased(away / .1f))
    }

    private fun Canvas.glow(paint: Paint, reach: Float, alpha: Float) {
        if (alpha <= 0) return
        paint.alpha = (255 * alpha).toInt()
        save()
        scale(reach, reach)
        drawCircle(0f, 0f, 1f, paint)
        restore()
    }
}

private fun eased(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
