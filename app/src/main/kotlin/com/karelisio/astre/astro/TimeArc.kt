package com.karelisio.astre.astro

import java.time.Duration
import java.time.Instant
import kotlin.math.abs

private const val DAY = 86_400_000L

/** Part de l'arc laissée à chaque bout au jour qui précède et à celui qui suit. */
private const val TAIL = .11f

/** La Lune posée sur l'arc, au moment où elle est la plus haute de la nuit. `limb` : voir [Sky.moonLimbAngle]. */
class ArcMoon(val epochMillis: Long, val lit: Float, val limb: Float)

/**
 * Une nuit étalée sur un arc, de 0 à 1. Le coucher et le lever du Soleil sont proches des bouts ; au-delà, le jour précédent et
 * le jour suivant sont serrés. Sans coucher ni lever (étés et hivers polaires), l'arc va de midi à midi, à pas constant.
 */
class TimeArc(val night: Night) {
    /** Du coucher au lever, ou de midi à midi. */
    val start = (night.sunset ?: night.midnight.minus(Duration.ofHours(12))).toEpochMilli()
    val end = (night.sunrise ?: night.midnight.plus(Duration.ofHours(12))).toEpochMilli()

    /** Durée du jour qui touche la nuit, donc serré dans chaque bout. */
    private val day = (DAY - (end - start)).coerceAtLeast(0)
    private val tail = TAIL * (day / (2 * 3_600_000f)).coerceAtMost(1f)

    val moon = moonOfNight()

    // Hauteur du Soleil aux moments connus, dans l'ordre.
    private val times: LongArray
    private val altitudes: FloatArray

    init {
        val latitude = abs(night.place.latitude.toFloat())
        val noon = night.lowestSun + 2 * (90 - latitude)
        val half = day / 2
        val known = listOf(
            start - day to (-.83f).takeIf { day > 0 }, start - half to noon.takeIf { day > 0 }, night.sunset?.toEpochMilli() to -.83f, night.civilDusk?.toEpochMilli() to -6f,
            night.nauticalDusk?.toEpochMilli() to -12f, night.astronomicalDusk?.toEpochMilli() to -18f, night.midnight.toEpochMilli() to night.lowestSun,
            night.astronomicalDawn?.toEpochMilli() to -18f, night.nauticalDawn?.toEpochMilli() to -12f, night.civilDawn?.toEpochMilli() to -6f,
            night.sunrise?.toEpochMilli() to -.83f, end + half to noon.takeIf { day > 0 }, end + day to (-.83f).takeIf { day > 0 },
        ).toMutableList()
        // Sans coucher, midi est au bout de l'arc.
        if (night.sunset == null) known.add(0, start to noon)
        if (night.sunrise == null) known.add(end to noon)
        val usable = known.filter { it.first != null && it.second != null }
        times = LongArray(usable.size) { usable[it].first!! }
        altitudes = FloatArray(usable.size) { usable[it].second!! }
    }

    fun fraction(epochMillis: Long): Float = when {
        epochMillis < start -> if (day == 0L) 0f else tail * (1 - (start - epochMillis) / day.toFloat())
        epochMillis > end -> if (day == 0L) 1f else 1 - tail * (1 - (epochMillis - end) / day.toFloat())
        else -> tail + (1 - 2 * tail) * ((epochMillis - start).toDouble() / (end - start)).toFloat()
    }.coerceIn(0f, 1f)

    fun epochMillis(fraction: Float): Long {
        val f = fraction.coerceIn(0f, 1f).toDouble()
        return when {
            f < tail -> start - (day * (1 - f / tail)).toLong()
            f > 1 - tail -> end + (day * (1 - (1 - f) / tail)).toLong()
            else -> start + ((end - start) * (f - tail) / (1 - 2 * tail)).toLong()
        }
    }

    /** Hauteur approchée du Soleil, juste au coucher, au lever et aux crépuscules : de quoi teinter l'arc. */
    fun sunAltitude(epochMillis: Long): Float {
        val i = times.indexOfFirst { it >= epochMillis }
        if (i < 0) return altitudes.last()
        if (i == 0) return altitudes.first()
        return altitudes[i - 1] + (altitudes[i] - altitudes[i - 1]) * (epochMillis - times[i - 1]) / (times[i] - times[i - 1]).coerceAtLeast(1)
    }

    /** Vrai tant que cet arc est celui à montrer : dès le lever du Soleil, place à la nuit suivante. */
    fun holds(epochMillis: Long, place: Place) = place == night.place && epochMillis >= start - day && epochMillis < end

    private fun moonOfNight(): ArcMoon? {
        val passage = passage(SolarBody.MOON, Instant.ofEpochMilli(start), night.place)
        val top = passage.culmination.takeIf { passage.kind != PassageKind.NEVER_UP }
        val at = listOfNotNull(top, passage.rise, passage.set).firstOrNull { it.toEpochMilli() in start..end } ?: return null
        val sky = Sky(at, night.place)
        return ArcMoon(at.toEpochMilli(), sky.illumination[SolarBody.MOON.ordinal], sky.moonLimbAngle())
    }
}

/** L'arc de la nuit en cours ou, de jour, de la nuit à venir. Quelques millisecondes : hors du fil principal. */
fun timeArc(epochMillis: Long, place: Place): TimeArc {
    val instant = Instant.ofEpochMilli(epochMillis)
    val next = night(instant, place)
    // Sous le soleil de minuit, « la nuit suivante » peut être à 24 heures : la plus proche est alors la précédente.
    val far = next.kind == NightKind.MIDNIGHT_SUN && next.midnight.toEpochMilli() - epochMillis > DAY / 2
    return TimeArc(if (far) night(instant.minus(Duration.ofHours(12)), place) else next)
}
