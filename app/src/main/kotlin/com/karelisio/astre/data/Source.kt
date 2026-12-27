package com.karelisio.astre.data

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Une réponse et l'heure où elle est arrivée. */
class Received<T>(val value: T, val epochMillis: Long)

/** Le serveur a répondu, mais autre chose que ce qu'on attend. */
class Refused(val status: Int) : IOException("HTTP $status")

/**
 * Une adresse du réseau et, dans `file`, sa dernière bonne réponse : une ligne « heure adresse », puis le texte reçu. Un fichier
 * voisin garde l'heure avant laquelle on ne redemande pas, `rest` après chaque essai, réussi ou non. Rien ici ne lève d'exception
 * hors ligne : sans réponse valable, l'ancienne reste.
 */
class Source<T : Any>(private val file: File, private val rest: Long, private val get: (String, Int) -> String, private val parse: (String) -> T) {
    private val waiting = File(file.path + ".attente")

    /** La dernière bonne réponse de cette adresse, sans toucher au réseau. */
    suspend fun last(url: String): Received<T>? = withContext(Dispatchers.IO) { read(url) }

    /**
     * La même, redemandée si c'est permis. `timeout` : attente au plus, en millisecondes, pour se connecter puis pour lire.
     * `wait` : moins que `rest` quand on insiste.
     */
    suspend fun fresh(url: String, now: Long, timeout: Int = 10_000, wait: Long = rest): Received<T>? = withContext(Dispatchers.IO) {
        turns.computeIfAbsent(file.path) { Mutex() }.withLock {
            if (mayAsk(url, now, rest - wait)) ask(url, now, timeout) ?: read(url) else read(url)
        }
    }

    private fun mayAsk(url: String, now: Long, early: Long): Boolean {
        val (until, asked) = lines(waiting) ?: return true
        // Une horloge remise en arrière ne doit pas bloquer des années.
        return asked != url || now >= until - early || until - now > PENALTY
    }

    private fun ask(url: String, now: Long, timeout: Int): Received<T>? {
        // Noté avant de demander : une requête interrompue compte aussi.
        if (!write(waiting, "${now + rest} $url")) return null
        return try {
            val text = get(url, timeout)
            val value = parse(text)
            write(file, "$now $url\n$text")
            Received(value, now)
        } catch (_: UnknownHostException) {
            // Hors ligne : rien n'est parti.
            waiting.delete()
            null
        } catch (e: Refused) {
            if (e.status in listOf(403, 429, 500, 503)) write(waiting, "${now + PENALTY} $url")
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun read(url: String): Received<T>? {
        val (time, asked) = lines(file) ?: return null
        if (asked != url) return null
        return try {
            Received(parse(file.readText().substringAfter('\n')), time)
        } catch (_: Exception) {
            null
        }
    }

    private fun lines(file: File): Pair<Long, String>? = try {
        val (time, url) = file.useLines { it.first() }.split(' ', limit = 2)
        time.toLong() to url
    } catch (_: Exception) {
        null
    }

    /** D'un seul coup : une coupure laisse l'ancien fichier entier. */
    private fun write(file: File, text: String): Boolean = try {
        val draft = File(file.path + ".tmp")
        draft.writeText(text)
        Files.move(draft.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        true
    } catch (_: IOException) {
        false
    }

    private companion object {
        /** L'appli, l'alarme et le travail de fond partagent les mêmes fichiers : chacun son tour, fichier par fichier. */
        val turns = ConcurrentHashMap<String, Mutex>()

        /** Après un refus du serveur. */
        const val PENALTY = 12 * 3_600_000L
    }
}

/** Aucune des réponses attendues n'approche cette taille. */
private const val LONGEST = 200_000

/** Ce qui va chercher une adresse ; remplacé dans les tests, qui ne touchent jamais au réseau. */
internal var fetch: (String, Int) -> String = ::download

/** Le texte d'une adresse HTTPS, ou une exception. Rend la main après quatre fois `timeout` au plus, même si la réponse goutte. */
internal fun download(url: String, timeout: Int): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = timeout
        connection.readTimeout = timeout
        connection.useCaches = false
        connection.setRequestProperty("User-Agent", "Astre")
        if (connection.url.host == "api.github.com") connection.setRequestProperty("Accept", "application/vnd.github+json")
        if (connection.responseCode != 200) throw Refused(connection.responseCode)
        return connection.inputStream.use {
            val text = ByteArrayOutputStream()
            val piece = ByteArray(16_384)
            val end = System.nanoTime() + 2 * timeout * 1_000_000L
            while (true) {
                val size = it.read(piece)
                if (size < 0) break
                text.write(piece, 0, size)
                if (text.size() > LONGEST) throw IOException("Réponse trop longue")
                if (System.nanoTime() > end) throw IOException("Réponse trop lente")
            }
            text.toByteArray().decodeToString()
        }
    } finally {
        connection.disconnect()
    }
}
