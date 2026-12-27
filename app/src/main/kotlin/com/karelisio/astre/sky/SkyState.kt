package com.karelisio.astre.sky

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.constellationAt
import com.karelisio.astre.astro.describeDirection
import java.time.Instant
import java.util.function.LongSupplier
import kotlin.math.roundToInt

/** Ce que l'on regarde, en clair. `constellation` : rang dans le catalogue. */
data class Aim(val direction: String, val height: String, val altitude: Int, val constellation: Int)

/** Tout ce que partagent le dessin du ciel et l'écran posé dessus. À créer hors du fil principal : le premier calcul est long. */
@Stable
class SkyState(val assets: SkyAssets, val place: Place, val animate: Boolean = true, private val clock: LongSupplier = LongSupplier(System::currentTimeMillis)) {
    val view = Viewpoint()
    val pilot = Pilot(view, animate)

    /** Décalage du temps affiché par rapport à maintenant, en millisecondes. */
    var shift by mutableLongStateOf(0L)

    /** Instant affiché. */
    val epochMillis get() = clock.asLong + shift

    var ephemeris by mutableStateOf(computeEphemeris())

    /** Horloge des images : la lire dans la phase de dessin suffit à redessiner. */
    var frameNanos by mutableLongStateOf(0L)
        private set
    var aim by mutableStateOf(describeAim())
        private set

    /** Quelques millisecondes : hors du fil principal. */
    fun computeEphemeris() = Ephemeris(Instant.ofEpochMilli(epochMillis), place, assets.atmosphere)

    /** Avance d'une image. `phone` : voir [Compass.orientation]. */
    fun advance(nanos: Long, phone: FloatArray?) {
        pilot.advance(elapsed(nanos), phone)
        frameNanos = nanos
    }

    /** Secondes depuis l'image précédente ; bornées, pour ne pas sauter au retour dans l'appli. */
    fun elapsed(nanos: Long) = ((nanos - frameNanos) / 1e9f).coerceIn(0f, .1f)

    fun updateAim() {
        aim = describeAim()
    }

    private fun describeAim(): Aim {
        val altitude = view.altitude
        // Sous l'horizon, le côté où l'on regarde reste utile.
        val words = if (altitude < 0) listOf(describeDirection(view.azimuth, 0f).substringBefore(","), "sous l'horizon")
        else describeDirection(view.azimuth, altitude).split(", ")
        val m = ephemeris.sky.matrix
        val (east, north, up) = view.axes.copyOfRange(6, 9)
        val symbol = constellationAt(m[0] * east + m[3] * north + m[6] * up, m[1] * east + m[4] * north + m[7] * up, m[2] * east + m[5] * north + m[8] * up)
        return Aim(
            words[0].replaceFirstChar(Char::uppercase), words.getOrElse(1) { "" }, altitude.roundToInt(),
            assets.catalog.constellations.indexOfFirst { it.symbol == symbol },
        )
    }
}
