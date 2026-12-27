package com.karelisio.astre.astro

import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/** Ce que l'on peut choisir dans le ciel. `index` : rang dans [SolarBody], dans le catalogue d'étoiles ou dans les constellations. */
sealed interface Target {
    val index: Int

    data class Body(val body: SolarBody) : Target {
        override val index get() = body.ordinal
    }

    data class Star(override val index: Int) : Target

    data class Figure(override val index: Int) : Target

    /** La Station spatiale internationale : elle traverse le ciel en quelques minutes. */
    data object Iss : Target {
        override val index get() = 0
    }
}

/** Faux pour un rang venu d'ailleurs que le catalogue n'a pas. */
fun Target.isIn(catalog: Catalog) = when (this) {
    is Target.Star -> index in 0 until catalog.size
    is Target.Figure -> index in catalog.constellations.indices
    else -> true
}

/** Tableau de directions J2000 où lire la case [Target.index] : voir [Sky.azimuth] et [passage]. */
fun Target.vectors(catalog: Catalog, sky: Sky): FloatArray = when (this) {
    is Target.Body -> sky.directions
    is Target.Star -> catalog.directions
    is Target.Figure -> catalog.centers
    Target.Iss -> sky.station
}

/** Une constellation compte comme une étoile moyenne : il faut une vraie nuit pour reconnaître son dessin. */
fun Target.magnitude(catalog: Catalog, sky: Sky): Float = when (this) {
    is Target.Body -> sky.magnitude[index]
    is Target.Star -> catalog.magnitude[index]
    is Target.Figure -> 2.5f
    Target.Iss -> sky.iss.magnitude
}

fun Target.name(catalog: Catalog): String = when (this) {
    is Target.Body -> body.label
    is Target.Star -> catalog.properName(index) ?: catalog.designation(index)
    is Target.Figure -> catalog.constellations[index].name
    Target.Iss -> "ISS"
}

/** Nature de l'astre, en clair : « planète géante gazeuse », « étoile supergéante rouge ». */
fun Target.kind(catalog: Catalog): String = when (this) {
    is Target.Body -> when (body) {
        SolarBody.SUN -> "notre étoile"
        SolarBody.MOON -> "satellite de la Terre"
        SolarBody.MERCURY, SolarBody.VENUS, SolarBody.MARS -> "planète rocheuse"
        SolarBody.JUPITER, SolarBody.SATURN -> "planète géante gazeuse"
        SolarBody.URANUS, SolarBody.NEPTUNE -> "planète géante de glaces"
    }
    is Target.Star -> starKind(catalog.temperature(index), catalog.luminosity(index))
    is Target.Figure -> "constellation"
    Target.Iss -> "station spatiale internationale"
}

/**
 * Type d'une étoile d'après sa température et sa luminosité visible ; seulement ce qui est connu (NaN : inconnu). Les seuils
 * séparent les cas nets : une étoile chaude très lumineuse mais pas supergéante reste simplement « bleue » ou « blanche ».
 */
internal fun starKind(kelvin: Float, luminosity: Float): String {
    if (kelvin.isNaN()) return "étoile"
    val color = when {
        kelvin >= 10300 -> "bleue"
        kelvin >= 7400 -> "blanche"
        kelvin >= 6000 -> "blanc-jaune"
        kelvin >= 5200 -> "jaune"
        kelvin >= 3800 -> "orange"
        else -> "rouge"
    }
    val size = when {
        luminosity.isNaN() -> ""
        // Blanc-jaune ou jaune, une étoile ne brille autant qu'en supergéante : la Polaire, Sadr.
        luminosity > 8000 || luminosity > 1000 && kelvin in 5000f..7600f -> "supergéante "
        kelvin < 5500 && luminosity > 10 -> "géante "
        kelvin < 5200 && luminosity < 1 -> "naine "
        else -> ""
    }
    return "étoile $size$color"
}

private const val KM_PER_AU = 149_597_870.7
private const val LIGHT_YEARS_PER_PARSEC = 3.26156
private const val LIGHT_SECONDS_PER_AU = 499.005

/** Distance d'un astre du Système solaire, depuis des unités astronomiques : « 384 400 km », « 635 millions de km ». */
fun solarDistance(au: Float): String {
    val km = au * KM_PER_AU
    return when {
        km < 1e6 -> "%,d km".format(Locale.FRENCH, (km / 100).roundToInt() * 100)
        km < 9.95e6 -> "%.1f millions de km".format(Locale.FRENCH, km / 1e6)
        km < 9.995e8 -> "${(km / 1e6).roundToInt()} millions de km"
        km < 1.995e9 -> "%.2f milliard de km".format(Locale.FRENCH, km / 1e9)
        else -> "%.2f milliards de km".format(Locale.FRENCH, km / 1e9)
    }
}

/** Distance d'une étoile, depuis des parsecs, ou null si elle est inconnue. Au-delà de 100 années-lumière, deux chiffres sûrs. */
fun starDistance(parsecs: Float): String? = lightYears(parsecs)?.let {
    if (it < 100) "%.1f années-lumière".format(Locale.FRENCH, it) else "environ ${rounded(it)} années-lumière"
}

private fun lightYears(parsecs: Float) = if (parsecs.isNaN()) null else parsecs * LIGHT_YEARS_PER_PARSEC

/** Ce que la distance veut dire : l'âge de la lumière reçue. */
fun lightAge(target: Target, catalog: Catalog, sky: Sky): String? = when (target) {
    is Target.Body -> (sky.distance[target.index] * LIGHT_SECONDS_PER_AU).let { seconds ->
        val time = when {
            seconds < 2 -> "un peu plus d'une seconde"
            seconds < 90 * 60 -> "${(seconds / 60).roundToInt()} minutes"
            else -> "%d h %02d".format((seconds / 60).roundToInt() / 60, (seconds / 60).roundToInt() % 60)
        }
        "Sa lumière met $time pour venir jusqu'à toi."
    }
    is Target.Star -> lightYears(catalog.distance[target.index])?.let {
        "La lumière que tu vois est partie il y a ${if (it < 100) it.roundToInt().toString() else "environ " + rounded(it)} ans."
    }
    is Target.Figure, Target.Iss -> null
}

/** Deux chiffres significatifs : « 640 », « 1 400 ». */
internal fun rounded(value: Double): String {
    val step = 10.0.pow(log10(value).toInt() - 1).coerceAtLeast(1.0)
    return "%,d".format(Locale.FRENCH, ((value / step).roundToInt() * step).roundToInt())
}

/** Avec quoi voir un astre de cette magnitude. */
fun visibility(magnitude: Float): String = when {
    magnitude < -10 -> "Impossible à manquer"
    magnitude < 1.5 -> "Visible à l'œil nu, même en ville"
    magnitude < 3.5 -> "Visible à l'œil nu"
    magnitude < 5.5 -> "Visible à l'œil nu, loin des lumières"
    magnitude < 9 -> "Visible aux jumelles"
    else -> "Visible au télescope"
}

/** Magnitude à la française : « −2,4 ». */
fun magnitudeText(magnitude: Float): String = "%.1f".format(Locale.FRENCH, magnitude).replace('-', '−').replace("−0,0", "0,0")

private val Months = listOf("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre")

/** Le mois où une ascension droite, en heures, passe au plus haut vers 22 h au soleil : le Soleil a alors dix heures d'avance. */
fun eveningMonth(rightAscension: Double): String {
    val days = (rightAscension - 10).mod(24.0) / 24 * 365.25 // depuis l'équinoxe du 20 mars
    return Months[((days + 79) / 30.4375).toInt().mod(12)]
}
