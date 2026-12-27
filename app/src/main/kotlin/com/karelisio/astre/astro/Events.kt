package com.karelisio.astre.astro

import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.Direction
import io.github.cosinekitty.astronomy.EquatorEpoch
import io.github.cosinekitty.astronomy.Equatorial
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Refraction
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.Topocentric
import io.github.cosinekitty.astronomy.Vector
import io.github.cosinekitty.astronomy.equator
import io.github.cosinekitty.astronomy.horizon
import io.github.cosinekitty.astronomy.hourAngle
import io.github.cosinekitty.astronomy.illumination
import io.github.cosinekitty.astronomy.rotationEqjEqd
import io.github.cosinekitty.astronomy.searchAltitude
import io.github.cosinekitty.astronomy.searchHourAngle
import io.github.cosinekitty.astronomy.searchMoonQuarter
import io.github.cosinekitty.astronomy.searchRiseSet
import io.github.cosinekitty.astronomy.siderealTime
import java.time.Instant
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

/** Hauteur géométrique d'un astre ponctuel qui paraît posé sur l'horizon : réfraction standard de 34 minutes d'arc. */
internal const val HORIZON = -34.0 / 60

private const val SIDEREAL_HOUR = 0.9972695717592592 / 24 // en jours
private const val DEGREES = 180 / PI

enum class PassageKind { RISES_AND_SETS, ALWAYS_UP, NEVER_UP }

/**
 * Un passage au-dessus de l'horizon : lever, culmination et coucher se suivent dans cet ordre. `rise` et `set` sont null si
 * l'astre ne se couche jamais ou ne se lève pas ; un seul l'est quand la Lune, près des pôles, reste levée plus d'un jour.
 * `altitude` et `azimuth` : position à la culmination, en degrés et sans réfraction.
 */
class Passage(val kind: PassageKind, val rise: Instant?, val culmination: Instant, val set: Instant?, val altitude: Float, val azimuth: Float)

/** Passage en cours si l'astre est levé (son lever est alors passé), sinon le prochain. Bord supérieur pour le Soleil et la Lune. */
fun passage(body: SolarBody, instant: Instant, place: Place): Passage {
    val observer = place.toObserver()
    val now = instant.toTime()
    val falling = body.isUp(now, observer) && hourAngle(body.engine, now, observer) < 12
    val top = searchHourAngle(body.engine, observer, 0.0, now, if (falling) -1 else 1).time
    // Un peu plus d'un demi-jour lunaire.
    val rise = searchRiseSet(body.engine, observer, Direction.Rise, top, -0.55)
    val set = searchRiseSet(body.engine, observer, Direction.Set, top, 0.55)
    val kind = when {
        rise != null || set != null -> PassageKind.RISES_AND_SETS
        body.isUp(top, observer) -> PassageKind.ALWAYS_UP
        else -> PassageKind.NEVER_UP
    }
    val position = body.position(top, observer)
    return Passage(kind, rise?.toInstant(), top.toInstant(), set?.toInstant(), position.altitude.toFloat(), position.azimuth.toFloat())
}

/** Même chose pour l'étoile `star` d'un tableau de directions J2000, comme [Catalog.directions]. */
fun passage(directions: FloatArray, star: Int, instant: Instant, place: Place): Passage {
    val observer = place.toObserver()
    val now = instant.toTime()
    val equatorial = ofDate(directions, star, now)
    val dec = equatorial.dec / DEGREES
    val latitude = place.latitude / DEGREES
    val halfArc = (sin(HORIZON / DEGREES) - sin(latitude) * sin(dec)) / (cos(latitude) * cos(dec)) // cosinus de l'angle horaire au coucher
    val kind = if (halfArc <= -1) PassageKind.ALWAYS_UP else if (halfArc >= 1) PassageKind.NEVER_UP else PassageKind.RISES_AND_SETS
    val hours = if (kind == PassageKind.NEVER_UP) 0.0 else acos(halfArc.coerceAtLeast(-1.0)) * DEGREES / 15
    val sinceTop = siderealTime(now) + place.longitude / 15 - equatorial.ra
    val angle = sinceTop.mod(24.0)
    val top = now.addDays((if (angle < hours) -angle else 24 - angle) * SIDEREAL_HOUR)
    val position = horizon(top, observer, equatorial.ra, equatorial.dec, Refraction.None)
    fun event(offset: Double) = if (kind == PassageKind.RISES_AND_SETS) top.addDays(offset * SIDEREAL_HOUR).toInstant() else null
    return Passage(kind, event(-hours), top.toInstant(), event(hours), position.altitude.toFloat(), position.azimuth.toFloat())
}

enum class NightKind { NORMAL, MIDNIGHT_SUN, POLAR_NIGHT }

/**
 * Une nuit, de midi à midi solaires autour de `midnight`. Chaque heure est null quand le Soleil n'atteint pas ce seuil :
 * parce qu'il reste au-dessus (voir `lowestSun`, sa hauteur à minuit solaire) ou, en nuit polaire, au-dessous.
 * Crépuscules : le centre du Soleil passe 6° (civil), 12° (nautique) et 18° (astronomique) sous l'horizon.
 */
class Night internal constructor(
    val place: Place,
    val kind: NightKind,
    val midnight: Instant,
    val lowestSun: Float,
    val sunset: Instant?,
    val civilDusk: Instant?,
    val nauticalDusk: Instant?,
    val astronomicalDusk: Instant?,
    val astronomicalDawn: Instant?,
    val nauticalDawn: Instant?,
    val civilDawn: Instant?,
    val sunrise: Instant?,
)

/** La nuit en cours à cet instant ou, si le Soleil est levé, la suivante. */
fun night(instant: Instant, place: Place): Night {
    val observer = place.toObserver()
    val now = instant.toTime()
    val from = if (SolarBody.SUN.isUp(now, observer)) now else now.addDays(-0.5)
    val midnight = searchHourAngle(Body.Sun, observer, 12.0, from).time
    val sunset = searchRiseSet(Body.Sun, observer, Direction.Set, midnight, -0.5)
    val sunrise = searchRiseSet(Body.Sun, observer, Direction.Rise, midnight, 0.5)
    fun dusk(altitude: Double) = sunCrossing(Direction.Set, altitude, midnight, observer)?.toInstant()
    fun dawn(altitude: Double) = sunCrossing(Direction.Rise, altitude, midnight, observer)?.toInstant()
    return Night(
        place,
        when {
            sunset != null || sunrise != null -> NightKind.NORMAL
            SolarBody.SUN.isUp(midnight.addDays(0.5), observer) -> NightKind.MIDNIGHT_SUN
            else -> NightKind.POLAR_NIGHT
        },
        midnight.toInstant(),
        SolarBody.SUN.position(midnight, observer).altitude.toFloat(),
        sunset?.toInstant(), dusk(-6.0), dusk(-12.0), dusk(-18.0),
        dawn(-18.0), dawn(-12.0), dawn(-6.0), sunrise?.toInstant(),
    )
}

private fun sunCrossing(direction: Direction, altitude: Double, midnight: Time, observer: Observer): Time? =
    if (SolarBody.SUN.position(midnight, observer).altitude >= altitude) null
    else searchAltitude(Body.Sun, observer, direction, midnight, if (direction == Direction.Set) -0.5 else 0.5, altitude)

/** Le meilleur moment pour voir un astre, et où regarder alors (degrés, sans réfraction). */
class Sighting(val instant: Instant, val altitude: Float, val azimuth: Float)

/** Sous cette hauteur, la brume et les toits cachent tout. */
internal const val LOWEST_SIGHTING = 3f

/** Hauteur du Soleil sous laquelle le ciel est assez sombre pour voir à l'œil nu un astre de cette magnitude. */
internal fun darkEnough(magnitude: Float): Double = when {
    magnitude < -3 -> -0.8 // Lune, Vénus : dès le coucher du Soleil
    magnitude < 1.5 -> -6.0 // étoiles les plus brillantes : fin du crépuscule civil
    magnitude < 4 -> -12.0
    else -> -15.0 // et non -18°, jamais atteint l'été au nord de la France
}

/**
 * L'heure de la nuit où l'astre est le plus haut dans un ciel assez sombre. Null s'il reste trop bas ou le ciel trop clair, et
 * toujours null pour le Soleil. L'heure peut être déjà passée quand la nuit est entamée.
 */
fun bestSighting(body: SolarBody, night: Night): Sighting? {
    if (body == SolarBody.SUN) return null
    val observer = night.place.toObserver()
    val magnitude = illumination(body.engine, night.midnight.toTime()).mag.toFloat()
    return bestSighting(magnitude, night, { searchHourAngle(body.engine, observer, 0.0, it).time }) { body.position(it, observer) }
}

/** Même chose pour l'étoile `star` d'un tableau de directions J2000. */
fun bestSighting(directions: FloatArray, star: Int, magnitude: Float, night: Night): Sighting? {
    val equatorial = ofDate(directions, star, night.midnight.toTime())
    val nextTop = { from: Time -> from.addDays((equatorial.ra - night.place.longitude / 15 - siderealTime(from)).mod(24.0) * SIDEREAL_HOUR) }
    return bestSighting(magnitude, night, nextTop) {
        horizon(it, night.place.toObserver(), equatorial.ra, equatorial.dec, Refraction.None)
    }
}

private fun bestSighting(magnitude: Float, night: Night, nextTop: (Time) -> Time, position: (Time) -> Topocentric): Sighting? {
    val limit = darkEnough(magnitude)
    if (night.lowestSun >= limit) return null
    val observer = night.place.toObserver()
    val midnight = night.midnight.toTime()
    val start = sunCrossing(Direction.Set, limit, midnight, observer) ?: midnight.addDays(-0.5)
    val end = sunCrossing(Direction.Rise, limit, midnight, observer) ?: midnight.addDays(0.5)
    // Entre deux culminations la hauteur n'a pas d'autre maximum : le meilleur moment est la culmination ou un bout de la nuit.
    return listOf(start, end, nextTop(start)).filter { it <= end }
        .map { time -> position(time).let { Sighting(time.toInstant(), it.altitude.toFloat(), it.azimuth.toFloat()) } }
        .maxBy { it.altitude }
        .takeIf { it.altitude >= LOWEST_SIGHTING }
}

enum class MoonPhase(val label: String, val sentence: String) {
    NEW("Nouvelle lune", "Nouvelle lune"),
    WAXING_CRESCENT("Premier croissant", "Lune en premier croissant"),
    FIRST_QUARTER("Premier quartier", "Lune au premier quartier"),
    WAXING_GIBBOUS("Gibbeuse croissante", "Lune gibbeuse croissante"),
    FULL("Pleine lune", "Pleine lune"),
    WANING_GIBBOUS("Gibbeuse décroissante", "Lune gibbeuse décroissante"),
    LAST_QUARTER("Dernier quartier", "Lune au dernier quartier"),
    WANING_CRESCENT("Dernier croissant", "Lune en dernier croissant"),
}

/** Phase d'après [Sky.moonElongation]. Une phase principale dure un jour : 6° de part et d'autre de l'angle exact. */
fun moonPhase(elongation: Float): MoonPhase {
    val quarter = (elongation + 6) / 90
    val index = quarter.toInt() * 2 + if (quarter % 1 * 90 <= 12) 0 else 1
    return MoonPhase.entries[index % 8]
}

/** Prochaine nouvelle lune, pleine lune ou quartier. */
fun nextMoonPhase(instant: Instant): Pair<MoonPhase, Instant> =
    searchMoonQuarter(instant.toTime()).let { MoonPhase.entries[2 * it.quarter] to it.time.toInstant() }

internal fun SolarBody.position(time: Time, observer: Observer): Topocentric =
    equator(engine, time, observer, EquatorEpoch.OfDate, Aberration.Corrected)
        .let { horizon(time, observer, it.ra, it.dec, Refraction.None) }

/** Vrai dès que le bord supérieur dépasse. */
private fun SolarBody.isUp(time: Time, observer: Observer): Boolean {
    val radius = when (this) {
        SolarBody.SUN, SolarBody.MOON -> 0.26
        else -> 0.0
    }
    return position(time, observer).altitude + radius > HORIZON
}

/** Coordonnées équatoriales de la date, celles qui servent aux angles horaires. */
private fun ofDate(directions: FloatArray, star: Int, time: Time): Equatorial = rotationEqjEqd(time).rotate(
    Vector(directions[3 * star].toDouble(), directions[3 * star + 1].toDouble(), directions[3 * star + 2].toDouble(), time),
).toEquatorial()
