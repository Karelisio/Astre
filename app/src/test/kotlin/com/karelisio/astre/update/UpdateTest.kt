package com.karelisio.astre.update

import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.Signature
import android.content.pm.SigningInfo
import android.os.Looper
import com.karelisio.astre.data.Refused
import com.karelisio.astre.data.fetch
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadow.api.Shadow

private const val HOUR = 3_600_000L
private const val LINK = "https://github.com/Karelisio/Astre/releases/download/v0.5.0/astre.apk"
private const val STORE = "https://release-assets.githubusercontent.com/astre.apk"

/** Aucun test ne touche au réseau : `fetch` et `connect` sont remplacés. */
@RunWith(RobolectricTestRunner::class)
class UpdateTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val app = RuntimeEnvironment.getApplication()
    private val fetched = fetch
    private val connected = connect

    @After
    fun restore() {
        fetch = fetched
        connect = connected
        patience = 700
    }

    private fun asset(name: String = "astre.apk", url: String = LINK, size: Any = 1000, digest: String = "null") = """{"name":"$name","size":$size,"digest":$digest,"browser_download_url":"$url"}"""
    private fun json(vararg assets: String, tag: String = "v0.5.0", name: String = "Astre 0.5.0") = """{"tag_name":"$tag","name":"$name","body":"- Neuf","assets":[${assets.joinToString(",")}]}"""

    @Test
    fun `lire une version publiee`() {
        val hash = "ab".repeat(32)
        val release = parseRelease(json(asset("mapping.txt"), asset(digest = "\"sha256:${hash.uppercase()}\"")))
        assertEquals(Release(Version(0, 5, 0), "- Neuf", Apk(LINK, 1000, hash)), release)
        // Le nom sert quand l'étiquette ne dit rien.
        assertEquals(Version(1, 2, 3), parseRelease(json(tag = "derniere", name = "Astre 1.2.3 (bêta)")).version)
        assertNull(parseRelease(json()).apk)
        assertNull(parseRelease("""{"tag_name":"0.5.0","body":null}""").run { apk ?: notes.ifEmpty { null } })
        assertNull("trop gros", parseRelease(json(asset(size = 1L shl 40))).apk)
        assertNull("vide", parseRelease(json(asset(size = 0))).apk)
        assertNull("empreinte inconnue", parseRelease(json(asset(digest = "\"md5:12\""))).apk!!.sha256)
    }

    @Test
    fun `adresses piegees et reponses fausses`() {
        val wrong = listOf(
            "http://github.com/a.apk", "https://github.com.mechant.fr/a.apk", "https://mechant.fr/github.com/a.apk", "https://github.com@mechant.fr/a.apk", "https://a@github.com/a.apk",
            "https://github.com:8443/a.apk", "file:///a.apk", "", "https://github.com\\\\@mechant.fr/a.apk", "https://xgithub.com/a.apk", STORE,
        )
        for (url in wrong) assertNull(url, parseRelease(json(asset(url = url))).apk)
        assertTrue(isOnGitHub(STORE))
        assertFalse(isOnGitHub("https://mechantgithubusercontent.com/a"))
        assertFalse(isOnGitHub("https://githubusercontent.com.fr/a"))
        for (text in listOf("", "[]", "<html>", "{}", json(tag = "v5", name = "Astre"), json(asset()).dropLast(20))) assertThrows(text, Exception::class.java) { parseRelease(text) }
    }

    @Test
    fun `comparer des versions`() {
        val order = listOf("0.4.0", "0.4.1", "0.4.10", "0.5.0", "0.10.0", "1.0.0", "10.0.0").map { Version.of(it)!! }
        assertEquals(order, order.shuffled().sorted())
        assertNull(Version.of("1.2"))
        assertNull(Version.of("99999999999.0.0"))
    }

    @Test
    fun `au plus une demande toutes les six heures, echecs compris`() = runBlocking {
        var asked = 0
        var answer: () -> String = { json(asset()) }
        fetch = { _, _ -> asked++; answer() }
        fun releases(current: Version = Version(0, 4, 0)) = Releases(folder.root, current)
        val start = 1000 * HOUR
        assertEquals(Answer.FOUND, releases().check(start, false).first)
        // Même relancée, elle attend, et connaît toujours la réponse.
        assertEquals(Version(0, 5, 0), releases().check(start + 6 * HOUR - 1, false).second?.version)
        assertEquals(1, asked)
        for (failure in listOf(UnknownHostException(), IOException())) {
            answer = { throw failure }
            val before = asked
            val at = start + (if (failure is UnknownHostException) 6 else 12) * HOUR
            assertEquals(Answer.OFFLINE, releases().check(at, false).first)
            releases().check(at + 6 * HOUR - 1, false)
            assertEquals(before + 1, asked)
        }
        // Du doigt, une minute suffit.
        answer = { json(asset()) }
        val later = start + 20 * HOUR
        assertEquals(Answer.UP_TO_DATE, releases(Version(0, 5, 0)).check(later, true).first)
        assertEquals(Answer.TOO_SOON, releases(Version(0, 5, 0)).check(later + 59_000, true).first)
        assertEquals(Answer.UP_TO_DATE, releases(Version(0, 5, 0)).check(later + 61_000, true).first)
        assertEquals("jamais en arrière", Answer.UP_TO_DATE to null, releases(Version(0, 6, 0)).check(later + 130_000, true))
    }

    @Test
    fun `rien de publie, refus et version sans fichier`() = runBlocking {
        fetch = { _, _ -> throw Refused(404) }
        assertEquals(Answer.UP_TO_DATE to null, Releases(folder.newFolder(), Version(0, 4, 0)).check(HOUR, true))
        val refused = Releases(folder.newFolder(), Version(0, 4, 0))
        fetch = { _, _ -> throw Refused(403) }
        assertEquals(Answer.ERROR, refused.check(HOUR, true).first)
        fetch = { _, _ -> error("GitHub a demandé d'attendre") }
        assertNull(refused.check(HOUR + 120_000, true).second)
        fetch = { _, _ -> json() }
        assertEquals(Answer.UP_TO_DATE to null, Releases(folder.newFolder(), Version(0, 4, 0)).check(HOUR, true))
        fetch = { _, _ -> json(asset()).take(60) }
        assertEquals(Answer.ERROR to null, Releases(folder.newFolder(), Version(0, 4, 0)).check(HOUR, true))
    }

    /** Un serveur de poche : `reply` donne le code, les en-têtes et le corps. */
    private class Reply(val status: Int, val body: InputStream = ByteArrayInputStream(ByteArray(0)), val headers: Map<String, String> = emptyMap())

    private val visited = ArrayList<Pair<String, String?>>()

    private fun serve(reply: (URL, String?) -> Reply) {
        patience = 1
        connect = { url ->
            object : HttpURLConnection(url) {
                private val answer by lazy {
                    visited += "$url" to getRequestProperty("Range")
                    reply(url, getRequestProperty("Range"))
                }

                override fun getResponseCode() = answer.status
                override fun getInputStream() = answer.body
                override fun getHeaderField(name: String) = answer.headers[name]
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
            }
        }
    }

    private val bytes = ByteArray(200_000) { (it * 31).toByte() }
    private fun hash(of: ByteArray) = MessageDigest.getInstance("SHA-256").digest(of).joinToString("") { "%02x".format(it) }
    private val apk = Apk(LINK, bytes.size.toLong(), hash(bytes))
    private val redirect = Reply(302, headers = mapOf("Location" to STORE))

    /** Coupe la connexion après `size` octets. */
    private fun cutAfter(size: Int) = object : InputStream() {
        private val some = ByteArrayInputStream(bytes, 0, size)
        override fun read() = error("inutile")
        override fun read(into: ByteArray, from: Int, count: Int) = some.read(into, from, count).also { if (it < 0) throw IOException("coupée") }
    }

    @Test
    fun `une coupure reprend ou elle en etait`() = runBlocking {
        val file = File(folder.root, "a.apk")
        val counts = ArrayList<Long>()
        serve { url, range ->
            when {
                url.host == "github.com" -> redirect
                range == null -> Reply(200, cutAfter(70_000))
                else -> range.removePrefix("bytes=").removeSuffix("-").toInt().let { Reply(206, ByteArrayInputStream(bytes, it, bytes.size - it), mapOf("Content-Range" to "bytes $it-${bytes.size - 1}/${bytes.size}")) }
            }
        }
        receive(apk, file) { counts += it }
        assertArrayEquals(bytes, file.readBytes())
        assertEquals("bytes=70000-", visited.last().second)
        assertEquals(counts, counts.sorted())
        assertEquals(apk.size, counts.last())
        // Déjà complet : plus aucune demande.
        visited.clear()
        receive(apk, file) {}
        assertTrue(visited.isEmpty())
    }

    @Test
    fun `une reprise impossible repart de zero`() = runBlocking {
        val whole = { Reply(200, ByteArrayInputStream(bytes)) }
        val replies = mapOf<String, () -> Reply>(
            // La reprise est ignorée : tout revient, et remplace le début déjà reçu.
            "tout" to whole,
            "ailleurs" to { Reply(206, ByteArrayInputStream(bytes, 10, 1000), mapOf("Content-Range" to "bytes 10-1009/${bytes.size}")) },
            "sans en-tête" to { Reply(206, ByteArrayInputStream(bytes, 10, 1000)) },
            "refus" to { Reply(416) },
        )
        for ((name, reply) in replies) {
            val file = File(folder.root, "$name.apk")
            var first = true
            visited.clear()
            serve { url, range ->
                if (url.host == "github.com") redirect
                else if (range != null) reply()
                else if (first) Reply(200, cutAfter(70_000)).also { first = false }
                else whole()
            }
            receive(apk, file) {}
            assertArrayEquals(name, bytes, file.readBytes())
            assertEquals(name, "bytes=70000-", visited.mapNotNull { it.second }.distinct().single())
        }
    }

    @Test
    fun `apres trois nouveaux essais, on renonce en gardant le debut`() {
        val file = File(folder.root, "a.apk")
        serve { url, range -> if (url.host == "github.com") redirect else if (range == null) Reply(200, cutAfter(70_000)) else throw IOException("plus de réseau") }
        assertThrows(IOException::class.java) { runBlocking { receive(apk, file) {} } }
        assertEquals(70_000, file.length())
        // La coupure, puis trois essais.
        assertEquals(4, visited.count { "github.com" !in it.first })
    }

    @Test
    fun `empreinte, taille et redirection fausses`() {
        val file = File(folder.root, "a.apk")
        fun fails(kind: Class<out IOException>, apk: Apk = this.apk) {
            assertThrows(kind) { runBlocking { receive(apk, file) {} } }
            assertFalse(file.exists())
        }
        serve { _, _ -> Reply(200, ByteArrayInputStream(bytes)) }
        fails(Damaged::class.java, apk.copy(sha256 = hash(ByteArray(3))))
        fails(Damaged::class.java, apk.copy(size = 100_000))
        for (away in listOf("https://mechant.fr/a.apk", "http://github.com/a.apk", "//mechant.fr/a.apk")) {
            visited.clear()
            serve { _, _ -> Reply(302, headers = mapOf("Location" to away)) }
            fails(Damaged::class.java)
            assertEquals("jamais contacté", 1, visited.size)
        }
        serve { _, _ -> Reply(404) }
        fails(Refused::class.java)
    }

    private fun installed(code: Long, key: String?, name: String = "com.karelisio.astre") = PackageInfo().apply {
        packageName = name
        longVersionCode = code
        if (key != null) signingInfo = Shadow.newInstanceOf(SigningInfo::class.java).also { shadowOf(it).setSignatures(arrayOf(Signature(key))) }
    }

    @Test
    fun `seule une vraie mise a jour d'Astre s'installe`() {
        val mine = installed(40, "aa")
        assertNull(vet(mine, installed(41, "aa")))
        assertEquals(Trouble.FOREIGN, vet(mine, installed(41, "bb")))
        assertEquals(Trouble.FOREIGN, vet(mine, installed(41, null)))
        assertEquals(Trouble.FOREIGN, vet(mine, installed(41, "aa", "autre.appli")))
        assertEquals(Trouble.OLDER, vet(mine, installed(40, "aa")))
        assertEquals(Trouble.DAMAGED, vet(mine, null))
    }

    @Test
    fun `chaque reponse du systeme a son message`() {
        val expected = mapOf(
            PackageInstaller.STATUS_FAILURE_ABORTED to Trouble.CANCELLED, PackageInstaller.STATUS_FAILURE_BLOCKED to Trouble.BLOCKED, PackageInstaller.STATUS_FAILURE_STORAGE to Trouble.SPACE,
            PackageInstaller.STATUS_FAILURE_INVALID to Trouble.DAMAGED, PackageInstaller.STATUS_FAILURE_CONFLICT to Trouble.INCOMPATIBLE,
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE to Trouble.INCOMPATIBLE, PackageInstaller.STATUS_FAILURE to Trouble.UNKNOWN, 99 to Trouble.UNKNOWN,
        )
        for ((status, trouble) in expected) assertEquals(trouble, troubleOf(status, null))
        assertEquals(Trouble.UNVERIFIED_OFFLINE, troubleOf(PackageInstaller.STATUS_FAILURE_ABORTED, 1))
        assertEquals(Trouble.UNVERIFIED, troubleOf(PackageInstaller.STATUS_FAILURE_ABORTED, 2))

        val updater = Updater(app)
        fun answer(status: Int, more: Intent.() -> Unit = {}) = updater.onStatus(Intent().putExtra(PackageInstaller.EXTRA_STATUS, status).apply(more))
        answer(PackageInstaller.STATUS_FAILURE_ABORTED) { putExtra(PackageInstaller.EXTRA_SESSION_ID, 7) }
        assertEquals("vieille session", Stage.Offered, updater.stage)
        val confirm = Intent("confirmer")
        answer(PackageInstaller.STATUS_PENDING_USER_ACTION) { putExtra(Intent.EXTRA_INTENT, confirm) }
        assertEquals("confirmer", (updater.stage as Stage.Confirming).intent.action)
        answer(PackageInstaller.STATUS_FAILURE_ABORTED)
        assertEquals(Stage.Failed(Trouble.CANCELLED), updater.stage)
    }

    @Test
    fun `du telechargement au refus d'un fichier qui n'est pas une appli`() {
        fetch = { _, _ -> json(asset(size = bytes.size, digest = "\"sha256:${apk.sha256}\"")).replace("0.5.0", "9.5.0") }
        serve { url, _ -> if (url.host == "github.com") redirect else Reply(200, ByteArrayInputStream(bytes)) }
        val updater = Updater(app)
        runBlocking { updater.check(urgent = true) }
        assertEquals(Answer.FOUND, updater.answer)
        shadowOf(app.packageManager).setCanRequestPackageInstalls(false)
        updater.install()
        assertEquals(Stage.Locked, updater.stage)
        shadowOf(app.packageManager).setCanRequestPackageInstalls(true)
        updater.install()
        val limit = System.nanoTime() + 20_000_000_000
        while (updater.stage !is Stage.Failed && System.nanoTime() < limit) {
            Thread.sleep(5)
            shadowOf(Looper.getMainLooper()).idle()
        }
        assertEquals(Stage.Failed(Trouble.DAMAGED), updater.stage)
        assertEquals(apk.size, updater.received)
        assertTrue("fichier effacé", File(app.cacheDir, "maj").listFiles().orEmpty().isEmpty())
    }
}
