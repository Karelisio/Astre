package com.karelisio.astre.data

import android.content.Context
import com.karelisio.astre.astro.Clouds
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.Place
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

private const val HOUR = 3_600_000L
private const val ISS_URL = "https://celestrak.org/NORAD/elements/gp.php?CATNR=25544&FORMAT=JSON"

/** Ce que l'appli reçoit du réseau, gardé dans `folder` pour servir hors ligne. `get` : voir [download]. */
class Online(folder: File, get: (String, Int) -> String) {
    constructor(context: Context) : this(context.filesDir, { url, timeout -> fetch(url, timeout) })

    // CelesTrak demande de ne pas revenir avant deux heures : ses orbites ne changent pas plus vite.
    private val orbits = Source(File(folder, "iss"), 2 * HOUR, get, ::parseOrbit)
    private val skies = Source(File(folder, "nuages"), HOUR, get, ::parseClouds)

    suspend fun lastOrbit(): Orbit? = orbits.last(ISS_URL)?.value
    suspend fun orbit(now: Long): Orbit? = orbits.fresh(ISS_URL, now)?.value

    suspend fun lastClouds(place: Place): Received<Clouds>? = skies.last(cloudsUrl(place))
    suspend fun clouds(place: Place, now: Long, timeout: Int = 10_000): Received<Clouds>? = skies.fresh(cloudsUrl(place), now, timeout)
}

/** Le lieu part arrondi à 0,1°, une dizaine de kilomètres : assez pour les nuages, pas pour une adresse. */
internal fun cloudsUrl(place: Place) = "https://api.open-meteo.com/v1/forecast?latitude=%.1f&longitude=%.1f&hourly=cloud_cover&timeformat=unixtime&timezone=GMT&forecast_days=10"
    .format(Locale.ROOT, place.latitude, place.longitude)

/** L'orbite de l'ISS au format OMM de CelesTrak. Lève une exception si le moindre champ manque ou n'a pas de sens. */
internal fun parseOrbit(json: String): Orbit {
    val omm = JSONArray(json).getJSONObject(0)
    require(omm.getInt("NORAD_CAT_ID") == 25544)
    fun number(name: String, range: ClosedRange<Double>) = omm.getDouble(name).also { require(it in range) { name } }
    return Orbit(
        LocalDateTime.parse(omm.getString("EPOCH")).toInstant(ZoneOffset.UTC), number("MEAN_MOTION", 14.0..17.0), number("ECCENTRICITY", 0.0..0.1), number("INCLINATION", 50.0..53.0),
        number("RA_OF_ASC_NODE", 0.0..360.0), number("ARG_OF_PERICENTER", 0.0..360.0), number("MEAN_ANOMALY", 0.0..360.0), number("BSTAR", -0.1..0.1),
    )
}

/** La prévision d'Open-Meteo. Lève une exception si elle est incomplète. */
internal fun parseClouds(json: String): Clouds {
    val hourly = JSONObject(json).getJSONObject("hourly")
    val times = hourly.getJSONArray("time")
    val covers = hourly.getJSONArray("cloud_cover")
    require(times.length() == covers.length() && times.length() > 0)
    val clouds = LongArray(times.length()) { times.getLong(it) * 1000 }
    require((1 until clouds.size).all { clouds[it] > clouds[it - 1] })
    return Clouds(clouds, IntArray(covers.length()) { i -> if (covers.isNull(i)) -1 else covers.getInt(i).also { require(it in 0..100) } })
}
