package com.karelisio.astre.astro

import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.EquatorEpoch
import io.github.cosinekitty.astronomy.KM_PER_AU
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.constellation
import io.github.cosinekitty.astronomy.equator
import io.github.cosinekitty.astronomy.illumination
import io.github.cosinekitty.astronomy.moonPhase
import io.github.cosinekitty.astronomy.rotationAxis
import io.github.cosinekitty.astronomy.rotationEqjEqd
import io.github.cosinekitty.astronomy.siderealTime
import java.time.Instant
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Lieu d'observation au niveau de la mer, en degrés : nord et est positifs. */
data class Place(val latitude: Double, val longitude: Double)

/** Astres du Système solaire. `ordinal` donne leur case dans les tableaux de [Sky]. */
enum class SolarBody(val label: String, internal val engine: Body, internal val radiusKm: Double) {
    SUN("Soleil", Body.Sun, 695700.0),
    MOON("Lune", Body.Moon, 1737.4),
    MERCURY("Mercure", Body.Mercury, 2440.5),
    VENUS("Vénus", Body.Venus, 6051.8),
    MARS("Mars", Body.Mars, 3396.2),
    JUPITER("Jupiter", Body.Jupiter, 71492.0),
    SATURN("Saturne", Body.Saturn, 60268.0),
    URANUS("Uranus", Body.Uranus, 25559.0),
    NEPTUNE("Neptune", Body.Neptune, 24764.0),
}

internal fun Instant.toTime() = Time.fromMillisecondsSince1970(toEpochMilli())
internal fun Time.toInstant(): Instant = Instant.ofEpochMilli(toMillisecondsSince1970())
internal fun Place.toObserver() = Observer(latitude, longitude, 0.0)

private const val DEGREES = (180 / PI).toFloat()

/**
 * Le ciel d'un instant et d'un lieu, dans des tableaux réutilisés d'un calcul à l'autre.
 *
 * Toutes les directions, étoiles du [Catalog] comme astres d'ici, sont des vecteurs unitaires équatoriaux J2000. [matrix] les
 * amène dans le repère de l'observateur : x vers l'est, y vers le nord, z vers le zénith. L'azimut part du nord vers l'est.
 * Les hauteurs sont géométriques, sans réfraction : près de l'horizon, un astre paraît environ un demi-degré plus haut.
 *
 * [compute] recalcule tout (hors du fil principal) ; [orient] ne refait que la matrice, sans allocation, à chaque image au besoin.
 * Un même objet ne se partage pas entre fils pendant un calcul.
 */
class Sky(instant: Instant, place: Place, private val orbit: Orbit? = null) {
    /** Par lignes : est = m0 x + m1 y + m2 z ; nord = m3 x + m4 y + m5 z ; haut = m6 x + m7 y + m8 z. */
    val matrix = FloatArray(9)

    // Une case par SolarBody, dans l'ordre de l'énumération.
    /** x, y, z à la suite : direction apparente depuis le lieu d'observation. */
    val directions = FloatArray(3 * SolarBody.entries.size)
    val magnitude = FloatArray(SolarBody.entries.size)

    /** Distance en unités astronomiques. */
    val distance = FloatArray(SolarBody.entries.size)

    /** Diamètre apparent en degrés ; pour Saturne, le globe sans les anneaux. */
    val diameter = FloatArray(SolarBody.entries.size)

    /** Fraction éclairée du disque, de 0 à 1. */
    val illumination = FloatArray(SolarBody.entries.size)

    /**
     * Orientation de chaque globe : trois vecteurs équatoriaux J2000 à la suite, vers son méridien d'origine, 90° à l'est de
     * celui-ci (à l'équateur), et son pôle nord. Modèle de l'UAI.
     */
    private val globes = FloatArray(9 * SolarBody.entries.size)

    /** Symbole de la constellation, comme [Constellation.symbol]. */
    val constellation = Array(SolarBody.entries.size) { "" }

    /** Écart de longitude entre la Lune et le Soleil, de 0 (nouvelle) à 180 (pleine) puis 360 degrés. */
    var moonElongation = 0f
        private set

    /** Inclinaison des anneaux de Saturne vers la Terre, en degrés ; positive quand on voit leur face nord. */
    var ringTilt = 0f
        private set

    /** L'ISS au dernier instant donné à [orient] ; sous les pieds si son orbite est inconnue ou trop vieille. */
    val iss = Glimpse()

    /** Sa direction, à la manière de [directions]. Elle bouge à chaque image, elle : [orient] la tient à jour. */
    val station = FloatArray(3)

    private var baseMillis = 0L
    private var baseSidereal = 0.0
    private val precession = DoubleArray(9)

    init {
        compute(instant, place)
    }

    fun compute(instant: Instant, place: Place) {
        val time = instant.toTime()
        val observer = place.toObserver()
        baseMillis = instant.toEpochMilli()
        baseSidereal = siderealTime(time) * PI / 12
        val rotation = rotationEqjEqd(time).rot
        for (i in 0 until 9) precession[i] = rotation[i % 3][i / 3]
        orient(baseMillis, place)

        val sun = equator(Body.Sun, time, observer, EquatorEpoch.J2000, Aberration.Corrected).vec
        for (body in SolarBody.entries) {
            val i = body.ordinal
            val position = equator(body.engine, time, observer, EquatorEpoch.J2000, Aberration.Corrected)
            val light = illumination(body.engine, time)
            directions[3 * i] = (position.vec.x / position.dist).toFloat()
            directions[3 * i + 1] = (position.vec.y / position.dist).toFloat()
            directions[3 * i + 2] = (position.vec.z / position.dist).toFloat()
            distance[i] = position.dist.toFloat()
            diameter[i] = (2 * asin(body.radiusKm / KM_PER_AU / position.dist)).toFloat() * DEGREES
            magnitude[i] = light.mag.toFloat()
            // Vue du lieu et non du centre de la Terre : la différence compte pour la Lune.
            illumination[i] = if (body == SolarBody.SUN) 1f else ((1 + cos(position.vec.angleWith(position.vec - sun) * PI / 180)) / 2).toFloat()
            constellation[i] = constellation(position.ra, position.dec).symbol
            orientGlobe(body, time)
            if (body == SolarBody.SATURN) ringTilt = -light.ringTilt.toFloat()
        }
        moonElongation = moonPhase(time).toFloat()
    }

    private fun orientGlobe(body: SolarBody, time: Time) {
        val axis = rotationAxis(body.engine, time)
        val (px, py, pz) = axis.north
        // Le méridien d'origine se compte depuis le nœud, où l'équateur du globe coupe celui de la Terre.
        val ra = axis.ra * PI / 12
        val spin = axis.spin * PI / 180
        val nx = -sin(ra)
        val ny = cos(ra)
        val x = nx * cos(spin) - pz * ny * sin(spin)
        val y = ny * cos(spin) + pz * nx * sin(spin)
        val z = (px * ny - py * nx) * sin(spin)
        val at = 9 * body.ordinal
        globes[at] = x.toFloat()
        globes[at + 1] = y.toFloat()
        globes[at + 2] = z.toFloat()
        globes[at + 3] = (py * z - pz * y).toFloat()
        globes[at + 4] = (pz * x - px * z).toFloat()
        globes[at + 5] = (px * y - py * x).toFloat()
        globes[at + 6] = px.toFloat()
        globes[at + 7] = py.toFloat()
        globes[at + 8] = pz.toFloat()
    }

    /** Du repère de l'observateur (est, nord, haut) à celui du globe, par lignes : voir [pose]. Sans allocation. */
    fun globe(body: SolarBody, out: FloatArray) {
        for (row in 0 until 3) for (column in 0 until 3) {
            var sum = 0f
            for (k in 0 until 3) sum += globes[9 * body.ordinal + 3 * row + k] * matrix[3 * column + k]
            out[3 * row + column] = sum
        }
    }

    /**
     * Un astre tel que l'observateur le voit, zénith en haut, dans un repère x vers la droite, y vers le haut, z vers l'œil.
     * `toGlobe` (9 cases, par lignes) amène de ce repère à celui du globe : x au méridien d'origine, y à l'est, z au pôle nord.
     * `light` (3 cases) : direction du Soleil. Sans allocation.
     */
    fun pose(body: SolarBody, toGlobe: FloatArray, light: FloatArray) {
        val i = body.ordinal
        val fx = directions[3 * i]
        val fy = directions[3 * i + 1]
        val fz = directions[3 * i + 2]
        // La droite de l'observateur : visée x zénith.
        var rx = fy * matrix[8] - fz * matrix[7]
        var ry = fz * matrix[6] - fx * matrix[8]
        var rz = fx * matrix[7] - fy * matrix[6]
        val length = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(1e-6f)
        rx /= length
        ry /= length
        rz /= length
        val ux = ry * fz - rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy - ry * fx
        for (row in 0 until 3) {
            val x = globes[9 * i + 3 * row]
            val y = globes[9 * i + 3 * row + 1]
            val z = globes[9 * i + 3 * row + 2]
            toGlobe[3 * row] = x * rx + y * ry + z * rz
            toGlobe[3 * row + 1] = x * ux + y * uy + z * uz
            toGlobe[3 * row + 2] = -(x * fx + y * fy + z * fz)
        }
        val sx = directions[0] * distance[0] - fx * distance[i]
        val sy = directions[1] * distance[0] - fy * distance[i]
        val sz = directions[2] * distance[0] - fz * distance[i]
        val far = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(1e-9f)
        light[0] = (sx * rx + sy * ry + sz * rz) / far
        light[1] = (sx * ux + sy * uy + sz * uz) / far
        light[2] = -(sx * fx + sy * fy + sz * fz) / far
    }

    /** Tourne la voûte céleste jusqu'à cet instant. Juste à moins de 0,02° près dans l'année qui entoure le dernier [compute]. */
    fun orient(epochMillis: Long, place: Place) {
        val sidereal = baseSidereal + (epochMillis - baseMillis) / 86400000.0 * 2 * PI * 1.00273790935 + place.longitude * PI / 180
        val s = sin(sidereal)
        val c = cos(sidereal)
        val sinLatitude = sin(place.latitude * PI / 180)
        val cosLatitude = cos(place.latitude * PI / 180)
        for (i in 0 until 3) {
            val x = precession[i]
            val y = precession[3 + i]
            val z = precession[6 + i]
            val meridian = c * x + s * y
            matrix[i] = (c * y - s * x).toFloat()
            matrix[3 + i] = (cosLatitude * z - sinLatitude * meridian).toFloat()
            matrix[6 + i] = (sinLatitude * z + cosLatitude * meridian).toFloat()
        }
        iss.at(orbit, epochMillis, place)
        for (i in 0 until 3) station[i] = matrix[i] * iss.direction[0] + matrix[3 + i] * iss.direction[1] + matrix[6 + i] * iss.direction[2]
    }

    /** Azimut en degrés, de 0 à 360, du vecteur `index` d'un tableau x, y, z (celui du catalogue ou [directions]). */
    fun azimuth(vectors: FloatArray, index: Int): Float {
        val degrees = atan2(project(vectors, index, 0), project(vectors, index, 1)) * DEGREES
        return if (degrees < 0) degrees + 360 else degrees
    }

    /** Hauteur en degrés au-dessus de l'horizon, sans réfraction. */
    fun altitude(vectors: FloatArray, index: Int): Float =
        atan2(project(vectors, index, 2), hypot(project(vectors, index, 0), project(vectors, index, 1))) * DEGREES

    /**
     * Côté éclairé de la Lune tel que l'observateur le voit : angle en degrés entre le zénith et le milieu du limbe éclairé,
     * dans le sens des aiguilles d'une montre (90 : éclairée à droite, 180 : par le bas), de -180 à 180.
     */
    fun moonLimbAngle(): Float {
        val i = SolarBody.MOON.ordinal
        val e = project(directions, i, 0)
        val n = project(directions, i, 1)
        val u = project(directions, i, 2)
        val sunE = project(directions, 0, 0)
        val sunN = project(directions, 0, 1)
        val sunU = project(directions, 0, 2)
        // Direction du Soleil sur le plan du ciel : composantes vers la droite (azimut croissant) et vers le zénith.
        val right = sunE * n - sunN * e
        val up = sunU - u * (sunE * e + sunN * n + sunU * u)
        return atan2(right, up) * DEGREES
    }

    private fun project(v: FloatArray, index: Int, row: Int): Float =
        matrix[3 * row] * v[3 * index] + matrix[3 * row + 1] * v[3 * index + 1] + matrix[3 * row + 2] * v[3 * index + 2]
}
