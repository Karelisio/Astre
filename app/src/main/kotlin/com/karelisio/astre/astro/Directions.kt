package com.karelisio.astre.astro

import kotlin.math.abs
import kotlin.math.roundToInt

private val Cardinals = listOf("nord", "nord-est", "est", "sud-est", "sud", "sud-ouest", "ouest", "nord-ouest")

/** Où regarder, en clair : « plein sud, à mi-hauteur ». Angles en degrés, hauteur sans réfraction. */
fun describeDirection(azimuth: Float, altitude: Float): String {
    if (altitude < HORIZON) return "sous l'horizon"
    if (altitude >= 75) return "presque au zénith"
    val sector = (azimuth / 45).roundToInt()
    val name = Cardinals[sector.mod(8)]
    val heading = when {
        sector % 2 == 0 && abs(azimuth - sector * 45) <= 5 -> "plein $name"
        name.startsWith("est") || name.startsWith("ouest") -> "à l'$name"
        else -> "au $name"
    }
    val height = when {
        altitude < 10 -> "au ras de l'horizon"
        altitude < 30 -> "assez bas"
        altitude < 55 -> "à mi-hauteur"
        else -> "haut dans le ciel"
    }
    return "$heading, $height"
}
