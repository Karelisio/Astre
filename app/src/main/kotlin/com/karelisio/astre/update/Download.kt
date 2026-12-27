package com.karelisio.astre.update

import com.karelisio.astre.data.Refused
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.DigestInputStream
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Le fichier reçu n'est pas celui qui a été publié, ou vient d'ailleurs. */
internal class Damaged(message: String) : IOException(message)

/** Ouvre une adresse ; remplacé dans les tests. */
internal var connect: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }

private const val TRIES = 3

/** Attente avant un nouvel essai, en millisecondes, de plus en plus longue ; raccourcie dans les tests. */
internal var patience = 700L

/**
 * Télécharge `apk` dans `file`, en reprenant ce qui y est déjà. Une coupure est retentée trois fois, puis lève une exception en gardant
 * le début ; un fichier qui ne correspond pas à ce qu'annonce GitHub est effacé. `onBytes` : octets reçus en tout.
 */
internal suspend fun receive(apk: Apk, file: File, onBytes: (Long) -> Unit) = withContext(Dispatchers.IO) {
    var tries = 0
    if (file.length() > apk.size) file.delete()
    onBytes(file.length())
    while (file.length() < apk.size) {
        val before = file.length()
        try {
            receiveRest(apk, file, onBytes)
        } catch (e: IOException) {
            // Annuler coupe la connexion : ce n'est pas une panne.
            ensureActive()
            if (e is Damaged || e is Refused && e.status == 416) file.delete()
            if (e is Damaged || e is Refused && e.status != 416) throw e
            tries = if (file.length() > before) 1 else tries + 1
            if (tries > TRIES) throw e
            delay(patience * tries)
        }
    }
    if (apk.sha256 != null && file.sha256() != apk.sha256) {
        file.delete()
        throw Damaged("Empreinte différente")
    }
}

private suspend fun receiveRest(apk: Apk, file: File, onBytes: (Long) -> Unit) = coroutineScope {
    val have = file.length()
    val connection = follow(apk.url, have)
    // Une lecture en attente ne s'annule qu'en coupant la connexion, hors du fil principal.
    val cut = launch(start = CoroutineStart.UNDISPATCHED) {
        try {
            awaitCancellation()
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { connection.disconnect() }
        }
    }
    try {
        val resumed = connection.responseCode == 206
        if (resumed && connection.getHeaderField("Content-Range")?.startsWith("bytes $have-") != true) {
            file.delete()
            throw IOException("Reprise au mauvais endroit")
        }
        var total = if (resumed) have else 0
        connection.inputStream.use { input ->
            FileOutputStream(file, resumed).use { out ->
                val piece = ByteArray(65_536)
                while (true) {
                    val size = input.read(piece)
                    ensureActive()
                    if (size < 0) break
                    total += size
                    if (total > apk.size) throw Damaged("Plus gros qu'annoncé")
                    out.write(piece, 0, size)
                    onBytes(total)
                }
            }
        }
        if (total < apk.size) throw IOException("Coupé à $total octets")
    } finally {
        cut.cancel()
    }
}

/** Suit les redirections une à une : chacune doit rester chez GitHub, en HTTPS. */
private fun follow(first: String, from: Long): HttpURLConnection {
    var url = first
    repeat(6) { hop ->
        if (!isOnGitHub(url, first = hop == 0)) throw Damaged("Adresse étrangère : $url")
        val connection = connect(URL(url))
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("User-Agent", "Astre")
        connection.setRequestProperty("Accept", "application/octet-stream")
        connection.setRequestProperty("Accept-Encoding", "identity")
        if (from > 0) connection.setRequestProperty("Range", "bytes=$from-")
        val status = connection.responseCode
        if (status == 200 || status == 206) return connection
        val next = connection.getHeaderField("Location")
        connection.disconnect()
        if (status !in listOf(301, 302, 303, 307, 308) || next == null) throw Refused(status)
        url = URL(URL(url), next).toString()
    }
    throw IOException("Trop de redirections")
}

private fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    DigestInputStream(inputStream(), digest).use {
        val piece = ByteArray(65_536)
        do { val size = it.read(piece) } while (size >= 0)
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
