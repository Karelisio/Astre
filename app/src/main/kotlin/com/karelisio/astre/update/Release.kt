package com.karelisio.astre.update

import com.karelisio.astre.data.Refused
import com.karelisio.astre.data.Source
import com.karelisio.astre.data.fetch
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.UnknownHostException
import java.util.Locale
import org.json.JSONObject

data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
    override fun compareTo(other: Version) = compareValuesBy(this, other, Version::major, Version::minor, Version::patch)
    override fun toString() = "$major.$minor.$patch"

    companion object {
        /** Le premier X.Y.Z de ce texte. */
        fun of(text: String) = Regex("""(?<!\d)(\d{1,6})\.(\d{1,6})\.(\d{1,6})(?!\d)""").find(text)?.destructured?.let { (a, b, c) -> Version(a.toInt(), b.toInt(), c.toInt()) }
    }
}

/** `size` en octets ; `sha256` en hexadécimal, null si GitHub ne le donne pas. */
data class Apk(val url: String, val size: Long, val sha256: String?)

/** Une version publiée sur GitHub. `notes` : ses nouveautés, en Markdown. `apk` : null si aucun fichier ne convient. */
data class Release(val version: Version, val notes: String, val apk: Apk?)

/** Bien au-dessus de ce que pèse l'appli. */
private const val LARGEST = 200L shl 20

/** La réponse de GitHub. Lève une exception si elle est tronquée ou sans numéro de version. */
internal fun parseRelease(json: String): Release {
    val release = JSONObject(json)
    fun JSONObject.text(name: String) = if (isNull(name)) "" else optString(name)
    val version = requireNotNull(Version.of(release.text("tag_name")) ?: Version.of(release.text("name"))) { "Pas de numéro de version" }
    val assets = release.optJSONArray("assets")
    val apk = (0 until (assets?.length() ?: 0)).firstNotNullOfOrNull { i ->
        val asset = assets!!.optJSONObject(i) ?: return@firstNotNullOfOrNull null
        val url = asset.text("browser_download_url")
        if (!asset.text("name").endsWith(".apk", ignoreCase = true) || !isOnGitHub(url, first = true)) null
        else Apk(url, asset.optLong("size"), Regex("sha256:([0-9a-f]{64})").matchEntire(asset.text("digest").lowercase(Locale.ROOT))?.groupValues?.get(1))
    }
    return Release(version, release.text("body"), apk?.takeIf { it.size in 1..LARGEST })
}

/** HTTPS chez GitHub, et rien d'autre. `first` : l'adresse de départ ; les suivantes peuvent mener à ses serveurs de fichiers. */
internal fun isOnGitHub(url: String, first: Boolean = false): Boolean {
    val at = try {
        URI(url)
    } catch (_: Exception) {
        return false
    }
    val host = at.host?.lowercase(Locale.ROOT) ?: return false
    return at.scheme.equals("https", ignoreCase = true) && at.rawUserInfo == null && at.port in listOf(-1, 443) && (host == "github.com" || !first && host.endsWith(".githubusercontent.com"))
}

/** Ce qu'a donné une vérification. */
enum class Answer { FOUND, UP_TO_DATE, OFFLINE, ERROR, TOO_SOON }

private const val URL = "https://api.github.com/repos/Karelisio/Astre/releases/latest"
private const val EVERY = 6 * 3_600_000L

/** La dernière version publiée, gardée dans `folder`. */
internal class Releases(folder: File, private val current: Version) {
    private var asked = false
    private var failure: IOException? = null
    private var urgent = false
    private val source = Source(File(folder, "version"), EVERY, ::ask, ::parseRelease)

    private fun ask(url: String, timeout: Int): String {
        asked = true
        try {
            return fetch(url, timeout)
        } catch (e: IOException) {
            failure = e
            // Une demande automatique attend six heures même hors ligne ; un appui sur le bouton peut être refait aussitôt.
            throw if (e is UnknownHostException && !urgent) IOException(e) else e
        }
    }

    /** La dernière reçue, sans toucher au réseau. */
    suspend fun last(): Release? = source.last(URL)?.value

    /** `urgent` : demandé du doigt, au plus une fois par minute ; sinon toutes les six heures. Si GitHub freine, tous attendent. */
    suspend fun check(now: Long, urgent: Boolean): Pair<Answer, Release?> {
        asked = false
        failure = null
        this.urgent = urgent
        val release = source.fresh(URL, now, wait = if (urgent) 60_000 else EVERY)?.value
        val refused = failure as? Refused
        val newer = release?.takeIf { it.version > current && it.apk != null }
        return when {
            // Rien de publié.
            refused?.status == 404 -> Answer.UP_TO_DATE to null
            refused != null -> Answer.ERROR to newer
            failure != null -> Answer.OFFLINE to newer
            newer != null -> Answer.FOUND to newer
            !asked && urgent -> Answer.TOO_SOON to null
            release == null -> Answer.ERROR to null
            else -> Answer.UP_TO_DATE to null
        }
    }
}
