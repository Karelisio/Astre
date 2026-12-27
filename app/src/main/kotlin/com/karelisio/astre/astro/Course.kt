package com.karelisio.astre.astro

import java.time.Duration
import java.time.Instant
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Le trajet d'un astre pendant une nuit ; pour le Soleil, pendant le jour affiché. De quoi dessiner sa courbe et dire quand le
 * regarder. Long à calculer : hors du fil principal, par [course].
 */
class Course internal constructor(
    val target: Target,
    val start: Long,
    val end: Long,
    /** Hauteurs en degrés, à intervalles réguliers de [start] à [end]. */
    val altitudes: FloatArray,
    /** Hauteurs du Soleil aux mêmes instants. */
    val sun: FloatArray,
    val passage: Passage,
    /** Meilleur moment de la nuit, ou null si rien n'est à voir ; toujours null pour le Soleil. */
    val best: Sighting?,
    /** Pour l'ISS seulement : le passage que montre ce trajet. */
    val pass: IssPass? = null,
) {
    fun fraction(epochMillis: Long) = ((epochMillis - start).toDouble() / (end - start)).toFloat()

    fun altitude(epochMillis: Long): Float {
        val at = (fraction(epochMillis) * (altitudes.size - 1)).coerceIn(0f, altitudes.size - 1f)
        val i = min(at.toInt(), altitudes.size - 2)
        return altitudes[i] + (altitudes[i + 1] - altitudes[i]) * (at - i)
    }
}

/** Le trajet pendant la nuit de `arc`. `epochMillis` : instant affiché, qui ne compte que pour le Soleil. */
fun course(target: Target, catalog: Catalog, arc: TimeArc, epochMillis: Long): Course {
    val place = arc.night.place
    val night = arc.night
    if (target is Target.Body && target.body == SolarBody.SUN) {
        val passage = passage(SolarBody.SUN, Instant.ofEpochMilli(epochMillis), place)
        val top = passage.culmination
        val margin = Duration.ofMinutes(75)
        val from = passage.rise?.minus(margin) ?: top.minus(Duration.ofHours(12))
        val to = passage.set?.plus(margin) ?: top.plus(Duration.ofHours(12))
        val heights = altitudes(target, catalog, place, from.toEpochMilli(), to.toEpochMilli())
        return Course(target, from.toEpochMilli(), to.toEpochMilli(), heights, heights, passage, null)
    }
    val margin = if (night.sunset == null || night.sunrise == null) 0L else 45 * 60_000L
    val start = arc.start - margin
    val end = arc.end + margin
    val vectors = if (target is Target.Figure) catalog.centers else catalog.directions
    val best = when (target) {
        is Target.Body -> bestSighting(target.body, night)
        is Target.Star -> bestSighting(vectors, target.index, catalog.magnitude[target.index], night)
        is Target.Figure -> bestSighting(vectors, target.index, 2.5f, night)
        Target.Iss -> error("Voir issCourse")
    }
    // Le passage qui contient ce meilleur moment, sinon celui de la nuit.
    val at = best?.instant ?: Instant.ofEpochMilli(arc.start)
    val passage = if (target is Target.Body) passage(target.body, at, place) else passage(vectors, target.index, at, place)
    return Course(
        target, start, end, altitudes(target, catalog, place, start, end), altitudes(Target.Body(SolarBody.SUN), catalog, place, start, end), passage, best,
    )
}

/**
 * Le trajet de l'ISS pendant son prochain passage visible ou, s'il n'y en a pas dans les dix jours, pendant son prochain passage. Sans
 * aucun passage, `pass` est null et le reste ne dit rien.
 */
fun issCourse(orbit: Orbit?, place: Place, epochMillis: Long): Course {
    val pass = orbit?.nextSight(place, epochMillis) ?: orbit?.passes(place, epochMillis)?.firstOrNull()
    val top = pass?.sight?.top ?: pass?.top ?: PassPoint(epochMillis, 0f, -90f)
    val start = (pass?.rise?.epochMillis ?: epochMillis) - 60_000
    val end = (pass?.set?.epochMillis ?: epochMillis) + 60_000
    val iss = Glimpse()
    val heights = FloatArray(SAMPLES)
    val sun = FloatArray(SAMPLES) {
        iss.at(orbit, start + (end - start) * it / (SAMPLES - 1), place)
        heights[it] = iss.altitude.toFloat()
        iss.sunAltitude.toFloat()
    }
    fun instant(point: PassPoint?) = point?.let { Instant.ofEpochMilli(it.epochMillis) }
    val passage = Passage(
        if (pass == null) PassageKind.NEVER_UP else PassageKind.RISES_AND_SETS, instant(pass?.rise), Instant.ofEpochMilli((pass?.top ?: top).epochMillis), instant(pass?.set),
        (pass?.top ?: top).altitude, (pass?.top ?: top).azimuth,
    )
    return Course(Target.Iss, start, end, heights, sun, passage, pass?.sight?.top?.let { Sighting(Instant.ofEpochMilli(it.epochMillis), it.altitude, it.azimuth) }, pass)
}

private const val SAMPLES = 97

private fun altitudes(target: Target, catalog: Catalog, place: Place, start: Long, end: Long): FloatArray {
    val sky = Sky(Instant.ofEpochMilli((start + end) / 2), place)
    val observer = place.toObserver()
    return FloatArray(SAMPLES) {
        val time = start + (end - start) * it / (SAMPLES - 1)
        if (target is Target.Body) {
            target.body.position(Instant.ofEpochMilli(time).toTime(), observer).altitude.toFloat()
        } else {
            sky.orient(time, place)
            sky.altitude(target.vectors(catalog, sky), target.index)
        }
    }
}

/** Où en est un astre à un instant : ce que l'on dit en quelques mots dans la recherche et sur sa fiche. */
enum class Standing {
    /** Visible en ce moment. */
    VISIBLE,

    /** Levé, mais le ciel est encore trop clair pour lui : il sera visible plus tard dans la nuit. */
    TOO_BRIGHT,

    /** Sous l'horizon, il se lève avant la fin de la nuit. */
    RISES,

    /** Déjà passé : couché, ou noyé dans l'aube. */
    GONE,

    /** Rien à voir cette nuit : trop bas, ou trop près du Soleil. */
    HIDDEN,

    /** Ne passe jamais au-dessus de cet horizon. */
    NEVER,
}

/** `altitude` et `sunAltitude` : hauteurs à cet instant, en degrés. */
fun standing(course: Course, magnitude: Float, epochMillis: Long, altitude: Float, sunAltitude: Float): Standing {
    val rise = course.passage.rise?.toEpochMilli()
    if (course.target == Target.Body(SolarBody.SUN)) {
        return if (altitude > HORIZON) Standing.VISIBLE else if (course.passage.kind == PassageKind.NEVER_UP) Standing.HIDDEN else Standing.RISES
    }
    if (course.passage.kind == PassageKind.NEVER_UP) return if (course.target is Target.Body) Standing.HIDDEN else Standing.NEVER
    if (altitude > HORIZON && sunAltitude <= darkEnough(magnitude) + .3) return Standing.VISIBLE
    val best = course.best ?: return Standing.HIDDEN
    if (rise != null && epochMillis < rise && altitude <= HORIZON) return Standing.RISES
    return if (epochMillis < best.instant.toEpochMilli()) Standing.TOO_BRIGHT else Standing.GONE
}

/** Ce qui vaut le coup d'œil à cet instant, du plus remarquable au moins : astres, étoiles célèbres et grandes constellations. */
fun highlights(catalog: Catalog, sky: Sky, limit: Int): List<Target> {
    val sun = sky.altitude(sky.directions, 0)
    fun visible(target: Target, least: Float) =
        sky.altitude(target.vectors(catalog, sky), target.index) >= least && sun <= darkEnough(target.magnitude(catalog, sky))
    val bodies = SolarBody.entries.drop(1).map { Target.Body(it) }.filter { visible(it, 5f) && sky.magnitude[it.index] < 4 }.sortedBy { sky.magnitude[it.index] }
    val stars = (0 until 60).filter { catalog.properName(it) != null }.map { Target.Star(it) }.filter { visible(it, 12f) }
    val figures = catalog.constellations.indices.filter { catalog.constellations[it].rank == 1 }.map { Target.Figure(it) }.filter { visible(it, 25f) }
        .sortedByDescending { sky.altitude(catalog.centers, it.index) }
    // Un peu de tout : les constellations s'intercalent entre les étoiles.
    val rest = (0 until max(stars.size, figures.size)).flatMap { listOfNotNull(stars.getOrNull(it), figures.getOrNull(it)) }
    return (bodies + rest).take(limit)
}

/** Latitude à franchir pour voir une direction de déclinaison `dec` (degrés) à au moins 10° de hauteur, ou null si elle passe déjà. */
fun latitudeToSee(dec: Float, latitude: Double): Int? {
    if (90 - abs(latitude - dec) >= 0) return null
    return if (latitude > dec) (dec + 80).toInt() else (dec - 80).toInt()
}
