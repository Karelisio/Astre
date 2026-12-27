package com.karelisio.astre.ui

import com.karelisio.astre.astro.Catalog
import com.karelisio.astre.astro.Course
import com.karelisio.astre.astro.Sky
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Standing
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.describeDirection
import com.karelisio.astre.astro.magnitude
import com.karelisio.astre.astro.standing
import com.karelisio.astre.astro.vectors

/** Un astre à l'instant affiché. `text` : où il est, ou quand il sera visible, en quelques mots. */
internal data class Here(val standing: Standing, val text: String)

/** `sky` doit être orienté à cet instant. */
internal fun here(course: Course, catalog: Catalog, sky: Sky, epochMillis: Long): Here {
    val target = course.target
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

internal fun Target.isSun() = this == Target.Body(SolarBody.SUN)
