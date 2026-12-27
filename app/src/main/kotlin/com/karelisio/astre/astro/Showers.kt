package com.karelisio.astre.astro

import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.geoVector
import io.github.cosinekitty.astronomy.rotationEqjEcl
import java.time.Duration
import java.time.Instant
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private const val RAD = PI / 180
private const val DAY = 86_400_000L

/**
 * Une pluie d'étoiles filantes. `peak` : longitude du Soleil au maximum, en degrés J2000, qui revient chaque année. `rate` : météores
 * par heure dans un ciel parfait, radiant au zénith (ZHR). `slope` : chute du taux, en puissances de dix par degré de longitude.
 * `index` : part de faibles météores, que la Lune efface d'abord. `ra`, `dec` : le radiant au maximum. `symbol` : la constellation
 * où il se trouve. `speed` en km/s.
 */
enum class Shower(
    val label: String, val peak: Double, val rate: Int, val slope: Double, val index: Double, val ra: Double, val dec: Double, val symbol: String, val speed: Int, val parent: String,
) {
    // International Meteor Organization, table de travail reprise par Stellarium (plugin MeteorShowers). Quand elle donne une fourchette,
    // le taux est celui des années récentes sans sursaut, d'après les calendriers de l'IMO.
    QUADRANTIDS("Quadrantides", 283.15, 80, 1.8, 2.1, 230.0, 49.0, "Boo", 41, "l'astéroïde 2003 EH1"),
    LYRIDS("Lyrides", 32.32, 18, .22, 2.1, 271.0, 34.0, "Lyr", 49, "la comète Thatcher"),
    ETA_AQUARIIDS("Êta aquarides", 45.5, 50, .08, 2.4, 338.0, -1.0, "Aqr", 66, "la comète de Halley"),
    DELTA_AQUARIIDS("Delta aquarides", 128.0, 25, .091, 3.2, 340.0, -16.0, "Aqr", 41, "la comète Machholz"),
    PERSEIDS("Perséides", 140.0, 100, .2, 2.2, 48.0, 58.0, "Per", 59, "la comète Swift-Tuttle"),
    DRACONIDS("Draconides", 195.4, 5, 0.0, 2.6, 262.0, 54.0, "Dra", 20, "la comète Giacobini-Zinner"),
    ORIONIDS("Orionides", 208.0, 20, .12, 2.5, 95.0, 16.0, "Ori", 66, "la comète de Halley"),
    SOUTHERN_TAURIDS("Taurides du Sud", 223.0, 7, 0.0, 2.3, 52.0, 15.0, "Tau", 27, "la comète Encke"),
    NORTHERN_TAURIDS("Taurides du Nord", 230.0, 5, 0.0, 2.3, 58.0, 22.0, "Tau", 29, "la comète Encke"),
    LEONIDS("Léonides", 235.27, 10, .39, 2.5, 152.0, 22.0, "Leo", 71, "la comète Tempel-Tuttle"),
    GEMINIDS("Géminides", 262.2, 150, .39, 2.6, 112.0, 33.0, "Gem", 35, "l'astéroïde Phaéton"),
    URSIDS("Ursides", 270.7, 10, .61, 2.8, 217.0, 76.0, "UMi", 33, "la comète Tuttle");

    /** Direction du radiant, J2000. */
    internal val radiant = floatArrayOf((cos(dec * RAD) * cos(ra * RAD)).toFloat(), (cos(dec * RAD) * sin(ra * RAD)).toFloat(), sin(dec * RAD).toFloat())
}

/** Ce que gêne la Lune, au meilleur moment. */
enum class MoonGlare { NONE, SLIGHT, STRONG }

/**
 * Un maximum et la nuit qui en est la plus proche. `best` : l'heure où l'on voit le plus de météores, null si le radiant ne monte pas
 * dans un ciel noir. `hourly` : combien par heure alors, à la campagne, en gros. `altitude`, `azimuth` : le radiant à cette heure.
 */
class ShowerPeak(val shower: Shower, val epochMillis: Long, val best: Long?, val hourly: Float, val moon: MoonGlare, val altitude: Float, val azimuth: Float)

/** Longitude du Soleil vue de la Terre, en degrés, dans l'écliptique J2000 qu'emploie l'IMO. */
internal fun solarLongitude(instant: Instant): Double {
    val time = instant.toTime()
    return rotationEqjEcl().rotate(geoVector(Body.Sun, time, Aberration.Corrected)).toSpherical().lon
}

/** Le premier passage du Soleil à cette longitude après `from`. */
internal fun whenSolarLongitude(degrees: Double, from: Instant): Instant {
    fun days(angle: Double) = angle * 365.2564 / 360
    var time = from.plusMillis((days((degrees - solarLongitude(from)).mod(360.0)) * DAY).toLong())
    repeat(5) { time = time.plusMillis((days((degrees - solarLongitude(time) + 540).mod(360.0) - 180) * DAY).toLong()) }
    return time
}

/** Les prochains maximums, dans l'ordre ; celui de cette nuit compte, même passé de quelques heures. */
fun nextShowers(place: Place, epochMillis: Long, count: Int = Shower.entries.size): List<ShowerPeak> =
    Shower.entries.map { it to whenSolarLongitude(it.peak, Instant.ofEpochMilli(epochMillis - DAY / 2)) }.sortedBy { it.second }.take(count).map { (shower, peak) ->
        val night = listOf(peak.minus(Duration.ofHours(12)), peak).map { night(it, place) }.minBy { abs(Duration.between(it.midnight, peak).toMillis()) }
        watch(shower, peak, night)
    }

/** La pluie dont le maximum tombe cette nuit ou à un jour près, si elle se voit : la plus fournie. */
fun showerOf(night: Night): ShowerPeak? = Shower.entries.mapNotNull { shower ->
    val peak = whenSolarLongitude(shower.peak, night.midnight.minus(Duration.ofHours(36)))
    if (Duration.between(night.midnight, peak).toHours() > 36) null else watch(shower, peak, night)
}.filter { it.hourly >= 3 }.maxByOrNull { it.hourly }

private fun watch(shower: Shower, peak: Instant, night: Night): ShowerPeak {
    var best: Long? = null
    var most = 0.0
    var dimmed = 1.0
    var altitude = 0f
    var azimuth = 0f
    // Toutes les dix minutes, de midi à midi solaires.
    for (i in -72..72) {
        val time = night.midnight.plus(Duration.ofMinutes(10L * i))
        val sky = Sky(time, night.place)
        val height = sky.altitude(shower.radiant, 0)
        if (height < 5 || sky.altitude(sky.directions, 0) > darkEnough(3f)) continue
        val lit = sky.illumination[SolarBody.MOON.ordinal]
        // Ordre de grandeur : la pleine lune haute dans le ciel efface deux magnitudes.
        val loss = 2 * lit * lit * (3 * sin(sky.altitude(sky.directions, SolarBody.MOON.ordinal) * RAD)).coerceIn(0.0, 1.0)
        val sun = abs((solarLongitude(time) - shower.peak + 540).mod(360.0) - 180)
        // Ce qu'un observateur voit du ZHR, formule de l'IMO, sous un ciel de campagne qui montre la magnitude 6.
        val whole = shower.rate * 10.0.pow(-shower.slope * sun) * sin(height * RAD) * shower.index.pow(6 - 6.5)
        val seen = whole * shower.index.pow(-loss)
        if (seen > most) {
            most = seen
            dimmed = seen / whole
            best = time.toEpochMilli()
            altitude = height
            azimuth = sky.azimuth(shower.radiant, 0)
        }
    }
    val moon = if (dimmed > .9) MoonGlare.NONE else if (dimmed > .6) MoonGlare.SLIGHT else MoonGlare.STRONG
    return ShowerPeak(shower, peak.toEpochMilli(), best, most.toFloat(), moon, altitude, azimuth)
}
