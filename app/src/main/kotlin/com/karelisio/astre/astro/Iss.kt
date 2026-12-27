package com.karelisio.astre.astro

import java.time.Instant
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

private const val RADIANS = PI / 180
private const val MINUTE = 60_000L
private const val DAY = 86_400_000L

// Ellipsoïde WGS-84, celui des cartes et du GPS.
private const val EQUATOR = 6378.137
private const val FLATNESS = 1 / 298.257223563

/** Hauteur, en degrés, au-dessus de laquelle un passage compte : plus bas, toits et brume le cachent. */
internal const val LOWEST_PASS = 10.0

/** Hauteur du Soleil sous laquelle le ciel est assez sombre pour un point aussi brillant. */
private const val DARK = -4.0

/** Une station visible moins longtemps ne se trouve pas dans le ciel. */
private const val SHORTEST = 30_000L

/** Éclat de l'ISS à 1000 km, éclairée à moitié : moyenne d'observations publiée par CalSky. */
private const val STANDARD_MAGNITUDE = -2.0

/** Orbite de l'ISS à une date, telle que CelesTrak la publie. Angles en degrés, `revolutions` par jour. */
class Orbit(
    val epoch: Instant, revolutions: Double, eccentricity: Double, inclination: Double, node: Double, perigee: Double, anomaly: Double, drag: Double,
) {
    private val model = Sgp4(
        revolutions * 2 * PI / 1440, eccentricity, inclination * RADIANS, node * RADIANS, perigee * RADIANS, anomaly * RADIANS, drag,
    )
    private val epochMillis = epoch.epochSecond * 1000.0 + epoch.nano / 1e6

    /** Vrai si l'orbite dit encore où est l'ISS à cet instant : elle change de route sans prévenir, l'erreur grandit chaque jour. */
    fun covers(epochMillis: Long) = abs(epochMillis - this.epochMillis) < VALID

    /** Jours entiers pour lesquels elle annonce encore des passages : dix au plus, un au moins. */
    fun daysLeft(epochMillis: Long) = ((this.epochMillis + VALID - epochMillis) / DAY).toInt().coerceIn(1, 10)

    internal fun position(epochMillis: Long, out: DoubleArray) = covers(epochMillis) && model.position((epochMillis - this.epochMillis) / MINUTE, out)

    companion object {
        /** Après ce délai, les heures sont encore bonnes à quelques dizaines de secondes près. */
        const val FRESH = 3 * DAY

        /** Après celui-ci, plus aucune heure n'est annoncée. */
        const val VALID = 14 * DAY
    }
}

/**
 * L'ISS vue d'un lieu à un instant : [at] calcule, les champs se lisent ensuite. Sans allocation, pour la suivre à chaque image ; un
 * même objet ne se partage pas entre fils. Hauteurs sans réfraction. La Terre qui tourne est celle de SGP4 (temps sidéral moyen).
 */
class Glimpse {
    /** Vecteur unitaire : est, nord, haut. */
    val direction = FloatArray(3)
    var altitude = -90.0
        private set
    var azimuth = 0.0
        private set

    /** Distance en km. */
    var range = 0.0
        private set

    /** Éclairée par le Soleil, hors de l'ombre de la Terre. */
    var lit = false
        private set
    var sunAltitude = 0.0
        private set

    /** Éclat approché si elle est éclairée : une sphère mate, alors que ses panneaux lancent parfois des reflets. */
    var magnitude = 0f
        private set

    /** Faux si l'orbite est inconnue, ou trop vieille pour cet instant. */
    var known = false
        private set
    private val r = DoubleArray(3)

    /** Rend [known]. Si elle est inconnue, la direction donnée est sous les pieds. */
    fun at(orbit: Orbit?, epochMillis: Long, place: Place): Boolean {
        known = orbit != null && orbit.position(epochMillis, r)
        if (!known) {
            direction[0] = 0f
            direction[1] = 0f
            direction[2] = -1f
            altitude = -90.0
            lit = false
            return false
        }
        val days = epochMillis / 86_400_000.0 - 10957.5 // depuis J2000
        val sidereal = siderealAngle(days) + place.longitude * RADIANS
        val c = cos(sidereal)
        val s = sin(sidereal)
        val sinLatitude = sin(place.latitude * RADIANS)
        val cosLatitude = cos(place.latitude * RADIANS)
        // Du lieu à l'ISS : axes vers le méridien du lieu, l'est et le pôle.
        val n = EQUATOR / sqrt(1 - FLATNESS * (2 - FLATNESS) * sinLatitude * sinLatitude)
        val x = c * r[0] + s * r[1] - n * cosLatitude
        val east = c * r[1] - s * r[0]
        val z = r[2] - n * (1 - FLATNESS) * (1 - FLATNESS) * sinLatitude
        val north = cosLatitude * z - sinLatitude * x
        val up = cosLatitude * x + sinLatitude * z
        range = sqrt(east * east + north * north + up * up)
        direction[0] = (east / range).toFloat()
        direction[1] = (north / range).toFloat()
        direction[2] = (up / range).toFloat()
        altitude = asin(up / range) / RADIANS
        azimuth = (atan2(east, north) / RADIANS).mod(360.0)

        // Direction du Soleil au centième de degré (Astronomical Almanac).
        val g = (357.528 + .9856003 * days) * RADIANS
        val longitude = (280.460 + .9856474 * days + 1.915 * sin(g) + .020 * sin(2 * g)) * RADIANS
        val tilt = (23.439 - 4e-7 * days) * RADIANS
        val sx = cos(longitude)
        val sy = cos(tilt) * sin(longitude)
        val sz = sin(tilt) * sin(longitude)
        val sunMeridian = c * sx + s * sy
        val sunEast = c * sy - s * sx
        val sunNorth = cosLatitude * sz - sinLatitude * sunMeridian
        val sunUp = cosLatitude * sunMeridian + sinLatitude * sz
        sunAltitude = asin(sunUp) / RADIANS
        // Dans l'ombre si la Terre est entre elle et le Soleil.
        val along = r[0] * sx + r[1] * sy + r[2] * sz
        lit = along > 0 || r[0] * r[0] + r[1] * r[1] + r[2] * r[2] - along * along > EQUATOR * EQUATOR
        val phase = acos((-(east * sunEast + north * sunNorth + up * sunUp) / range).coerceIn(-1.0, 1.0))
        magnitude = (STANDARD_MAGNITUDE + 5 * log10(range / 1000) - 2.5 * log10((sin(phase) + (PI - phase) * cos(phase)).coerceAtLeast(.01))).toFloat()
        return true
    }

    /** Temps sidéral moyen de Greenwich (UAI 1982), en radians : celui du repère de SGP4. */
    private fun siderealAngle(days: Double): Double {
        val t = days / 36525
        return ((67310.54841 + (876_600 * 3600.0 + 8_640_184.812866) * t + .093104 * t * t - 6.2e-6 * t * t * t) / 240 * RADIANS).mod(2 * PI)
    }
}

/** Où est l'ISS à un moment d'un passage, en degrés. */
class PassPoint(val epochMillis: Long, val azimuth: Float, val altitude: Float)

/** Ce que l'on voit d'un passage. `fades` : l'ISS s'éteint en entrant dans l'ombre de la Terre. `magnitude` : approchée, au plus haut. */
class PassSight(val start: PassPoint, val top: PassPoint, val end: PassPoint, val fades: Boolean, val magnitude: Float) {
    val duration get() = end.epochMillis - start.epochMillis
}

/** Un passage de l'ISS à plus de 10° de hauteur. `sight` : null s'il fait trop clair ou si elle reste dans l'ombre. */
class IssPass(val place: Place, val rise: PassPoint, val top: PassPoint, val set: PassPoint, val sight: PassSight?, orbit: Orbit) {
    private val from = rise.epochMillis - 3 * MINUTE

    /** Tout le trajet, de trois minutes avant à trois minutes après, à pas constant : est, nord, haut à la suite. */
    val track = FloatArray(3 * TRACK)

    init {
        val iss = Glimpse()
        for (i in 0 until TRACK) {
            iss.at(orbit, time(i), place)
            iss.direction.copyInto(track, 3 * i)
        }
    }

    /**
     * Le point `i` de [track] sur la voûte du ciel vue de face, tournée vers le point le plus haut : de -1, à gauche, à 1. La hauteur
     * sur cette voûte, de 0 à 1, est la troisième coordonnée.
     */
    fun across(i: Int): Float {
        val facing = (sight?.top ?: top).azimuth / 180 * PI.toFloat()
        return track[3 * i] * cos(facing) - track[3 * i + 1] * sin(facing)
    }

    /** Instant du point `i` de [track]. */
    fun time(i: Int) = from + (set.epochMillis + 3 * MINUTE - from) * i / (TRACK - 1)

    /** Se voit-elle, à l'œil nu, à cet instant ? */
    fun isVisible(epochMillis: Long) = sight != null && epochMillis >= sight.start.epochMillis && epochMillis <= sight.end.epochMillis

    companion object {
        /** Nombre de points de [track] : un toutes les trois à quatre secondes. */
        const val TRACK = 193
    }
}

/** Le passage visible en cours ou à venir, d'ici `days` jours. */
fun Orbit.nextSight(place: Place, from: Long, days: Int = 10): IssPass? =
    passes(place, from).takeWhile { it.rise.epochMillis < from + days * DAY }.firstOrNull { it.sight != null && it.sight.end.epochMillis > from }

/** Les passages encore à finir après `from`, dans l'ordre, tant que l'orbite est sûre. Calculés à la demande : hors du fil principal. */
fun Orbit.passes(place: Place, from: Long): Sequence<IssPass> = sequence {
    val finder = PassFinder(this@passes, place)
    // Une seule bosse de hauteur par tour, en une heure et demie : un point par minute n'en manque aucune.
    var time = from - 12 * MINUTE
    var before = finder.altitude(time - MINUTE)
    var here = finder.altitude(time)
    while (!here.isNaN()) {
        val after = finder.altitude(time + MINUTE)
        if (here > before && here >= after && here > 0) finder.around(time)?.takeIf { it.set.epochMillis >= from }?.let { yield(it) }
        before = here
        here = after
        time += MINUTE
    }
}

private class PassFinder(private val orbit: Orbit, private val place: Place) {
    private val iss = Glimpse()

    fun altitude(time: Long) = if (iss.at(orbit, time, place)) iss.altitude else Double.NaN

    private fun isVisible(time: Long) = iss.at(orbit, time, place) && iss.lit && iss.sunAltitude < DARK

    private fun point(time: Long): PassPoint {
        iss.at(orbit, time, place)
        return PassPoint(time, iss.azimuth.toFloat(), iss.altitude.toFloat())
    }

    /** Le moment où `test`, vrai à `yes`, cesse de l'être avant `no`. */
    private inline fun edge(yes: Long, no: Long, test: (Long) -> Boolean): Long {
        var good = yes
        var bad = no
        while (abs(good - bad) > PRECISION) {
            val middle = good + (bad - good) / 2
            if (test(middle)) good = middle else bad = middle
        }
        return good
    }

    /** Le passage dont le sommet est à moins d'une minute de `time`, ou null s'il est trop bas. */
    fun around(time: Long): IssPass? {
        var low = time - MINUTE
        var high = time + MINUTE
        while (high - low > PRECISION) {
            val third = (high - low) / 3
            if (altitude(low + third) < altitude(high - third)) low += third else high -= third
        }
        val top = point((low + high) / 2)
        if (top.altitude < LOWEST_PASS) return null
        val rise = edge(top.epochMillis, top.epochMillis - 8 * MINUTE) { altitude(it) >= LOWEST_PASS }
        val set = edge(top.epochMillis, top.epochMillis + 8 * MINUTE) { altitude(it) >= LOWEST_PASS }
        return IssPass(place, point(rise), top, point(set), sight(rise, top, set), orbit)
    }

    /** L'ombre et le jour ne coupent un passage qu'une fois chacun : ce que l'on voit est d'un seul tenant. */
    private fun sight(rise: Long, top: PassPoint, set: Long): PassSight? {
        val times = rise..set step 5000
        val first = times.firstOrNull(::isVisible) ?: return null
        val last = times.last(::isVisible)
        val start = if (first == rise) rise else edge(first, first - 5000, ::isVisible)
        val end = if (last + 5000 > set && isVisible(set)) set else edge(last, minOf(last + 5000, set), ::isVisible)
        if (end - start < SHORTEST) return null
        val highest = point(top.epochMillis.coerceIn(start, end))
        val magnitude = iss.magnitude
        // Au bout, elle s'éteint, à moins que le jour ne la noie ou qu'elle ne s'en aille.
        val fades = end < set && iss.at(orbit, end + 1000, place) && !iss.lit
        return PassSight(point(start), highest, point(end), fades, magnitude)
    }
}

/** En millisecondes. */
private const val PRECISION = 20
