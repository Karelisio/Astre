package com.karelisio.astre.ui

import com.karelisio.astre.astro.Catalog
import com.karelisio.astre.astro.Course
import com.karelisio.astre.astro.IssPass
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Standing
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.describeDirection
import com.karelisio.astre.astro.magnitude
import com.karelisio.astre.astro.standing
import com.karelisio.astre.astro.vectors
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Un astre à l'instant affiché. `text` : où il est, ou quand il sera visible, en quelques mots. */
internal data class Here(val standing: Standing, val text: String)

/** `sky` doit être orienté à cet instant ; `orbit` : celle de l'ISS. */
internal fun here(course: Course, catalog: Catalog, sky: Sky, epochMillis: Long, orbit: Orbit?): Here {
    val target = course.target
    if (target == Target.Iss) return hereIss(course.pass, sky, epochMillis, orbit)
    val vectors = target.vectors(catalog, sky)
    val altitude = sky.altitude(vectors, target.index)
    val standing = standing(course, target.magnitude(catalog, sky), epochMillis, altitude, sky.altitude(sky.directions, 0))
    val set = course.passage.set?.toEpochMilli()
    val text = when (standing) {
        Standing.VISIBLE -> describeDirection(sky.azimuth(vectors, target.index), altitude).replaceFirstChar(Char::uppercase)
        Standing.TOO_BRIGHT -> "Visible cette nuit, au mieux à " + course.best!!.instant.toEpochMilli().asHour()
        Standing.RISES -> course.passage.rise.let { if (it == null || it.toEpochMilli() < epochMillis) "Sous l'horizon" else "Se lève à " + it.toEpochMilli().asHour() }
        Standing.GONE -> if (set != null && set < epochMillis) "Sous l'horizon depuis " + set.asHour() else "L'aube l'efface"
        Standing.HIDDEN -> "Pas visible cette nuit"
        Standing.NEVER -> "Ne se lève jamais ici"
    }
    return Here(standing, text.replace("à ", "à\u00A0"))
}

private fun hereIss(pass: IssPass?, sky: Sky, epochMillis: Long, orbit: Orbit?): Here {
    val sight = pass?.sight
    return when {
        !sky.iss.known || orbit == null -> Here(Standing.NEVER, "Position inconnue")
        // En fin d'orbite, il reste trop peu d'heures pour dire « jamais ».
        pass == null && !orbit.covers(epochMillis + 86_400_000) -> Here(Standing.NEVER, "Position inconnue")
        pass == null -> Here(Standing.HIDDEN, "Trop basse pour être vue d'ici")
        sight == null -> Here(Standing.HIDDEN, "Pas visible " + within(orbit.daysLeft(epochMillis)))
        pass.isVisible(epochMillis) -> Here(Standing.VISIBLE, "Elle passe : " + describeDirection(sky.iss.azimuth.toFloat(), sky.iss.altitude.toFloat()))
        epochMillis < sight.start.epochMillis -> Here(Standing.RISES, "Visible " + whenText(sight.start.epochMillis, epochMillis))
        else -> Here(Standing.GONE, "Elle vient de passer")
    }
}

/** « d'ici 10 jours ». */
internal fun within(days: Int) = if (days <= 1) "d'ici demain" else "d'ici $days\u00A0jours"

/** « ce soir à 21:12 », « demain matin à 5:40 », « jeudi soir à 22:03 », « le 14 à 21:30 ». Vu de `now`. */
internal fun whenText(epochMillis: Long, now: Long): String {
    val then = local(epochMillis)
    val days = then.toLocalDate().toEpochDay() - local(now).toLocalDate().toEpochDay()
    val part = when (then.hour) {
        in 0..3 -> "dans la nuit"
        in 4..11 -> "matin"
        in 12..17 -> "après-midi"
        else -> "soir"
    }
    val day = when {
        // Après minuit, la soirée d'hier continue.
        then.hour < 4 && days <= 1 && epochMillis - now < 18 * 3_600_000 -> "cette nuit"
        days == 0L -> if (part == "après-midi") "cet après-midi" else if (part == "dans la nuit") "cette nuit" else "ce $part"
        days == 1L -> if (part == "dans la nuit") "la nuit prochaine" else "demain $part"
        else -> then.format(if (days < 7) WeekDay else MonthDay) + if (part == "dans la nuit") "" else " $part"
    }
    return "$day à\u00A0${epochMillis.asHour()}"
}

private val WeekDay = DateTimeFormatter.ofPattern("EEEE", Locale.FRENCH)
private val MonthDay = DateTimeFormatter.ofPattern("EEEE d", Locale.FRENCH)

internal fun Target.isSun() = this == Target.Body(SolarBody.SUN)
