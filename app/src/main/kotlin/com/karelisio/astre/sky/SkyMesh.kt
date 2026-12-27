package com.karelisio.astre.sky

import com.karelisio.astre.astro.Catalog
import com.karelisio.astre.astro.Sky
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private const val FLOATS = 6 // un triangle par étoile, circonscrit au halo
private const val SQRT3 = 1.7320508f
private const val EXTRAS = 300
private const val STEPS = 16 // cases par magnitude
private const val BRIGHTEST = -5f

/** Part de lumière laissée à ce qui passe sous l'horizon ou derrière les montagnes. */
private const val BURIED = .24f

/** Halos ronds pour `Canvas.drawVertices`, dans des tableaux réutilisés. */
open class Halos(capacity: Int) {
    /** Triangles x, y ; [texture] donne les coordonnées correspondantes dans un halo carré de côté 1. */
    val vertices = FloatArray(FLOATS * capacity)
    val texture = FloatArray(vertices.size)
    val colors = IntArray(vertices.size / 2)
    var triangles = 0
        private set

    init {
        for (i in texture.indices step FLOATS) {
            texture[i] = .5f
            texture[i + 1] = -.5f
            texture[i + 2] = .5f - SQRT3 / 2
            texture[i + 3] = 1f
            texture[i + 4] = .5f + SQRT3 / 2
            texture[i + 5] = 1f
        }
    }

    fun clear() {
        triangles = 0
    }

    /** Ajoute un halo rond. `color` : RVB. */
    fun add(x: Float, y: Float, radius: Float, color: Int, alpha: Float) {
        if (triangles == colors.size / 3) return
        val v = FLOATS * triangles
        vertices[v] = x
        vertices[v + 1] = y - 2 * radius
        vertices[v + 2] = x - SQRT3 * radius
        vertices[v + 3] = y + radius
        vertices[v + 4] = x + SQRT3 * radius
        vertices[v + 5] = y + radius
        colors.fill((alpha * 255).toInt() shl 24 or color, 3 * triangles, 3 * triangles + 3)
        triangles++
    }
}

/** Traînées lumineuses pour `Canvas.drawVertices` et la texture des [Halos], dans des tableaux réutilisés. */
class Streaks(private val capacity: Int) {
    /** Deux triangles par tronçon ; la texture traverse le halo par son milieu, dans la largeur. */
    val vertices = FloatArray(12 * capacity)
    val texture = FloatArray(12 * capacity)
    val colors = IntArray(6 * capacity)
    var count = 0
        private set

    init {
        texture.fill(.5f)
        for (i in 0 until capacity) for (corner in intArrayOf(0, 2, 5)) {
            texture[12 * i + 2 * corner] = 0f
            texture[12 * i + 2 * (if (corner == 0) 1 else if (corner == 2) 3 else 4)] = 1f
        }
    }

    fun clear() {
        count = 0
    }

    /** Un tronçon de (x0, y0) à (x1, y1), d'opacités données à ses deux bouts. */
    fun add(x0: Float, y0: Float, alpha0: Float, x1: Float, y1: Float, alpha1: Float, half: Float, color: Int) {
        val length = hypot(x1 - x0, y1 - y0)
        if (count == capacity || length < .01f) return
        val nx = (y0 - y1) / length * half
        val ny = (x1 - x0) / length * half
        var v = 12 * count
        // Coins 0 et 1 au départ, 2 et 3 à l'arrivée, puis 4 et 5 : la diagonale.
        v = corner(v, x0 - nx, y0 - ny)
        v = corner(v, x0 + nx, y0 + ny)
        v = corner(v, x1 - nx, y1 - ny)
        v = corner(v, x1 + nx, y1 + ny)
        v = corner(v, x0 + nx, y0 + ny)
        corner(v, x1 - nx, y1 - ny)
        val from = (alpha0 * 255).toInt() shl 24 or color
        val to = (alpha1 * 255).toInt() shl 24 or color
        val c = 6 * count
        colors[c] = from
        colors[c + 1] = from
        colors[c + 2] = to
        colors[c + 3] = to
        colors[c + 4] = from
        colors[c + 5] = to
        count++
    }

    private fun corner(at: Int, x: Float, y: Float): Int {
        vertices[at] = x
        vertices[at + 1] = y
        return at + 2
    }
}

/** Le filé : un arc de tant de tronçons, sur les étoiles jusqu'à cette magnitude. */
private const val PARTS = 8
private const val FAINTEST_STREAK = 5.4f

/** Temps de pose du filé, en secondes : il a la longueur du chemin que l'étoile vient de faire. */
internal const val EXPOSURE = .11f

/** Couleurs renforcées : à l'écran, la vraie teinte des étoiles se voit à peine. */
internal fun vivid(color: Int): Int {
    fun push(shift: Int) = (color shr shift and 255).let { (255 * (it / 255f).pow(1.7f)).toInt() } shl shift
    return push(16) or push(8) or push(0)
}

/** Ce qui départage les astres sous un doigt : le plus petit gagne. `far` : distance en part du rayon du doigt. */
internal fun touchScore(far: Float, magnitude: Float) = far + .15f * magnitude

/**
 * Étoiles et tracés d'une image, projetés dans des tableaux réutilisés, sans allocation : [aim], [prepare], puis [add] au besoin.
 * `dp` : pixels par dp ; `red` : nuit rouge.
 */
class SkyMesh(private val catalog: Catalog, private val relief: Relief, private val dp: Float, private val red: Boolean) : Halos(catalog.size + EXTRAS) {
    /** Segments x0, y0, x1, y1. Constellation c : [visible] segments dès `starts[c]`, puis [buried] segments avant `starts[c + 1]`. */
    val starts = IntArray(catalog.constellations.size + 1)
    val lines: FloatArray

    /** Numéro de chaque segment de [lines] dans sa constellation, à la manière de [Tracing]. */
    val links: IntArray
    val visible = IntArray(catalog.constellations.size)
    val buried = IntArray(catalog.constellations.size)

    /** Magnitude limite affichée au zénith. */
    var limit = 0f
        private set

    /** Nombre de doublements du grossissement depuis le champ le plus large. */
    var zoom = 0f
        private set

    /** Vrai sur l'image de l'appareil photo : seul le vrai horizon cache les astres, pas les montagnes dessinées. */
    var open = false

    /** Hauteur laissée aux montagnes dessinées, de 0, effacées, à 1. */
    var land = 1f

    /** Équatorial J2000 vers écran (droite, haut, visée), par lignes. */
    val camera = FloatArray(9)

    private val tint = IntArray(catalog.size) { if (red) 0xFF0000 else vivid(catalog.color[it]) }
    private val phase = FloatArray(catalog.size) { it * 2.399963f % 6.2831855f }

    // Selon le sinus de la hauteur : magnitudes perdues dans l'air, amplitude du scintillement.
    private val extinction = FloatArray(65) { val s = it / 64f; .17f * (1 / (s + .025f * exp(-11 * s)) - 1) }
    private val shimmer = FloatArray(65) { .05f + .5f * (1 - it / 64f).pow(5) }

    // Selon la magnitude, dès BRIGHTEST : rayon du halo, en pixels.
    private val radius = FloatArray(20 * STEPS) { dp * (3.2f + 19f * 10f.pow(-.16f * (it / STEPS.toFloat() + BRIGHTEST + 1.44f))).coerceAtMost(30f) }

    init {
        catalog.constellations.forEachIndexed { c, it -> starts[c + 1] = starts[c] + it.lines.sumOf { line -> line.size - 1 } }
        lines = FloatArray(4 * starts.last())
        links = IntArray(starts.last())
    }

    /** Traînées des étoiles et des planètes quand la voûte tourne vite. */
    val streaks = Streaks(PARTS * 1500)
    private val zenith = FloatArray(3)
    private val bendCos = FloatArray(PARTS + 1)
    private val bendSin = FloatArray(PARTS + 1)

    /** Angle balayé par la voûte pendant [EXPOSURE], en radians, positif quand le temps avance. */
    var sweep = 0f
        set(value) {
            field = value
            for (j in 0..PARTS) {
                bendCos[j] = cos(value * j / PARTS)
                bendSin[j] = sin(value * j / PARTS)
            }
        }

    /** De 0, aucune étoile, à 1, toutes : le ciel qui se peuple, les plus brillantes d'abord. */
    var peopled = 1f

    /** Étoile partie vers sa fiche, ou -1, et ce qu'il en reste. */
    var gone = -1
    var left = 1f

    /** L'onde du verrouillage ; elle soulève et avive les étoiles qu'elle traverse. */
    internal val wave = Wave()

    /** À appeler en premier. `faintest` : magnitude visible au zénith à l'œil nu. */
    fun aim(view: Viewpoint, sky: Sky, faintest: Float) {
        for (row in 0 until 3) for (column in 0 until 3) {
            camera[3 * row + column] = view.axes[3 * row] * sky.matrix[column] + view.axes[3 * row + 1] * sky.matrix[3 + column] +
                view.axes[3 * row + 2] * sky.matrix[6 + column]
        }
        zoom = log2(MAX_FIELD / view.field)
        limit = min(min(5.3f + .9f * zoom, 6.6f), faintest + .35f * zoom)
    }

    /**
     * Projette les étoiles et les tracés. `seconds` : horloge du scintillement, négative pour l'éteindre. La Lune, disque de
     * l'écran, cache les étoiles.
     */
    fun prepare(view: Viewpoint, sky: Sky, seconds: Float, moonX: Float, moonY: Float, moonRadius: Float) {
        clear()
        streaks.clear()
        sky.matrix.copyInto(zenith, 0, 6, 9)
        addStars(view, sky.matrix, seconds, moonX, moonY, moonRadius)
        addLines(view, sky.matrix)
    }

    private fun addStars(view: Viewpoint, matrix: FloatArray, seconds: Float, moonX: Float, moonY: Float, moonRadius: Float) {
        val directions = catalog.directions
        val scale = view.scale
        val centerX = view.centerX
        val centerY = view.centerY
        val growth = 1 + .13f * zoom
        val (rx, ry, rz, ux, uy) = camera
        val uz = camera[5]
        val fx = camera[6]
        val fy = camera[7]
        val fz = camera[8]
        val zx = matrix[6]
        val zy = matrix[7]
        val zz = matrix[8]
        val corner = (centerX * centerX + centerY * centerY) / (scale * scale)
        val bend = view.bend
        val edge = view.depth(corner) - .02f
        val streaked = abs(sweep) > .0015f
        // Une étoile qui sort de l'écran y laisse sa traîne.
        val margin = 40 * dp + abs(sweep) * scale
        val waving = wave.running
        if (waving) aimWave(view, matrix)
        // De Sirius aux plus faibles ; chaque étoile s'allume d'un éclat bref.
        val lighting = -2.2f + (limit + 3) * peopled
        for (i in 0 until catalog.size) {
            val magnitude = catalog.magnitude[i]
            if (magnitude > limit || peopled < 1 && magnitude > lighting) break
            val x = directions[3 * i]
            val y = directions[3 * i + 1]
            val z = directions[3 * i + 2]
            val depth = fx * x + fy * y + fz * z
            if (depth < edge) continue
            val k = scale / (bend + depth)
            var sx = centerX + k * (rx * x + ry * y + rz * z)
            var sy = centerY - k * (ux * x + uy * y + uz * z)
            if (sx < -margin || sy < -margin || sx > view.width + margin || sy > view.height + margin) continue
            if (hypot(sx - moonX, sy - moonY) < moonRadius) continue
            val up = zx * x + zy * y + zz * z
            val cell = (up.coerceIn(0f, 1f) * 64).toInt()
            val dimmed = magnitude + extinction[cell]
            var alpha = ((limit - dimmed) / 1.3f).coerceAtMost(1f) * (1.2f - .11f * dimmed).coerceIn(.35f, 1f)
            if (up < SIN_HIGHEST) alpha *= clearance(matrix, x, y, z, up)
            var size = radius[((dimmed - BRIGHTEST) * STEPS).toInt().coerceIn(0, radius.size - 1)] * growth
            if (seconds >= 0) {
                val a = seconds * (4 + phase[i]) + phase[i]
                val flicker = 1 + shimmer[cell] * (.6f * sin(a) + .4f * sin(2.7f * a))
                alpha = (alpha * flicker).coerceAtMost(1f)
                size *= .5f + .5f * flicker
            }
            if (i == gone) alpha *= left
            if (peopled < 1) {
                val born = ((lighting - magnitude) / .7f).coerceAtMost(1f)
                alpha *= born
                size *= 1 + 2.2f * (1 - born) * born
            }
            if (waving) {
                val crest = ripple(view, x, y, z, sx, sy)
                sx = movedX
                sy = movedY
                alpha = (alpha * (1 + 2.2f * crest)).coerceAtMost(1f)
                size *= 1 + 1.1f * crest
            }
            if (alpha <= .01f) continue
            if (streaked && magnitude < FAINTEST_STREAK) streak(view, x, y, z, sx, sy, .62f * size, alpha, tint[i])
            add(sx, sy, size, tint[i], alpha)
            if (dimmed < 1.7f) add(sx, sy, size * 2.6f, tint[i], alpha * .16f * (1.7f - dimmed).coerceAtMost(2f))
        }
    }

    private var waveX = 0f
    private var waveY = 0f
    private var waveZ = 0f
    private var waveAtX = 0f
    private var waveAtY = 0f
    private var movedX = 0f
    private var movedY = 0f

    /** Pousse un point de l'écran au passage de l'onde, dans [movedX] et [movedY]. Rend l'éclat qu'il y gagne, de 0 à 1. */
    private fun ripple(view: Viewpoint, x: Float, y: Float, z: Float, sx: Float, sy: Float): Float {
        val crest = Wave.crest(acos((waveX * x + waveY * y + waveZ * z).coerceIn(-1f, 1f)) - wave.radius, wave.width)
        val lift = crest * wave.push * view.scale / hypot(sx - waveAtX, sy - waveAtY).coerceAtLeast(40 * dp)
        movedX = sx + (sx - waveAtX) * lift
        movedY = sy + (sy - waveAtY) * lift
        return crest * wave.light
    }

    /** Centre de l'onde, en équatorial et sur l'écran. */
    private fun aimWave(view: Viewpoint, matrix: FloatArray) {
        val (east, north, up) = wave.center
        waveX = matrix[0] * east + matrix[3] * north + matrix[6] * up
        waveY = matrix[1] * east + matrix[4] * north + matrix[7] * up
        waveZ = matrix[2] * east + matrix[5] * north + matrix[8] * up
        if (!view.project(east, north, up)) return
        waveAtX = view.x
        waveAtY = view.y
    }

    /** Le filé d'un astre : l'arc qu'il vient de parcourir autour du pôle, qui s'éteint vers le passé. Direction J2000 et place à l'écran. */
    fun streak(view: Viewpoint, x: Float, y: Float, z: Float, sx: Float, sy: Float, half: Float, alpha: Float, color: Int) {
        if (abs(sweep) < .0015f) return
        val nearest = max(-.3f, view.farthest)
        var x0 = sx
        var y0 = sy
        var light0 = alpha
        for (j in 1..PARTS) {
            // Il y a un instant, l'étoile était où se trouve aujourd'hui sa voisine plus à l'est.
            val px = x * bendCos[j] - y * bendSin[j]
            val py = x * bendSin[j] + y * bendCos[j]
            val depth = camera[6] * px + camera[7] * py + camera[8] * z
            if (depth < nearest) return
            val k = view.scale / (view.bend + depth)
            val x1 = view.centerX + k * (camera[0] * px + camera[1] * py + camera[2] * z)
            val y1 = view.centerY - k * (camera[3] * px + camera[4] * py + camera[5] * z)
            // Elle sort de derrière l'horizon.
            val clear = ((zenith[0] * px + zenith[1] * py + zenith[2] * z) * 14 + .4f).coerceIn(.1f, 1f)
            val rest = 1 - j.toFloat() / PARTS
            val light1 = alpha * rest * rest * clear
            streaks.add(x0, y0, light0, x1, y1, light1, half, color)
            x0 = x1
            y0 = y1
            light0 = light1
        }
    }

    /**
     * L'étoile affichée que désigne un doigt posé en (x, y), ou -1 : la plus brillante l'emporte sur une plus proche. Deux composantes
     * d'une étoile double sont confondues : la première du catalogue, la plus brillante, est gardée. `reach` : rayon du doigt, en pixels.
     */
    fun starAt(view: Viewpoint, sky: Sky, x: Float, y: Float, reach: Float): Int {
        var best = -1
        var least = Float.MAX_VALUE
        for (i in 0 until catalog.size) {
            if (catalog.magnitude[i] > limit) break
            val depth = dot(camera, 6, catalog.directions, i)
            if (depth < max(0f, view.farthest)) continue
            val k = view.scale / (view.bend + depth)
            val sx = view.centerX + k * dot(camera, 0, catalog.directions, i)
            val sy = view.centerY - k * dot(camera, 3, catalog.directions, i)
            val far = hypot(sx - x, sy - y)
            if (far > reach) continue
            // Près de l'horizon, l'air éteint les plus faibles : elles ne sont pas à l'écran.
            val dimmed = catalog.magnitude[i] + extinction[(dot(sky.matrix, 6, catalog.directions, i).coerceIn(0f, 1f) * 64).toInt()]
            if (dimmed > limit) continue
            val score = touchScore(far / reach, catalog.magnitude[i])
            if (score < least - .03f) {
                least = score
                best = i
            }
        }
        return best
    }

    private fun dot(m: FloatArray, row: Int, v: FloatArray, i: Int) = m[row] * v[3 * i] + m[row + 1] * v[3 * i + 1] + m[row + 2] * v[3 * i + 2]

    var foundX = 0f
        private set
    var foundY = 0f
        private set

    /** Place d'une étoile sur l'écran, dans [foundX] et [foundY] ; faux si elle est derrière. */
    fun locate(view: Viewpoint, star: Int): Boolean {
        val depth = dot(camera, 6, catalog.directions, star)
        if (depth < max(0f, view.farthest)) return false
        val k = view.scale / (view.bend + depth)
        foundX = view.centerX + k * dot(camera, 0, catalog.directions, star)
        foundY = view.centerY - k * dot(camera, 3, catalog.directions, star)
        return true
    }

    /** De 1, bien visible, à [BURIED], sous l'horizon ou derrière une montagne. Direction J2000, `up` : sinus de sa hauteur. */
    fun clearance(matrix: FloatArray, x: Float, y: Float, z: Float, up: Float): Float {
        if (up >= SIN_HIGHEST) return 1f
        if (up < -.05f) return BURIED
        val east = matrix[0] * x + matrix[1] * y + matrix[2] * z
        val north = matrix[3] * x + matrix[4] * y + matrix[5] * z
        return ((asin(up) - if (open) 0f else land * relief.ridge(atan2(east, north))) * 400 + .5f).coerceIn(BURIED, 1f)
    }

    private fun addLines(view: Viewpoint, matrix: FloatArray) {
        val constellations = catalog.constellations
        val nearest = max(-.3f, view.farthest)
        for (c in constellations.indices) {
            var front = 4 * starts[c]
            var back = 4 * starts[c + 1]
            var link = -1
            for (line in constellations[c].lines) {
                var known = false
                var x0 = 0f
                var y0 = 0f
                var up0 = 0f
                var gap0 = 0f
                for ((rank, star) in line.withIndex()) {
                    if (rank > 0) link++
                    val x = catalog.directions[3 * star]
                    val y = catalog.directions[3 * star + 1]
                    val z = catalog.directions[3 * star + 2]
                    val depth = camera[6] * x + camera[7] * y + camera[8] * z
                    if (depth < nearest) {
                        known = false
                        continue
                    }
                    val k = view.scale / (view.bend + depth)
                    var x1 = view.centerX + k * (camera[0] * x + camera[1] * y + camera[2] * z)
                    var y1 = view.centerY - k * (camera[3] * x + camera[4] * y + camera[5] * z)
                    if (wave.running) {
                        ripple(view, x, y, z, x1, y1)
                        x1 = movedX
                        y1 = movedY
                    }
                    val up1 = matrix[6] * x + matrix[7] * y + matrix[8] * z
                    val gap1 = 3.2f * dp + .42f * radius[((catalog.magnitude[star] - BRIGHTEST) * STEPS).toInt()] * (1 + .13f * zoom)
                    val length = hypot(x1 - x0, y1 - y0)
                    val inside = max(x0, x1) > 0 && min(x0, x1) < view.width && max(y0, y1) > 0 && min(y0, y1) < view.height
                    // Le trait s'arrête avant les étoiles, et disparaît s'il ne reste presque rien entre elles.
                    if (known && inside && length > gap0 + gap1 + 2 * dp) {
                        val dx = (x1 - x0) / length
                        val dy = (y1 - y0) / length
                        val clear = up0 + up1 > .1f
                        if (!clear) back -= 4
                        val at = if (clear) front else back
                        links[at / 4] = link
                        lines[at] = x0 + dx * gap0
                        lines[at + 1] = y0 + dy * gap0
                        lines[at + 2] = x1 - dx * gap1
                        lines[at + 3] = y1 - dy * gap1
                        if (clear) front += 4
                    }
                    known = true
                    x0 = x1
                    y0 = y1
                    up0 = up1
                    gap0 = gap1
                }
            }
            visible[c] = front / 4 - starts[c]
            buried[c] = starts[c + 1] - back / 4
        }
    }

    private companion object {
        val SIN_HIGHEST = sin(Relief.HIGHEST)
    }
}
