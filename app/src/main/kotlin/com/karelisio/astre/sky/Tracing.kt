package com.karelisio.astre.sky

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

/**
 * Comment une constellation se dessine, d'étoile en étoile : la plume part de la plus brillante et avance partout à la même allure,
 * sur toutes les branches à la fois. Une figure en plusieurs morceaux part de l'étoile la plus brillante de chacun.
 *
 * Les traits sont numérotés dans l'ordre de `lines`, dont les étoiles sont rangées par éclat ; `length` : longueur d'un trait. Les
 * instants vont de 0 à 1.
 */
internal class Tracing(lines: Array<IntArray>, length: (Int, Int) -> Float) {
    val stars: IntArray = lines.flatMap { it.asIterable() }.distinct().sorted().toIntArray()

    /** Quand la plume atteint chaque étoile de [stars]. */
    val reached = FloatArray(stars.size)

    val start: FloatArray
    val end: FloatArray

    /** Vrai pour un trait dessiné de sa seconde étoile vers la première. */
    val backward: BooleanArray

    /** Longueur du plus long chemin de la plume. */
    val longest: Float

    init {
        val links = lines.flatMap { line -> line.asIterable().zipWithNext { a, b -> Triple(stars.indexOf(a), stars.indexOf(b), length(a, b)) } }
        // Les plus courts chemins de Dijkstra, sur quelques dizaines d'étoiles.
        reached.fill(Float.POSITIVE_INFINITY)
        val left = stars.indices.toMutableSet()
        while (left.isNotEmpty()) {
            var next = left.minBy(reached::get)
            if (reached[next].isInfinite()) {
                next = left.min()
                reached[next] = 0f
            }
            left -= next
            for ((a, b, far) in links) {
                if (a == next) reached[b] = minOf(reached[b], reached[a] + far)
                if (b == next) reached[a] = minOf(reached[a], reached[b] + far)
            }
        }
        backward = BooleanArray(links.size) { reached[links[it].second] < reached[links[it].first] }
        val from = FloatArray(links.size) { minOf(reached[links[it].first], reached[links[it].second]) }
        longest = links.indices.maxOfOrNull { from[it] + links[it].third } ?: 0f
        val whole = longest.coerceAtLeast(1e-6f)
        start = FloatArray(links.size) { from[it] / whole }
        end = FloatArray(links.size) { (from[it] + links[it].third) / whole }
        for (i in reached.indices) reached[i] /= whole
    }

    /** Part déjà dessinée d'un trait, de 0 à 1. */
    fun share(link: Int, time: Float) = ((time - start[link]) / (end[link] - start[link]).coerceAtLeast(1e-6f)).coerceIn(0f, 1f)
}

/**
 * La constellation que l'on regarde : une nouvelle doit rester un instant au centre pour prendre la place, l'ancienne doit l'avoir
 * quitté un moment pour la perdre. Une main qui tremble à la frontière de deux figures ne change donc rien.
 */
internal class Focus {
    var current = -1
        private set
    private var candidate = -1
    private var stay = 0f
    private var away = 0f

    /** `centre` : la constellation au centre de l'écran, ou -1. */
    fun advance(centre: Int, seconds: Float) {
        if (centre == current) {
            candidate = current
            stay = 0f
            away = 0f
            return
        }
        if (centre != candidate) stay = 0f
        candidate = centre
        stay += seconds
        away += seconds
        if (centre >= 0 && stay >= DWELL) {
            current = centre
            stay = 0f
            away = 0f
        } else if (away >= LEAVE) current = -1
    }

    companion object {
        const val DWELL = .4f
        const val LEAVE = .9f
    }
}

/** L'onde de lumière qui part de l'astre trouvé et traverse le ciel. Sans allocation. */
internal class Wave {
    /** Direction de l'astre, dans le repère de l'observateur. */
    val center = FloatArray(3)
    private var age = LIFE
    private val way get() = age / LIFE

    val running get() = age < LIFE

    /** Rayon et demi-épaisseur de l'anneau, en radians, et sa lumière, de 1 à 0. */
    val radius get() = REACH * (1 - (1 - way).pow(1.25f))
    val width get() = .06f + .10f * way
    val light get() = (1 - way).pow(1.3f) * (age / .08f).coerceAtMost(1f)

    /** Ce que l'anneau repousse à son passage, en radians. */
    val push get() = .022f * light

    fun start(x: Float, y: Float, z: Float) {
        center[0] = x
        center[1] = y
        center[2] = z
        age = 0f
    }

    fun advance(seconds: Float) {
        age = (age + seconds).coerceAtMost(LIFE)
    }

    companion object {
        const val LIFE = 1.9f
        const val REACH = 1.5f

        /** Éclat de l'anneau à cet écart de son milieu : un front net, une traîne plus longue derrière. */
        fun crest(ahead: Float, width: Float) = exp(-(ahead / (if (ahead > 0) .55f else 1.3f) / width).let { it * it })
    }
}

/** Poids d'un astre errant pendant un trop long voyage, `progress` de 0 à 1 : il s'efface au départ et revient à l'arrivée. */
internal fun wandering(progress: Float) = ((abs(2 * progress - 1) - .45f) / .4f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
