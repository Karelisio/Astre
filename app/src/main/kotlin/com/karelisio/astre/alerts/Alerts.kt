package com.karelisio.astre.alerts

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.karelisio.astre.astro.IssPass
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.PassSight
import com.karelisio.astre.astro.passes
import com.karelisio.astre.data.Online
import com.karelisio.astre.data.Settings
import com.karelisio.astre.data.SettingsStore
import com.karelisio.astre.widget.refreshWidgets
import java.time.Duration
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE

/** L'alerte sonne dix minutes avant que l'ISS n'apparaisse. */
internal const val LEAD = 10 * MINUTE

/** Une orbite rafraîchie déplace un passage de quelques secondes ; deux passages sont séparés d'une heure et demie. */
private const val SAME = 20 * MINUTE

enum class Verdict { SEND, CLOUDY, OVER }

/** Faut-il annoncer ce passage ? `cover` : nuages prévus, null si on n'en sait rien. */
fun verdict(sight: PassSight, cover: Int?, limit: Int, now: Long): Verdict = when {
    now >= sight.end.epochMillis -> Verdict.OVER
    cover != null && cover > limit -> Verdict.CLOUDY
    else -> Verdict.SEND
}

private fun isHandled(sight: PassSight, handled: Long) = abs(sight.start.epochMillis - handled) < SAME

/** Le prochain passage à annoncer. */
fun Orbit.nextAlert(settings: Settings, now: Long): IssPass? {
    val place = settings.spot?.place ?: return null
    return passes(place, now).firstOrNull { it.sight != null && it.sight.end.epochMillis > now && !isHandled(it.sight, settings.handled) }
}

/**
 * Les alertes de passage de l'ISS : une seule alarme à la fois, pour le prochain passage. [plan] la pose ou l'enlève, [ring] décide
 * quand elle sonne.
 */
class Alerts(private val context: Context, private val online: Online = Online(context), private val clock: () -> Long = System::currentTimeMillis) {
    private val store = SettingsStore(context)

    /** À appeler quand change ce qui compte : lieu, réglage, orbite, heure du téléphone, redémarrage. */
    suspend fun plan() {
        val settings = store.settings.first()
        val alarms = context.getSystemService(AlarmManager::class.java)
        val work = WorkManager.getInstance(context)
        if (!settings.alerts) {
            alarms.cancel(alarm())
            work.cancelUniqueWork(REFRESH)
            return
        }
        // KEEP : ne repousse pas le travail déjà prévu.
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(Duration.ofHours(12)).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        work.enqueueUniquePeriodicWork(REFRESH, ExistingPeriodicWorkPolicy.KEEP, request.build())
        val now = clock()
        val pass = withContext(Dispatchers.Default) { online.lastOrbit()?.nextAlert(settings, now) }
        if (pass?.sight == null) return alarms.cancel(alarm())
        val time = maxOf(pass.sight.start.epochMillis - LEAD, now + 1000)
        try {
            if (alarms.canScheduleExactAlarms()) return alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, alarm())
        } catch (_: SecurityException) {
            // Autorisation retirée entre-temps.
        }
        // Le système peut la retarder d'un quart d'heure : un peu d'avance.
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, maxOf(time - 10 * MINUTE, now + 1000), alarm())
    }

    /** L'alarme sonne : annonce le passage si le ciel s'y prête, puis pose la suivante. */
    suspend fun ring() {
        val settings = store.settings.first()
        val now = clock()
        val pass = if (settings.alerts) withContext(Dispatchers.Default) { online.lastOrbit()?.nextAlert(settings, now) } else null
        val sight = pass?.sight
        // Une orbite plus récente a pu écarter le passage prévu.
        if (sight != null && sight.start.epochMillis - now < 2 * LEAD + 5 * MINUTE) {
            val spot = settings.spot!!
            // À part : une recherche d'adresse bloquée ne s'annule pas, et une alarme n'a que dix secondes.
            val asking = CoroutineScope(Dispatchers.IO).async { online.clouds(spot.place, now, timeout = 1800) }
            val forecast = withTimeoutOrNull(4000) { asking.await() } ?: online.lastClouds(spot.place)
            val cover = forecast?.takeIf { now - it.epochMillis < 12 * HOUR }?.value?.at(sight.top.epochMillis)
            val decision = verdict(sight, cover, settings.cloudLimit, clock())
            // Réservé d'abord : mieux vaut une alerte perdue qu'une alerte en double, si une autre alarme a sonné pendant l'attente.
            if (store.claim(sight.start.epochMillis, SAME) && decision == Verdict.SEND) announce(context, pass, sight, cover, spot.name)
        }
        plan()
    }

    private fun alarm() = PendingIntent.getBroadcast(
        context, 0, Intent(context, AlertReceiver::class.java).setAction(RING), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        internal const val RING = "com.karelisio.astre.PASSAGE"
        internal const val REFRESH = "orbite"
    }
}

/** L'alarme d'un passage, et tout ce qui fait perdre ou fausse les alarmes : redémarrage, mise à jour, changement d'heure. */
class AlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val alerts = Alerts(context.applicationContext)
                if (intent.action == Alerts.RING) alerts.ring()
                else {
                    alerts.plan()
                    refreshWidgets(context.applicationContext)
                }
            } catch (e: Exception) {
                Log.w("Astre", "Alerte manquée", e)
            } finally {
                pending.finish()
            }
        }
    }
}

/** Deux fois par jour avec du réseau pour les alertes, toutes les heures pour le widget : une orbite fraîche, les nuages, l'alarme recalée. */
class RefreshWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val online = Online(applicationContext)
        val now = System.currentTimeMillis()
        online.orbit(now)
        SettingsStore(applicationContext).settings.first().spot?.let { online.clouds(it.place, now) }
        Alerts(applicationContext, online).plan()
        refreshWidgets(applicationContext)
        // Un échec se rattrape au tour suivant : CelesTrak refuse d'être pressé.
        return Result.success()
    }
}
