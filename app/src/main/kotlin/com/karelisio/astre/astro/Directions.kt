package com.karelisio.astre.astro

import io.github.cosinekitty.astronomy.constellation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.roundToInt

private val Cardinals = listOf("nord", "nord-est", "est", "sud-est", "sud", "sud-ouest", "ouest", "nord-ouest")

/** « sud-ouest ». */
fun cardinal(azimuth: Float) = Cardinals[(azimuth / 45).roundToInt().mod(8)]

/** « plein sud », « à l'est », « au nord-ouest » : l'azimut, en degrés, en clair. */
fun heading(azimuth: Float): String {
    val sector = (azimuth / 45).roundToInt()
    val name = cardinal(azimuth)
    return when {
        sector % 2 == 0 && abs(azimuth - sector * 45) <= 5 -> "plein $name"
        name.startsWith("est") || name.startsWith("ouest") -> "à l'$name"
        else -> "au $name"
    }
}

/** Le chemin d'un passage : « apparaît à l'ouest, culmine au sud à 62°, s'éteint à l'est dans l'ombre de la Terre ». */
fun PassSight.path(): String {
    val rises = "apparaît ${heading(start.azimuth)}"
    val ends = if (fades) "s'éteint ${heading(end.azimuth)} dans l'ombre de la Terre" else "disparaît ${heading(end.azimuth)}"
    // Sortie de l'ombre déjà au plus haut, elle ne fait que descendre.
    if (top.epochMillis == start.epochMillis) return "$rises à ${top.altitude.roundToInt()}°, puis $ends"
    if (top.epochMillis == end.epochMillis) return "$rises, monte jusqu'à ${top.altitude.roundToInt()}° et $ends"
    val highest = if (top.altitude >= 80) "passe au-dessus de ta tête" else "culmine ${heading(top.azimuth)} à ${top.altitude.roundToInt()}°"
    return "$rises, $highest, $ends"
}

/** Où regarder, en clair : « plein sud, à mi-hauteur ». Angles en degrés, hauteur sans réfraction. */
fun describeDirection(azimuth: Float, altitude: Float): String {
    if (altitude < HORIZON) return "sous l'horizon"
    if (altitude >= 75) return "presque au zénith"
    val height = when {
        altitude < 10 -> "au ras de l'horizon"
        altitude < 30 -> "assez bas"
        altitude < 55 -> "à mi-hauteur"
        else -> "haut dans le ciel"
    }
    return "${heading(azimuth)}, $height"
}

/** Symbole de la constellation qui contient une direction équatoriale J2000, selon les limites officielles. */
fun constellationAt(x: Float, y: Float, z: Float): String =
    constellation((atan2(y, x) * 12 / PI).mod(24.0), asin(z.coerceIn(-1f, 1f)) * 180 / PI).symbol
