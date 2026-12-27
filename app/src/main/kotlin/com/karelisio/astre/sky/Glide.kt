package com.karelisio.astre.sky

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.withSign

/**
 * Un trajet qui part et s'arrête sans à-coup, en un temps fixé : amples accélération et freinage. Relancé en route par [aim], il garde
 * son élan. Sans allocation.
 */
internal class Glide {
    var value = 0.0
        private set

    /** Par seconde. */
    var speed = 0.0
        private set
    private var push = 0.0 // accélération
    private val c = DoubleArray(6)
    private var seconds = 0f
    private var time = 0f

    val moving get() = time < seconds

    /** Part du trajet déjà faite, en temps, de 0 à 1. */
    val progress get() = if (moving) time / seconds else 1f

    fun aim(goal: Double, seconds: Float) {
        // Le seul polynôme de degré 5 qui parte de l'élan présent et arrive au but, immobile.
        val v = speed * seconds
        val a = push * seconds * seconds
        val way = goal - value
        c[0] = value
        c[1] = v
        c[2] = a / 2
        c[3] = 10 * way - 6 * v - 1.5 * a
        c[4] = -15 * way + 8 * v + 1.5 * a
        c[5] = 6 * way - 3 * v - .5 * a
        this.seconds = seconds
        time = 0f
    }

    fun advance(elapsed: Float) {
        if (!moving) return
        time = (time + elapsed).coerceAtMost(seconds)
        val t = progress.toDouble()
        value = c[0] + t * (c[1] + t * (c[2] + t * (c[3] + t * (c[4] + t * c[5]))))
        speed = if (moving) (c[1] + t * (2 * c[2] + t * (3 * c[3] + t * (4 * c[4] + t * 5 * c[5])))) / seconds else 0.0
        push = if (moving) (2 * c[2] + t * (6 * c[3] + t * (12 * c[4] + t * 20 * c[5]))) / seconds / seconds else 0.0
    }

    /** Continue comme si tout, but compris, était décalé d'autant. */
    fun slide(by: Double) {
        c[0] += by
        value += by
    }

    /** S'arrête net ; `keep` : ne fait que se recaler, en gardant l'élan. */
    fun stop(at: Double, keep: Boolean = false) {
        value = at
        if (keep) return
        speed = 0.0
        push = 0.0
        seconds = 0f
        time = 0f
    }
}

/** Au plus tant de tours visibles : au-delà, le ciel ne serait plus que du bruit. */
internal const val MOST = 1.25

/**
 * Ce qu'il reste à parcourir d'un long chemin, en sautant les tours entiers : même arrivée, `most` tours au plus. Dans le même sens dès
 * que `most` vaut un tour ; un demi donne le plus court chemin.
 */
internal fun shortened(way: Double, period: Double, most: Double = MOST): Double {
    val turns = abs(way) / period
    return if (turns <= most) way else way - (floor(turns - (most - 1)) * period).withSign(way)
}

/**
 * Ce qui tourne en rond pendant un voyage dans le temps : la voûte, l'horloge, les saisons. Des mois en trois secondes feraient des
 * dizaines de tours, un stroboscope : [lag] retarde ce cycle, en millisecondes, le temps de sauter les tours entiers. Nul à l'arrêt.
 */
internal class Cycle(private val period: Double) {
    private val glide = Glide()
    private var skipped = 0.0
    val lag get() = glide.value

    /** Par seconde. */
    val speed get() = glide.speed

    /** `way` : le chemin du voyage. Rend celui que l'on verra. */
    fun aim(way: Double, seconds: Float, most: Double = MOST): Double {
        val seen = shortened(way - lag, period, most)
        skipped = way - lag - seen
        glide.aim(lag - (way - seen), seconds)
        return seen
    }

    fun advance(elapsed: Float) {
        glide.advance(elapsed)
        // Au plus vite du voyage, personne ne voit changer d'année : l'arrivée, elle, est exacte.
        if (skipped != 0.0 && glide.progress >= .5f) {
            glide.slide(skipped)
            skipped = 0.0
        }
        if (!glide.moving) glide.stop(0.0)
    }

    fun stop() {
        skipped = 0.0
        glide.stop(0.0)
    }

    companion object {
        const val DAY = 86_400_000.0
        const val SIDEREAL_DAY = DAY / 1.00273790935
        const val YEAR = 365.2422 * DAY
    }
}
