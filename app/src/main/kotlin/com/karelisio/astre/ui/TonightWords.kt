package com.karelisio.astre.ui

import android.content.res.Resources
import com.karelisio.astre.R
import com.karelisio.astre.astro.Catalog
import com.karelisio.astre.astro.MoonGlare
import com.karelisio.astre.astro.MoonPhase
import com.karelisio.astre.astro.NightKind
import com.karelisio.astre.astro.Outlook
import com.karelisio.astre.astro.SkyQuality
import com.karelisio.astre.astro.Tonight
import com.karelisio.astre.astro.name
import com.karelisio.astre.astro.NightEvent
import com.karelisio.astre.astro.Shower
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.describeDirection
import com.karelisio.astre.astro.heading
import com.karelisio.astre.astro.path
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val MINUTE = 60_000L

/** Ce que vaut la nuit, en une phrase sans point : « Belle nuit : Jupiter domine jusqu'à 3 h ». Aussi pour le widget. */
fun Tonight.headline(resources: Resources, catalog: Catalog): String {
    val star = outlook.star?.name(catalog)
    return when (outlook.quality) {
        SkyQuality.BRIGHT -> resources.getString(if (arc.night.kind == NightKind.MIDNIGHT_SUN) R.string.tonight_midnight_sun else R.string.tonight_bright)
        SkyQuality.CLEAR -> if (star == null) resources.getString(R.string.tonight_clear_stars) else resources.getString(R.string.tonight_clear, outlook.reign(star, resources))
        SkyQuality.BREAK -> {
            val from = halfHour(outlook.from)
            val until = halfHour(outlook.until)
            if (star == null) resources.getString(R.string.tonight_break, from, until) else resources.getString(R.string.tonight_break_star, from, until, star)
        }
        SkyQuality.PARTLY -> if (star == null) resources.getString(R.string.tonight_partly) else resources.getString(R.string.tonight_partly_star, star)
        SkyQuality.OVERCAST -> resources.getString(R.string.tonight_overcast)
        SkyQuality.UNKNOWN -> if (star == null) resources.getString(R.string.tonight_unknown_stars) else outlook.reign(star, resources)
    }
}

/** La même chose de plus en plus court, pour qui manque de place. */
internal fun Tonight.phrases(resources: Resources, catalog: Catalog): List<String> {
    val star = outlook.star?.name(catalog)
    val middle = when (outlook.quality) {
        SkyQuality.CLEAR -> star?.let { outlook.reign(it, resources) }
        SkyQuality.BREAK -> resources.getString(R.string.tonight_break, halfHour(outlook.from), halfHour(outlook.until))
        SkyQuality.PARTLY -> resources.getString(R.string.tonight_partly)
        else -> null
    }
    val short = when (outlook.quality) {
        SkyQuality.BRIGHT -> R.string.tonight_brief_bright
        SkyQuality.CLEAR -> R.string.tonight_brief_clear
        SkyQuality.BREAK -> R.string.tonight_brief_break
        SkyQuality.PARTLY -> R.string.tonight_brief_partly
        SkyQuality.OVERCAST -> R.string.tonight_brief_overcast
        SkyQuality.UNKNOWN -> R.string.tonight_brief_unknown
    }
    return listOfNotNull(headline(resources, catalog), middle, resources.getString(short))
}

/** « Jupiter domine jusqu'à 3 h ». */
private fun Outlook.reign(star: String, resources: Resources): String {
    val late = starFrom - from > 40 * MINUTE
    val short = until - starUntil > 40 * MINUTE
    return when {
        late && short -> resources.getString(R.string.tonight_star_between, star, halfHour(starFrom), halfHour(starUntil))
        late -> resources.getString(R.string.tonight_star_from, star, halfHour(starFrom))
        short -> resources.getString(R.string.tonight_star_until, star, halfHour(starUntil))
        else -> resources.getString(R.string.tonight_star_all, star)
    }
}

/** Ce qui complète la phrase : la Lune, puis la suite quand le ciel est mauvais ou inconnu. */
internal fun Tonight.details(resources: Resources): String {
    val moonText = if (moon == MoonPhase.NEW) resources.getString(R.string.tonight_moon_dark, moon.sentence) else resources.getString(R.string.tonight_moon, moon.sentence, (100 * moonLit).roundToInt())
    val next = when (outlook.quality) {
        SkyQuality.OVERCAST, SkyQuality.PARTLY -> outlook.nextClear?.let { resources.getString(R.string.tonight_next_clear, eveningOf(it)) } ?: resources.getString(R.string.tonight_no_clear)
        SkyQuality.UNKNOWN -> resources.getString(R.string.tonight_no_weather)
        SkyQuality.BRIGHT -> if (arc.night.kind == NightKind.MIDNIGHT_SUN) {
            resources.getString(R.string.tonight_midnight_sun_text, arc.night.lowestSun.roundToInt(), arc.night.midnight.toEpochMilli().asHour())
        } else null
        else -> null
    }
    return listOfNotNull(next, moonText).joinToString("\n")
}

internal fun MoonGlare.words(resources: Resources) = resources.getString(
    when (this) {
        MoonGlare.NONE -> R.string.meteors_dark
        MoonGlare.SLIGHT -> R.string.meteors_slight
        MoonGlare.STRONG -> R.string.meteors_strong
    },
)

/** « 3 h » ou « 3 h 30 » : une prévision ne mérite pas mieux. */
internal fun halfHour(epochMillis: Long): String {
    val time = local(epochMillis + 15 * MINUTE)
    return "${time.hour}\u00A0h" + if (time.minute >= 30) "\u00A030" else ""
}

/** La soirée d'une nuit dont voici le milieu : « mardi soir », « le 14 janvier au soir ». */
private fun eveningOf(midnight: Long) = local(midnight - 6 * 60 * MINUTE).format(DateTimeFormatter.ofPattern("EEEE d", Locale.FRENCH)) + " au soir"

/** « Nuit du 14 au 15 mai ». */
internal fun Tonight.dates(resources: Resources): String {
    val evening = local(arc.night.midnight.toEpochMilli() - 6 * 60 * MINUTE)
    return nightDates(resources, evening.toInstant().toEpochMilli())
}

internal fun nightDates(resources: Resources, evening: Long): String {
    val from = local(evening).toLocalDate()
    val to = from.plusDays(1)
    fun day(pattern: String, date: LocalDate) = date.format(DateTimeFormatter.ofPattern(pattern, Locale.FRENCH)).let { if (date.dayOfMonth == 1) it.replaceFirst("1", "1er") else it }
    return resources.getString(R.string.tonight_dates, day(if (from.month == to.month) "d" else "d MMMM", from), day("d MMMM", to))
}

/** Un nombre honnête : 87 devient « 90 », 12 devient « 12 ». */
internal fun roundRate(rate: Float) = (if (rate < 15) rate.roundToInt() else (rate / 10).roundToInt() * 10).toString()

/** La constellation d'où semble venir cette pluie. */
internal fun Shower.home(catalog: Catalog): Target.Figure = Target.Figure(catalog.constellations.indexOfFirst { it.symbol == symbol })

internal fun NightEvent.target(catalog: Catalog): Target = when (this) {
    is NightEvent.Best -> target
    is NightEvent.MoonRise, is NightEvent.MoonSet -> Target.Body(SolarBody.MOON)
    is NightEvent.Station -> Target.Iss
    is NightEvent.Meteors -> peak.shower.home(catalog)
}

internal fun NightEvent.isOver(now: Long) = (if (this is NightEvent.Station) sight.end.epochMillis else epochMillis + 15 * MINUTE) < now

internal fun NightEvent.title(resources: Resources, catalog: Catalog): String = when (this) {
    is NightEvent.Best -> target.name(catalog)
    is NightEvent.MoonRise -> resources.getString(R.string.tonight_moonrise)
    is NightEvent.MoonSet -> resources.getString(R.string.tonight_moonset)
    is NightEvent.Station -> resources.getString(R.string.tonight_iss)
    is NightEvent.Meteors -> resources.getString(R.string.tonight_meteors, peak.shower.label)
}

/** Où regarder, et combien de temps. */
internal fun NightEvent.text(resources: Resources): String = when (this) {
    is NightEvent.Best -> describeDirection(azimuth, altitude).replaceFirstChar(Char::uppercase)
    is NightEvent.MoonRise, is NightEvent.MoonSet -> heading(azimuth).replaceFirstChar(Char::uppercase)
    is NightEvent.Station -> resources.getString(R.string.tonight_iss_text, durationText(sight.duration), sight.path())
    is NightEvent.Meteors -> resources.getString(R.string.tonight_meteors_text, roundRate(peak.hourly), peak.moon.words(resources))
}
