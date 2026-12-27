package com.karelisio.astre.sky

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.Density
import com.karelisio.astre.astro.Catalog
import com.karelisio.astre.astro.Clouds
import com.karelisio.astre.astro.Course
import com.karelisio.astre.astro.IssPass
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.Place
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import com.karelisio.astre.astro.TimeArc
import com.karelisio.astre.astro.constellationAt
import com.karelisio.astre.astro.course
import com.karelisio.astre.astro.describeDirection
import com.karelisio.astre.astro.issCourse
import com.karelisio.astre.astro.passes
import com.karelisio.astre.astro.timeArc
import com.karelisio.astre.astro.vectors
import com.karelisio.astre.data.Received
import java.time.Instant
import java.util.function.LongSupplier
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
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

    /** La vue caméra. */
    val immersion = Immersion(view)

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

    /** Vrai quand le ciel affiché n'est pas celui de maintenant. Pour les textes : [shift] change à chaque image pendant un voyage. */
    val shifted by derivedStateOf { shift != 0L }

    /** Vitesse du temps : 1 en temps réel. */
    var speed by mutableIntStateOf(1)
        private set

    private var goal = 0L
    private val time = Glide()

    // Ce qui tourne pendant un voyage, chacun à sa période.
    private val vault = Cycle(Cycle.SIDEREAL_DAY)
    private val clockHand = Cycle(Cycle.DAY)
    private val season = Cycle(Cycle.YEAR)
    private var trip = 0L // longueur du voyage

    /** Vitesse de la voûte, en radians par seconde : elle file d'autant. */
    val spin get() = ((if (time.moving) time.speed + vault.speed else (speed - 1) * 1000.0) / Cycle.SIDEREAL_DAY * 2 * PI).toFloat()

    /** Poids de la Lune et des planètes, et de l'ISS : pendant un voyage où ils feraient trop de tours, ils s'effacent. */
    var wander by mutableFloatStateOf(1f)
        private set
    var orbiting = 1f
        private set

    /** Fait glisser l'un de ces poids vers ce que demande le voyage : relancé, dévié ou interrompu, il n'y a jamais d'éclair. */
    private fun settle(weight: Float, limit: Double, seconds: Float): Float {
        val away = time.moving && (abs(trip) > limit && time.progress < .7f || abs(time.speed) > limit)
        return (weight + (if (away) -seconds else seconds) / .35f).coerceIn(0f, 1f)
    }

    val now get() = clock.asLong

    /** Instant affiché. */
    val epochMillis get() = now + shift

    /** Instant dont le ciel a l'orientation, et heure à lire sur l'horloge : ceux de [epochMillis], sauf au milieu d'un long voyage. */
    val skyMillis get() = epochMillis + vault.lag.toLong()
    val clockMillis get() = epochMillis + clockHand.lag.toLong()

    /** Minute affichée, depuis 1970 : pour les textes, qui n'ont pas à suivre chaque image. */
    var minute by mutableLongStateOf(epochMillis.floorDiv(60_000L))
        private set

    var ephemeris by mutableStateOf(Ephemeris(Instant.ofEpochMilli(epochMillis), place, assets.atmosphere))
        private set

    /** La nuit à montrer sur l'arc du temps ; ne change pas tant que [holding]. */
    var arc by mutableStateOf(timeArc(epochMillis, place))
        private set
    var holding by mutableStateOf(false)

    /** Orbite de l'ISS, null tant qu'elle n'a jamais été reçue. */
    var orbit by mutableStateOf<Orbit?>(null)

    /** Prévision des nuages du lieu, null si l'on n'en a pas. */
    var clouds by mutableStateOf<Received<Clouds>?>(null)

    /** Passages de l'ISS du jour et de la nuit de [arc], visibles ou non. */
    var passes by mutableStateOf<List<IssPass>>(emptyList())
        private set

    private var passesOf: TimeArc? = null
    private var passesFrom: Orbit? = null

    /** Minute pour laquelle le trajet de l'ISS a été cherché. */
    @Volatile
    private var issAsked = 0L

    /** Le passage à tracer dans le ciel : en cours, visible d'ici une demi-heure, ou choisi. À lire dans la phase de dessin. */
    var pass: IssPass? = null
        private set

    /** Part des étoiles allumées, de 0 à 1 : voir [SkyMesh.peopled]. */
    var peopled = 1f
        private set

    /** Au lancement, le ciel se peuple à partir de la première image. */
    fun rise() {
        if (animate) peopled = 0f
    }

    /** Peintre de l'écran, préparé avec le reste, hors du fil principal : sa création coûterait plusieurs images. */
    private var prepared: SkyPainter? = null

    fun prepare(density: Density, red: Boolean) {
        prepared = SkyPainter(assets, density, red, animate)
    }

    internal fun painter(density: Density, red: Boolean) = prepared?.takeIf { it.fits(density, red, animate) } ?: SkyPainter(assets, density, red, animate).also { prepared = it }

    /** Horloge des images : la lire dans la phase de dessin suffit à redessiner. */
    var frameNanos by mutableLongStateOf(0L)
        private set
    var aim by mutableStateOf(describeAim())
        private set

    /** Astre choisi : sa fiche est ouverte, ou l'on est guidé vers lui. */
    var selection by mutableStateOf<Target?>(null)
        private set
    var guiding by mutableStateOf(false)
        private set

    /** Par où aller vers l'astre choisi. À jour à chaque image, à lire dans la phase de dessin. */
    val bearing = Bearing()

    /** Trajet de l'astre choisi cette nuit ; celui d'un autre astre tant que le calcul n'est pas fini. */
    var course by mutableStateOf<Course?>(null)
        private set

    /** Pendant le guidage, vrai quand l'astre est dans le viseur. */
    var locked by mutableStateOf(false)
        private set

    /** [bearing] en clair, à lire et, par grands paliers, à annoncer. */
    var way by mutableStateOf("")
        private set
    var spokenWay by mutableStateOf("")
        private set

    /** Hauteur de l'écran où garder l'astre choisi, en part de la hauteur : au-dessus de sa fiche. */
    var holdAt = .5f

    /** Champ à retrouver avant un long vol : trop zoomé, le ciel défilerait sans rien montrer. */
    private var wantedField = Float.NaN

    /** Direction de l'astre choisi, dans le repère de l'observateur ; à jour à chaque image. */
    internal val direction = FloatArray(3)

    fun select(target: Target?) {
        selection = target
        guiding = false
        locked = false
        chase()
    }

    /** Guide vers l'astre choisi : par une flèche si le téléphone tient la vue, sinon en y volant. */
    fun guide() {
        guiding = true
        chase()
        point()
        describeWay()
    }

    /** Referme le guidage et revient à la fiche. */
    fun stopGuiding() {
        guiding = false
        locked = false
        chase()
    }

    private fun chase() {
        // Sans orbite récente, l'ISS n'est nulle part.
        pilot.chasing = selection != null && !pilot.following && (selection != Target.Iss || ephemeris.sky.iss.known)
        wantedField = Float.NaN
        if (!pilot.chasing) return
        point()
        val target = selection
        if (target is Target.Figure) wantedField = assets.catalog.fieldOf(target.index)
        else if (view.field < WIDE_ENOUGH && bearing.distance > view.field / 2) wantedField = WIDE_ENOUGH
        if (!animate) hold(0f)
    }

    /** Met [bearing] à jour. */
    private fun point() {
        val target = selection ?: return
        val sky = ephemeris.sky
        sky.orient(skyMillis, shownPlace)
        val m = sky.matrix
        val v = target.vectors(assets.catalog, sky)
        val i = 3 * target.index
        for (row in 0 until 3) direction[row] = m[3 * row] * v[i] + m[3 * row + 1] * v[i + 1] + m[3 * row + 2] * v[i + 2]
        // En attendant l'ISS, on regarde là où elle va s'allumer.
        val start = if (target == Target.Iss) course?.pass?.sight?.start else null
        if (start != null && epochMillis < start.epochMillis) {
            val flat = cos(start.altitude / DEGREES)
            direction[0] = flat * sin(start.azimuth / DEGREES)
            direction[1] = flat * cos(start.azimuth / DEGREES)
            direction[2] = sin(start.altitude / DEGREES)
        }
        bearing.aim(view.axes, direction[0], direction[1], direction[2])
    }

    private fun hold(seconds: Float) {
        if (!wantedField.isNaN()) {
            view.field += (wantedField - view.field) * if (animate) 1 - exp(-5 * seconds) else 1f
            if (abs(view.field - wantedField) < .3f) wantedField = Float.NaN
        }
        pilot.chase(
            atan2(direction[0], direction[1]) * DEGREES, asin(direction[2].coerceIn(-1f, 1f)) * DEGREES,
            view.height * if (guiding) .5f else if (selection is Target.Figure) .72f * holdAt else holdAt, seconds,
        )
    }

    private fun describeWay() {
        way = bearing.words()
        spokenWay = bearing.words(coarse = true)
    }

    /** Amène le temps affiché sur un instant, au rythme du doigt. */
    fun seek(epochMillis: Long) = travel(epochMillis - now, FINGER)

    /** Voyage continu jusqu'à un instant : le ciel tourne d'un tour et quart au plus, même à des années de là. */
    fun travelTo(epochMillis: Long) = travel(epochMillis - now)

    /** Ouvre la fiche d'un astre et emmène le ciel à cette heure-là. */
    fun visit(target: Target?, epochMillis: Long) {
        select(target)
        val wait = epochMillis - now
        // Ce qui a lieu en ce moment, ou un passage de l'ISS imminent, se regarde en direct.
        if (abs(wait) < 2 * MINUTE || target == Target.Iss && wait in -7 * MINUTE..30 * MINUTE) returnToNow() else travelTo(epochMillis)
        chase()
    }

    /** Voyage jusqu'à un moment de l'astre choisi (null : maintenant), que la vue garde devant elle si le téléphone ne la tient pas. */
    fun travelToMoment(epochMillis: Long?) {
        if (epochMillis == null) returnToNow() else travelTo(epochMillis)
        chase()
    }

    fun returnToNow() = travel(0)

    /** `seconds` : durée, allongée si la voûte devait bondir ; NaN pour la mesurer au chemin que l'on verra, de `most` tours au plus. */
    private fun travel(goal: Long, seconds: Float = Float.NaN, most: Double = MOST) {
        speed = 1
        this.goal = goal
        val far = (goal - shift).toDouble()
        trip = goal - shift
        val turns = abs(shortened(far - vault.lag, Cycle.SIDEREAL_DAY, most)) / Cycle.SIDEREAL_DAY
        val length = if (seconds.isNaN()) 1.2f + 2 * (turns / 1.25).pow(.6).toFloat() else max(seconds, 1.2f * turns.toFloat())
        time.stop(shift.toDouble(), keep = true)
        time.aim(goal.toDouble(), length)
        vault.aim(far, length, most)
        clockHand.aim(far, length, most)
        season.aim(far, length, most)
        if (!animate) arrive()
        minute = epochMillis.floorDiv(60_000L)
    }

    private fun arrive() {
        time.stop(goal.toDouble())
        vault.stop()
        clockHand.stop()
        season.stop()
        trip = 0
        // À moins d'une seconde du présent, c'est le présent.
        shift = if (abs(goal) < 1000) 0 else goal
    }

    /** Lecture accélérée : `speed` secondes de ciel par seconde ; 1 rend la main au temps réel, là où on est. */
    fun play(speed: Int) {
        // En plein voyage, le ciel freine d'abord là où son élan le porte : au plus près de l'heure atteinte, mais sans faire tourner la voûte.
        if (time.moving) travel(shift + (time.speed * BRAKE / 2 + shortened(vault.lag + vault.speed * BRAKE / 2, Cycle.SIDEREAL_DAY, .5)).toLong(), BRAKE, .5)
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
            val light = instant + season.lag.toLong()
            val turned = instant + vault.lag.toLong()
            val wander = wander
            val previous = arc
            // En voyage, l'arc est tout de suite celui de l'arrivée : un seul fondu, même à travers des mois.
            val shown = if (time.moving) now + goal else instant
            val orbit = orbit
            withContext(Dispatchers.Default) {
                val sky = Ephemeris(Instant.ofEpochMilli(light), seen, assets.atmosphere, orbit, turned, wander)
                sky to if (holding || previous.holds(shown, place)) previous else timeArc(shown, place)
            }.let { (sky, night) ->
                ephemeris = sky
                // Un arc demandé pour le même soir n'a pas à être redessiné.
                if (night.start != arc.start || night.night.place != arc.night.place) arc = night
            }
            val night = arc
            if (night !== passesOf || orbit !== passesFrom) {
                passes = withContext(Dispatchers.Default) { orbit?.passes(place, night.start - DAY.toLong())?.takeWhile { it.rise.epochMillis < night.end }?.toList().orEmpty() }
                passesOf = night
                passesFrom = orbit
            }
            // Au plus un calcul par image ; sinon toutes les 5 secondes, le temps que les planètes bougent.
            delay(16)
            withTimeoutOrNull(5000) {
                snapshotFlow { this@SkyState.shift != shift || shownPlace != seen || this@SkyState.place != place || this@SkyState.holding != holding || this@SkyState.orbit !== orbit || this@SkyState.wander != wander }.first { it }
            }
        }
    }

    /** Tient [course] à jour tant qu'on l'attend. */
    suspend fun refreshCourse() = snapshotFlow {
        // Le jour du Soleil dépend de l'heure ; la nuit des autres, de l'arc seulement.
        when (val target = selection) {
            null -> null
            // Un passage chasse l'autre : à refaire dès que celui du trajet est fini, ou que le temps recule.
            Target.Iss -> {
                val held = course?.takeIf { it.target == target && minute * MINUTE in issAsked..maxOf(it.end, issAsked + 30 * MINUTE) }
                listOf(target, place, orbit, held?.start ?: minute)
            }
            else -> listOf(target, arc, if (target == Target.Body(SolarBody.SUN)) minute / 30 else 0)
        }
    }.collectLatest { key ->
        val target = key?.first() as Target? ?: return@collectLatest
        val arc = arc
        course = withContext(Dispatchers.Default) {
            if (target == Target.Iss) issCourse(orbit, place, epochMillis).also { issAsked = minute * MINUTE } else course(target, assets.catalog, arc, epochMillis)
        }
    }

    /** Avance d'une image. `phone` : voir [Compass.orientation]. */
    fun advance(nanos: Long, phone: FloatArray?) {
        val seconds = elapsed(nanos)
        immersion.advance(seconds, animate)
        peopled = (peopled + seconds / RISING).coerceAtMost(1f)
        pilot.advance(seconds, phone)
        if (time.moving) {
            time.advance(seconds)
            vault.advance(seconds)
            clockHand.advance(seconds)
            season.advance(seconds)
            if (time.moving) shift = time.value.toLong() else arrive()
        } else if (speed > 1) shift += ((speed - 1) * 1000.0 * seconds).toLong()
        wander = settle(wander, 20 * DAY, seconds)
        orbiting = settle(orbiting, 3.0 * 60 * MINUTE, seconds)
        if (journey < 1) {
            journey = (journey + seconds / 1.2f).coerceAtMost(1f)
            val t = journey * journey * (3 - 2 * journey)
            // Par le plus court chemin autour de la Terre.
            val east = (place.longitude - departure.longitude + 540).mod(360.0) - 180
            shownPlace = if (journey == 1f) place
            else Place(departure.latitude + (place.latitude - departure.latitude) * t, departure.longitude + east * t)
        }
        if (selection != null) {
            point()
            // Un astre errant qui file trop vite pour être suivi : on l'attend à l'arrivée.
            if (wander < .5f && (selection is Target.Body || selection == Target.Iss)) {
                if (pilot.chasing) pilot.chasing = true
            } else if (pilot.chasing) {
                hold(seconds)
                point()
            }
            if (guiding) locked = bearing.distance < lockAngle(view.field, locked)
        }
        minute = epochMillis.floorDiv(60_000L)
        pass = passToShow(epochMillis)
        frameNanos = nanos
    }

    private fun passToShow(time: Long): IssPass? {
        val passes = passes
        for (i in passes.indices) {
            val it = passes[i]
            if (time < it.set.epochMillis + MINUTE && time > it.rise.epochMillis - if (it.sight == null) MINUTE else 30 * MINUTE) return it
        }
        return if (selection == Target.Iss) course?.pass else null
    }

    /** Secondes depuis l'image précédente ; bornées, pour ne pas sauter au retour dans l'appli. */
    fun elapsed(nanos: Long) = ((nanos - frameNanos) / 1e9f).coerceIn(0f, .1f)

    fun updateAim() {
        aim = describeAim()
        if (guiding) describeWay()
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

    /** Champ qui montre toute une constellation au-dessus de sa fiche. */
    private fun Catalog.fieldOf(constellation: Int): Float {
        var least = 1f
        for (line in constellations[constellation].lines) for (star in line) {
            var along = 0f
            for (k in 0 until 3) along += directions[3 * star + k] * centers[3 * constellation + k]
            least = min(least, along)
        }
        return (acos(least) * DEGREES * 5).coerceIn(40f, 100f)
    }

    private companion object {
        const val MINUTE = 60_000L
        const val DAY = 86_400_000.0
        const val WIDE_ENOUGH = 60f

        /** Temps que met le ciel à se peupler, en secondes. */
        const val RISING = 1.9f

        /** Retard du ciel sur le doigt, en secondes. */
        const val FINGER = .14f

        /** Temps que met un voyage à s'arrêter quand la lecture le coupe, en secondes. */
        const val BRAKE = .5f
    }
}
