package com.karelisio.astre.astro

import java.time.Duration
import java.time.Instant
import kotlin.math.abs

private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR

/** Couverture nuageuse prévue, heure par heure, en pourcentage du ciel ; -1 si elle manque. */
class Clouds(private val times: LongArray, private val covers: IntArray) {
    /** Entre deux heures connues, ou null hors de la prévision. */
    fun at(epochMillis: Long): Int? {
        val i = times.indexOfLast { it <= epochMillis }
        if (i < 0) return null
        if (i == times.lastIndex) return covers[i].takeIf { it >= 0 && epochMillis < times[i] + HOUR }
        if (covers[i] < 0 || covers[i + 1] < 0) return null
        return (covers[i] + (covers[i + 1] - covers[i]) * (epochMillis - times[i]) / (times[i + 1] - times[i])).toInt()
    }

    /** Moyenne sur une période, ou null s'il en manque un morceau. */
    fun mean(from: Long, to: Long): Int? {
        val steps = ((to - from) / (HOUR / 2)).toInt().coerceAtLeast(1)
        val all = (0..steps).map { at(from + (to - from) * it / steps) ?: return null }
        return all.average().toInt()
    }
}

/** Ce qui se passe cette nuit, à son heure. `azimuth`, `altitude` : où regarder, en degrés. */
sealed interface NightEvent {
    val epochMillis: Long
    val azimuth: Float
    val altitude: Float

    /** Un astre au meilleur moment de la nuit. */
    class Best(val target: Target, override val epochMillis: Long, override val azimuth: Float, override val altitude: Float) : NightEvent
    class MoonRise(override val epochMillis: Long, override val azimuth: Float) : NightEvent {
        override val altitude get() = 0f
    }
    class MoonSet(override val epochMillis: Long, override val azimuth: Float) : NightEvent {
        override val altitude get() = 0f
    }
    class Station(val pass: IssPass, val sight: PassSight) : NightEvent {
        override val epochMillis get() = sight.start.epochMillis
        override val azimuth get() = sight.top.azimuth
        override val altitude get() = sight.top.altitude
    }
    class Meteors(val peak: ShowerPeak, override val epochMillis: Long) : NightEvent {
        override val azimuth get() = peak.azimuth
        override val altitude get() = peak.altitude
    }
}

enum class SkyQuality {
    /** Le Soleil ne descend pas assez : pas d'étoiles. */
    BRIGHT,
    CLEAR,

    /** Couvert, sauf entre `from` et `until`. */
    BREAK,

    /** Des nuages, sans vraie éclaircie ni ciel bouché. */
    PARTLY,
    OVERCAST,

    /** Pas de prévision. */
    UNKNOWN,
}

/**
 * Ce que vaut la nuit, à partir de maintenant. `star` : l'astre qui la domine, la Lune mise à part, visible entre `starFrom` et
 * `starUntil`. `nextClear` : la prochaine nuit dégagée, quand celle-ci ne l'est pas.
 */
class Outlook(
    val quality: SkyQuality, val from: Long, val until: Long, val star: Target?, val starFrom: Long, val starUntil: Long, val nextClear: Long?,
)

/** Une nuit et ce qui vaut la peine de lever la tête. `now` : instant du calcul. */
class Tonight(
    val now: Long, val arc: TimeArc, val events: List<NightEvent>, val outlook: Outlook, val moon: MoonPhase, val moonLit: Float,
    /** Passages visibles d'ici [days] jours, cette nuit comprise. */
    val passes: List<IssPass>,
    /** Jours couverts par l'orbite, dix au plus. */
    val days: Int,
    /** Faux si l'ISS ne monte jamais assez haut en ce lieu. */
    val reached: Boolean,
)

/** La nuit de `epochMillis`, ou la suivante s'il fait jour. Pur : tout ce qu'il faut est en paramètre. Une demi-seconde au plus, hors du fil principal. */
fun tonight(catalog: Catalog, place: Place, epochMillis: Long, orbit: Orbit?, clouds: Clouds?): Tonight {
    val arc = timeArc(epochMillis, place)
    val moon = Sky(arc.night.midnight, place)
    val all = orbit?.passes(place, epochMillis - DAY)?.takeWhile { it.rise.epochMillis < epochMillis + 10 * DAY }?.toList().orEmpty()
    val passes = all.filter { it.sight != null && (it.sight.end.epochMillis > epochMillis || it.sight.start.epochMillis > arc.start) }
    val stations = passes.map { NightEvent.Station(it, it.sight!!) }.filter { it.epochMillis in arc.start..arc.end }
    val meteors = showerOf(arc.night)?.let { peak -> peak.best?.let { NightEvent.Meteors(peak, it) } }
    val events = bests(catalog, arc) + moonEvents(arc) + stations + listOfNotNull(meteors)
    return Tonight(
        epochMillis, arc, events.sortedBy { it.epochMillis }, outlook(catalog, arc, epochMillis, clouds), moonPhase(moon.moonElongation), moon.illumination[SolarBody.MOON.ordinal],
        passes.filter { it.sight!!.end.epochMillis > epochMillis }, orbit?.daysLeft(epochMillis) ?: 0, all.isNotEmpty(),
    )
}

/** Les planètes, puis quelques étoiles et constellations réparties dans la nuit. */
private fun bests(catalog: Catalog, arc: TimeArc): List<NightEvent.Best> {
    val seen = (1..5).flatMap { highlights(catalog, Sky(Instant.ofEpochMilli(arc.start + (arc.end - arc.start) * it / 6), arc.night.place), 9) }.distinct()
    // Une planète ne se montre parfois qu'au crépuscule.
    val planets = SolarBody.entries.drop(2).map { Target.Body(it) }.filter { Sky(arc.night.midnight, arc.night.place).magnitude[it.index] < 3 }
    val placed = ArrayList<NightEvent.Best>()
    for (target in planets + seen.filter { it !is Target.Body }) {
        val best = course(target, catalog, arc, arc.start).best ?: continue
        val time = best.instant.toEpochMilli().coerceIn(arc.start, arc.end)
        // Une nuit n'est pas un catalogue : les étoiles laissent de l'air autour d'elles.
        if (target !is Target.Body && (best.altitude < 20 || placed.size >= 8 || placed.any { abs(it.epochMillis - time) < 80 * 60_000 })) continue
        placed += NightEvent.Best(target, time, best.azimuth, best.altitude)
    }
    return placed
}

private fun moonEvents(arc: TimeArc): List<NightEvent> {
    val place = arc.night.place
    // Le passage en cours au début de la nuit, puis le suivant.
    val first = passage(SolarBody.MOON, Instant.ofEpochMilli(arc.start), place)
    val second = passage(SolarBody.MOON, (first.set ?: first.culmination).plus(Duration.ofMinutes(30)), place)
    fun azimuth(instant: Instant) = Sky(instant, place).run { azimuth(directions, SolarBody.MOON.ordinal) }
    return listOf(first, second).flatMap { listOfNotNull(it.rise?.let { at -> NightEvent.MoonRise(at.toEpochMilli(), azimuth(at)) }, it.set?.let { at -> NightEvent.MoonSet(at.toEpochMilli(), azimuth(at)) }) }
        .filter { it.epochMillis in arc.start..arc.end }.distinctBy { it.epochMillis / 60_000 }
}

/** Couverture sous laquelle le ciel est dit dégagé, au-dessus de laquelle il est dit couvert. */
private const val CLEAR = 35
private const val OVERCAST = 80

private fun outlook(catalog: Catalog, arc: TimeArc, now: Long, clouds: Clouds?): Outlook {
    val night = arc.night
    val dusk = night.civilDusk?.toEpochMilli() ?: arc.start
    val dawn = night.civilDawn?.toEpochMilli() ?: arc.end
    // Trop tard pour cette nuit : on parle de la fin. En été, elle dure parfois moins d'une demi-heure.
    val from = now.coerceIn(dusk, maxOf(dusk, dawn - HOUR / 2))
    if (night.lowestSun > -6) return Outlook(SkyQuality.BRIGHT, from, dawn, null, from, dawn, null)
    val step = HOUR / 2
    val times = LongArray(((dawn - from) / step).toInt() + 1) { from + it * step }
    val covers = clouds?.let { sky -> times.map { sky.at(it) } }?.takeIf { null !in it }?.filterNotNull()
    var quality = SkyQuality.UNKNOWN
    var open = from
    var close = dawn
    if (covers != null) {
        // La plus longue éclaircie.
        var run = 0
        var longest = 0
        for (i in covers.indices) {
            run = if (covers[i] <= CLEAR) run + 1 else 0
            if (run > longest) {
                longest = run
                open = times[i - run + 1]
                close = if (i == covers.lastIndex) dawn else times[i]
            }
        }
        quality = when {
            covers.count { it <= CLEAR } >= .8f * covers.size -> SkyQuality.CLEAR
            longest >= 3 -> SkyQuality.BREAK
            covers.count { it >= OVERCAST } >= .8f * covers.size -> SkyQuality.OVERCAST
            else -> SkyQuality.PARTLY
        }
        if (quality != SkyQuality.BREAK) {
            open = from
            close = dawn
        }
    }
    val star = dominant(catalog, arc, open, close)
    val clear = if (quality == SkyQuality.OVERCAST || quality == SkyQuality.PARTLY) (1..9).map { night.midnight.toEpochMilli() + it * DAY }
        .firstOrNull { (clouds?.mean(it - 3 * HOUR, it + 3 * HOUR) ?: 100) <= CLEAR } else null
    return Outlook(quality, open, close, star?.first, star?.second ?: open, star?.third ?: close, clear)
}

/** L'astre qui domine entre ces deux heures, la Lune mise à part, et quand il se voit. */
private fun dominant(catalog: Catalog, arc: TimeArc, from: Long, until: Long): Triple<Target, Long, Long>? {
    val steps = ((until - from) / (HOUR / 6)).toInt().coerceAtLeast(1)
    val skies = List(steps + 1) { Sky(Instant.ofEpochMilli(from + (until - from) * it / steps), arc.night.place) }
    val candidates = SolarBody.entries.drop(2).map { Target.Body(it) } + (0 until 12).filter { catalog.properName(it) != null }.map { Target.Star(it) }
    return candidates.mapNotNull { target ->
        val up = skies.indices.filter { i ->
            val sky = skies[i]
            sky.altitude(target.vectors(catalog, sky), target.index) > 8 && sky.altitude(sky.directions, 0) <= darkEnough(target.magnitude(catalog, sky)) + .3
        }
        // Une demi-heure au moins, et d'un seul tenant.
        if (up.size < 4 || up.last() - up.first() >= up.size) null else Triple(target, from + (until - from) * up.first() / steps, from + (until - from) * up.last() / steps)
        // Vénus qui se lève avant l'aube ne domine pas la soirée : une demi-magnitude de moins par heure d'attente.
    }.minByOrNull { (target, first) -> target.magnitude(catalog, skies[0]) + .5f * (first - from) / HOUR }
}
