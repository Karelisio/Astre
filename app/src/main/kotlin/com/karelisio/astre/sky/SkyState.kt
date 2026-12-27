package com.karelisio.astre.sky

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.constellationAt
import com.karelisio.astre.astro.describeDirection
import com.karelisio.astre.astro.timeArc
import java.time.Instant
import java.util.function.LongSupplier
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Ce que l'on regarde, en clair. `constellation` : rang dans le catalogue. */
data class Aim(val direction: String, val height: String, val altitude: Int, val constellation: Int)

/**
 * Tout ce que partagent le dessin du ciel et l'écran posé dessus. À créer hors du fil principal : le premier calcul est long.
 *
 * Le temps affiché bouge par [seek] (le doigt), [travelTo] (un voyage animé) ou [speed] (la lecture accélérée) ; [advance] fait
 * avancer les trois. Toucher à l'un arrête les autres.
 */
@Stable
class SkyState(val assets: SkyAssets, place: Place, animate: Boolean = true, private val clock: LongSupplier = LongSupplier(System::currentTimeMillis)) {
    val view = Viewpoint()
    val pilot = Pilot(view, animate)

    /** Faux quand le téléphone demande de réduire les animations. */
    var animate by pilot::animate

    /** Lieu d'observation. */
    var place by mutableStateOf(place)
        private set

    /** Lieu d'où le ciel est dessiné : glisse vers [place] quand il change. */
    var shownPlace by mutableStateOf(place)
        private set
    private var departure = place
    private var journey = 1f

    /** Décalage du temps affiché par rapport à maintenant, en millisecondes. */
    var shift by mutableLongStateOf(0L)
        private set

    /** Vitesse du temps : 1 en temps réel. */
    var speed by mutableIntStateOf(1)
        private set

    // Ressort à amortissement critique vers `goal`, en millisecondes de décalage.
    private var goal = 0L
    private var gap = 0.0
    private var gapSpeed = 0.0
    private var pull = 0.0

    /** Pendant un voyage de plusieurs jours, la lumière reste celle du départ : jours et nuits clignoteraient. */
    private var steadyLight: Float? = null

    val now get() = clock.asLong

    /** Instant affiché. */
    val epochMillis get() = now + shift

    /** Minute affichée, depuis 1970 : pour les textes, qui n'ont pas à suivre chaque image. */
    var minute by mutableLongStateOf(epochMillis.floorDiv(60_000L))
        private set

    var ephemeris by mutableStateOf(Ephemeris(Instant.ofEpochMilli(epochMillis), place, assets.atmosphere))
        private set

    /** La nuit à montrer sur l'arc du temps ; ne change pas tant que [holding]. */
    var arc by mutableStateOf(timeArc(epochMillis, place))
        private set
    var holding by mutableStateOf(false)

    /** Horloge des images : la lire dans la phase de dessin suffit à redessiner. */
    var frameNanos by mutableLongStateOf(0L)
        private set
    var aim by mutableStateOf(describeAim())
        private set

    /** Amène le temps affiché sur un instant, au rythme du doigt. */
    fun seek(epochMillis: Long) = pullTo(epochMillis - now, 26.0)

    /** Voyage continu jusqu'à un instant, en une seconde et demie au plus, même à des années de là. */
    fun travelTo(epochMillis: Long) = travel(epochMillis - now)

    fun returnToNow() = travel(0)

    private fun travel(goal: Long) {
        // Plus c'est loin, plus le ressort est raide : il reste moins d'une seconde d'écart à l'arrivée.
        pullTo(goal, ln(abs(shift - goal) / 1000.0 + 20) + 4)
        if (abs(gap) > 2 * DAY) steadyLight = ephemeris.sunAltitude
    }

    private fun pullTo(goal: Long, pull: Double) {
        speed = 1
        steadyLight = null
        this.goal = goal
        this.pull = pull
        gap = (shift - goal).toDouble()
        if (!animate) arrive()
        minute = epochMillis.floorDiv(60_000L)
    }

    private fun arrive() {
        gap = 0.0
        gapSpeed = 0.0
        shift = goal
    }

    /** Lecture accélérée : `speed` secondes de ciel par seconde ; 1 rend la main au temps réel, là où on est. */
    fun play(speed: Int) {
        gap = 0.0
        gapSpeed = 0.0
        steadyLight = null
        this.speed = speed
    }

    fun moveTo(place: Place) {
        if (place == this.place) return
        this.place = place
        departure = shownPlace
        journey = if (animate) 0f else 1f
        if (!animate) shownPlace = place
    }

    /** Tient l'éphéméride et l'arc à jour tant qu'on l'attend. Un calcul commencé est toujours livré, même si le temps file entre-temps. */
    suspend fun refresh() {
        while (true) {
            val shift = shift
            val seen = shownPlace
            val place = place
            val holding = holding
            val instant = epochMillis
            val light = steadyLight
            val previous = arc
            withContext(Dispatchers.Default) {
                val sky = Ephemeris(Instant.ofEpochMilli(instant), seen, assets.atmosphere, light)
                sky to if (holding || previous.holds(instant, place)) previous else timeArc(instant, place)
            }.let { (sky, night) ->
                ephemeris = sky
                // Un arc demandé pour le même soir n'a pas à être redessiné.
                if (night.start != arc.start || night.night.place != arc.night.place) arc = night
            }
            // Au plus un calcul par image ; sinon toutes les 5 secondes, le temps que les planètes bougent.
            delay(16)
            withTimeoutOrNull(5000) {
                snapshotFlow { this@SkyState.shift != shift || shownPlace != seen || this@SkyState.place != place || this@SkyState.holding != holding }.first { it }
            }
        }
    }

    /** Avance d'une image. `phone` : voir [Compass.orientation]. */
    fun advance(nanos: Long, phone: FloatArray?) {
        val seconds = elapsed(nanos)
        pilot.advance(seconds, phone)
        if (speed > 1) {
            shift += ((speed - 1) * 1000.0 * seconds).toLong()
        } else if (gap != 0.0) {
            // Intégré exactement, comme le retour vers le téléphone de Pilot.
            val push = (gapSpeed + pull * gap) * seconds
            val decay = exp(-pull * seconds)
            gapSpeed = (gapSpeed - pull * push) * decay
            gap = (gap + push) * decay
            if (abs(gap) < DAY) steadyLight = null
            if (abs(gap) < 500 && abs(gapSpeed) < 5000) arrive() else shift = goal + gap.toLong()
        }
        if (journey < 1) {
            journey = (journey + seconds / 1.2f).coerceAtMost(1f)
            val t = journey * journey * (3 - 2 * journey)
            // Par le plus court chemin autour de la Terre.
            val east = (place.longitude - departure.longitude + 540).mod(360.0) - 180
            shownPlace = if (journey == 1f) place
            else Place(departure.latitude + (place.latitude - departure.latitude) * t, departure.longitude + east * t)
        }
        minute = epochMillis.floorDiv(60_000L)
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

    private companion object {
        const val DAY = 86_400_000.0
    }
}
