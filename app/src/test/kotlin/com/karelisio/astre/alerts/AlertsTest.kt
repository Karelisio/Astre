package com.karelisio.astre.alerts

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.karelisio.astre.astro.Grenoble
import com.karelisio.astre.astro.Orbit2024
import com.karelisio.astre.astro.nextSight
import com.karelisio.astre.data.Online
import com.karelisio.astre.data.SettingsStore
import com.karelisio.astre.data.Spot
import com.karelisio.astre.data.fetch
import com.karelisio.astre.data.store
import java.io.File
import java.io.IOException
import java.net.UnknownHostException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE

@RunWith(RobolectricTestRunner::class)
class AlertsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val store = SettingsStore(context)
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = shadowOf(context.getSystemService(NotificationManager::class.java))
    private val pass = Orbit2024.nextSight(Grenoble, Instant.parse("2024-05-14T19:00:00Z").toEpochMilli())!!
    private val sight = pass.sight!!
    private var now = sight.start.epochMillis - 3 * HOUR

    /** Nuages prévus partout, ou null : le serveur ne répond pas. */
    private var cover: Int? = 10
    private val online by lazy { Online(folder.root) { url, _ -> if ("celestrak" in url) omm() else cover?.let(::forecast) ?: throw IOException() } }
    private val alerts by lazy { Alerts(context, online) { now } }

    /** L'orbite des tests, au format de CelesTrak. */
    private fun omm(): String {
        // « 2 25544 inclinaison nœud excentricité périgée anomalie mouvement »
        val fields = File("src/test/resources/iss_passes.csv").readLines()[2].removePrefix("# ").split(' ').filter { it.isNotEmpty() }
        val json = JSONArray(File("src/test/resources/iss.json").readText())
        json.getJSONObject(0).apply {
            put("EPOCH", Orbit2024.epoch.toString().removeSuffix("Z")).put("BSTAR", .27310e-3)
            put("INCLINATION", fields[2].toDouble()).put("RA_OF_ASC_NODE", fields[3].toDouble()).put("ECCENTRICITY", "0.${fields[4]}".toDouble())
            put("ARG_OF_PERICENTER", fields[5].toDouble()).put("MEAN_ANOMALY", fields[6].toDouble()).put("MEAN_MOTION", fields[7].take(11).toDouble())
        }
        return json.toString()
    }

    private fun forecast(cover: Int): String {
        val first = sight.start.epochMillis / HOUR * 3600 - 10 * 3600
        return """{"hourly":{"time":${List(240) { first + 3600 * it }},"cloud_cover":${List(240) { cover }}}}"""
    }

    @Before
    fun prepare() = runBlocking<Unit> {
        fetch = { _, _ -> throw UnknownHostException() }
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        store.setSpot(Spot("Grenoble", Grenoble, false))
        store.setAlerts(true)
        store.setCloudLimit(40)
        online.orbit(now)
        Unit
    }

    /** Les réglages vivent autant que le processus : les autres tests les attendent vides. */
    @After
    fun forget() = runBlocking<Unit> { context.store.edit { it.clear() } }

    private fun alarm() = shadowOf(alarms).scheduledAlarms.singleOrNull()?.triggerAtMs
    private fun works() = WorkManager.getInstance(context).getWorkInfosForUniqueWork(Alerts.REFRESH).get().count { !it.state.isFinished }

    @Test
    fun `la decision`() {
        val before = sight.start.epochMillis - LEAD
        assertEquals(Verdict.SEND, verdict(sight, 10, 40, before))
        assertEquals(Verdict.SEND, verdict(sight, 40, 40, before))
        assertEquals(Verdict.CLOUDY, verdict(sight, 41, 40, before))
        assertEquals(Verdict.SEND, verdict(sight, 41, 60, before))
        assertEquals("météo inconnue", Verdict.SEND, verdict(sight, null, 40, before))
        assertEquals("encore visible", Verdict.SEND, verdict(sight, 10, 40, sight.end.epochMillis - 1))
        assertEquals(Verdict.OVER, verdict(sight, 10, 40, sight.end.epochMillis))
    }

    @Test
    fun `une alarme exacte dix minutes avant`() = runBlocking<Unit> {
        alerts.plan()
        assertEquals(sight.start.epochMillis - 10 * MINUTE, alarm())
        assertEquals(1, works())
        alerts.plan()
        assertEquals("toujours une seule", 1, shadowOf(alarms).scheduledAlarms.size)
    }

    @Test
    fun `sans alarme exacte, une alarme approchee et en avance`() = runBlocking<Unit> {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        alerts.plan()
        assertEquals(sight.start.epochMillis - 20 * MINUTE, alarm())
    }

    @Test
    fun `eteindre les alertes enleve tout`() = runBlocking<Unit> {
        alerts.plan()
        store.setAlerts(false)
        alerts.plan()
        assertNull(alarm())
        assertEquals(0, works())
        alerts.ring()
        assertEquals(0, notifications.size())
    }

    @Test
    fun `annonce une fois, puis pose la suivante`() = runBlocking<Unit> {
        now = sight.start.epochMillis - LEAD
        alerts.ring()
        val shown = notifications.allNotifications.single()
        assertTrue(shown.extras.getCharSequence("android.text").toString(), "Ciel dégagé prévu à Grenoble" in shown.extras.getCharSequence("android.text").toString())
        assertEquals(sight.start.epochMillis, shadowOf(shown.contentIntent).savedIntent.getLongExtra("heure", 0))
        assertTrue(alarm()!! > sight.end.epochMillis)
        notifications.setNotificationsEnabled(true)
        context.getSystemService(NotificationManager::class.java).cancelAll()
        alerts.ring()
        assertEquals(0, notifications.size())
        File("build/captures").mkdirs()
        File("build/captures/alerte-image.png").outputStream().use { passPicture(context, pass, sight).compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `deux alarmes a la fois n'annoncent qu'une fois`() = runBlocking<Unit> {
        now = sight.start.epochMillis - LEAD
        val wins = (0..3).map { async(Dispatchers.Default) { store.claim(sight.start.epochMillis + it * 30_000, 20 * MINUTE) } }.awaitAll()
        assertEquals("une orbite plus fraîche ne change pas le passage", 1, wins.count { it })
        context.store.edit { it.remove(longPreferencesKey("alertes_dernier")) }
        // Une notification du même numéro remplacerait l'autre sans se voir : on compte les envois.
        var sent = 0
        val counting = object : ContextWrapper(context) {
            override fun getSystemService(name: String): Any? {
                if (name == Context.NOTIFICATION_SERVICE) sent++
                return super.getSystemService(name)
            }
        }
        val twice = Alerts(counting, online) { now }
        listOf(async(Dispatchers.Default) { twice.ring() }, async(Dispatchers.Default) { twice.ring() }).awaitAll()
        assertEquals(1, sent)
        assertEquals(1, notifications.size())
    }

    @Test
    fun `couvert, rien, meteo inconnue, alerte`() = runBlocking<Unit> {
        now = sight.start.epochMillis - LEAD
        cover = 90
        alerts.ring()
        assertEquals(0, notifications.size())
        assertEquals(sight.start.epochMillis, store.settings.first().handled)
        context.store.edit { it.remove(longPreferencesKey("alertes_dernier")) }
        folder.root.listFiles()!!.filter { "nuages" in it.name }.forEach { it.delete() }
        cover = null
        alerts.ring()
        assertTrue("Météo inconnue" in notifications.allNotifications.single().extras.getCharSequence("android.text").toString())
    }

    @Test
    fun `sans reponse, une prevision de moins de douze heures suffit`() = runBlocking<Unit> {
        cover = 90
        now = sight.start.epochMillis - 11 * HOUR
        online.clouds(Grenoble, now)
        cover = null
        now = sight.start.epochMillis - LEAD
        alerts.ring()
        assertEquals(0, notifications.size())
    }

    @Test
    fun `une alarme trop tot ou un passage fini ne disent rien`() = runBlocking<Unit> {
        alerts.ring()
        assertEquals(0, notifications.size())
        assertEquals("reposée", sight.start.epochMillis - LEAD, alarm())
        now = sight.end.epochMillis + 1
        alerts.ring()
        assertEquals(0, notifications.size())
    }

    @Test
    fun `le systeme previent, tout est reprogramme`() = runBlocking<Unit> {
        for (action in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)) {
            val receivers = context.packageManager.queryBroadcastReceivers(Intent(action).setPackage(context.packageName), 0)
            // Glance et WorkManager ont les leurs.
            assertFalse(action, receivers.single { it.activityInfo.name == AlertReceiver::class.java.name }.activityInfo.exported)
        }
        AlertReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        // Aucune orbite dans les vrais fichiers de l'appli : le travail de fond est posé, pas l'alarme.
        val limit = System.nanoTime() + 5_000_000_000
        while (works() == 0 && System.nanoTime() < limit) Thread.sleep(10)
        assertEquals(1, works())
    }
}
