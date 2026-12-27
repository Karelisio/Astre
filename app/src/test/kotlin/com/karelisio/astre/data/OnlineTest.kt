package com.karelisio.astre.data

import com.karelisio.astre.astro.Place
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.net.UnknownHostException
import java.time.Instant
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val HOUR = 3_600_000L

/** Le réseau est un bouchon ou un serveur local ; org.json, lui, demande Robolectric. */
@RunWith(RobolectricTestRunner::class)
class OnlineTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val iss = File("src/test/resources/iss.json").readText()
    private val sky = """{"hourly":{"time":[3600,7200,10800],"cloud_cover":[0,50,null]}}"""
    private val grenoble = Place(45.188, 5.724)
    private var asked = ArrayList<String>()
    private var answer: () -> String = { iss }
    private val online by lazy { online() }
    private fun online() = Online(folder.root) { url, _ -> asked += url; answer() }

    @Test
    fun `l'orbite de CelesTrak`() {
        val orbit = parseOrbit(iss)
        assertEquals(Instant.parse("2026-12-26T14:31:30.137088Z"), orbit.epoch)
        assertTrue(orbit.covers(Instant.parse("2027-01-05T00:00:00Z").toEpochMilli()))
        assertTrue(!orbit.covers(Instant.parse("2027-01-15T00:00:00Z").toEpochMilli()))
    }

    @Test
    fun `une reponse fausse ou tronquee est refusee`() {
        val wrong = listOf(
            "", "[]", "No GP data found", iss.take(200), iss.replace("25544", "25545"), iss.replace("15.50006571", "\"x\""), iss.replace("15.50006571", "1.5"),
            iss.replace("\"ECCENTRICITY\":0.00066129,", ""), iss.replace("2026-12-26T14", "hier"), "<html>",
        )
        for (text in wrong) assertThrows(text.take(60), Exception::class.java) { parseOrbit(text) }
        for (text in listOf("{}", sky.take(40), sky.replace("[0,50,null]", "[0,50]"), sky.replace("50", "150"), sky.replace("7200", "3600"))) {
            assertThrows(text, Exception::class.java) { parseClouds(text) }
        }
    }

    @Test
    fun `une requete toutes les deux heures, echecs compris`() = runBlocking {
        assertNotNull(online.orbit(0))
        assertNotNull(online.orbit(2 * HOUR - 1))
        assertEquals(1, asked.size)
        answer = { throw IOException("coupée") }
        assertNotNull("l'ancienne reste", online.orbit(2 * HOUR))
        // L'attente survit au redémarrage de l'appli.
        assertNotNull(online().orbit(3 * HOUR))
        assertEquals(2, asked.size)
        online.orbit(4 * HOUR)
        assertEquals(3, asked.size)
    }

    @Test
    fun `apres un refus, on attend douze heures`() = runBlocking {
        for ((i, status) in listOf(403, 429, 500, 503).withIndex()) {
            val start = i * 100 * HOUR
            answer = { throw Refused(status) }
            assertNull(online.orbit(start))
            online.orbit(start + 11 * HOUR)
            assertEquals(2 * i + 1, asked.size)
            online.orbit(start + 12 * HOUR)
            assertEquals(2 * i + 2, asked.size)
        }
    }

    @Test
    fun `hors ligne, rien n'est parti donc rien n'attend`() = runBlocking {
        answer = { throw UnknownHostException() }
        assertNull(online.orbit(0))
        answer = { iss }
        assertNotNull(online.orbit(60_000))
    }

    @Test
    fun `une reponse invalide ne remplace pas la bonne`() = runBlocking {
        online.orbit(0)
        answer = { iss.take(100) }
        assertNotNull(online.orbit(5 * HOUR))
        assertNotNull(online.lastOrbit())
        // Un fichier abîmé vaut une absence.
        File(folder.root, "iss").writeText("n'importe quoi")
        assertNull(online.lastOrbit())
    }

    @Test
    fun `une horloge reculee ne bloque pas`() = runBlocking {
        online.orbit(1000 * HOUR)
        online.orbit(0)
        assertEquals(2, asked.size)
    }

    @Test
    fun `le lieu part arrondi`() {
        val url = cloudsUrl(Place(45.18756, -5.72449))
        assertTrue(url, "latitude=45.2&longitude=-5.7&" in url)
        assertEquals(cloudsUrl(Place(45.21, 5.71)), cloudsUrl(Place(45.18, 5.69)))
    }

    @Test
    fun `les nuages d'un autre lieu ne servent pas`() = runBlocking {
        answer = { sky }
        val clouds = online.clouds(grenoble, 0)!!.value
        assertEquals(25, clouds.at(5400_000))
        assertNull(clouds.at(0))
        assertNull(clouds.at(8000_000))
        assertNull(online.lastClouds(Place(48.9, 2.4)))
        assertNotNull(online.lastClouds(grenoble))
        // Changer de lieu n'attend pas.
        online.clouds(Place(48.9, 2.4), 1)
        assertEquals(2, asked.size)
    }

    @Test
    fun `le telechargement`() {
        var agent = ""
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/bon") { agent = it.requestHeaders.getFirst("User-Agent"); it.sendResponseHeaders(200, 2); it.responseBody.use { out -> out.write("ok".toByteArray()) } }
            createContext("/refus") { it.sendResponseHeaders(503, -1); it.close() }
            createContext("/long") { it.sendResponseHeaders(200, 0); it.responseBody.use { out -> runCatching { out.write(ByteArray(300_000)) } } }
            createContext("/goutte") { it.sendResponseHeaders(200, 0); runCatching { repeat(40) { _ -> it.responseBody.write(32); it.responseBody.flush(); Thread.sleep(100) } }; it.close() }
            createContext("/muet") { Thread.sleep(800); it.close() }
            start()
        }
        val root = "http://127.0.0.1:${server.address.port}"
        try {
            assertEquals("ok", download("$root/bon", 2000))
            assertEquals("Astre", agent)
            assertEquals(503, assertThrows(Refused::class.java) { download("$root/refus", 2000) }.status)
            assertThrows(IOException::class.java) { download("$root/long", 2000) }
            assertThrows(IOException::class.java) { download("$root/muet", 200) }
            // Chaque octet arrive à temps, l'ensemble non.
            val start = System.nanoTime()
            assertThrows(IOException::class.java) { download("$root/goutte", 300) }
            assertTrue((System.nanoTime() - start) / 1_000_000 < 2500)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `les nuages n'attendent pas l'orbite`() = runBlocking {
        val asking = CountDownLatch(1)
        val stuck = CountDownLatch(1)
        val online = Online(folder.root) { url, _ ->
            if ("celestrak" !in url) return@Online sky
            asking.countDown()
            stuck.await()
            throw IOException()
        }
        val orbit = async(Dispatchers.IO) { online.orbit(0) }
        try {
            asking.await()
            assertNotNull(withTimeout(10_000) { online.clouds(grenoble, 0) })
            assertFalse(orbit.isCompleted)
        } finally {
            stuck.countDown()
        }
        assertNull(orbit.await())
    }
}
