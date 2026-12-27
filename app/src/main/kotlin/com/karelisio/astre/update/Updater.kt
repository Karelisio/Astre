package com.karelisio.astre.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import com.karelisio.astre.data.Refused
import com.karelisio.astre.data.SettingsStore
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Où en est la mise à jour proposée. */
sealed interface Stage {
    data object Offered : Stage

    /** Il manque l'autorisation d'installer. */
    data object Locked : Stage
    data object Downloading : Stage
    data object Installing : Stage

    /** Android veut une confirmation, par cet écran. */
    data class Confirming(val intent: Intent) : Stage
    data class Failed(val trouble: Trouble) : Stage
}

/** La mise à jour de l'appli, de la vérification à l'installation. Survit à l'écran : un téléchargement continue s'il tourne. */
class Updater internal constructor(private val context: Context) {
    val current = checkNotNull(Version.of(context.packageManager.getPackageInfo(context.packageName, 0).versionName!!))
    private val releases = Releases(context.filesDir, current)
    private val folder = File(context.cacheDir, "maj")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var work: Job? = null

    @Volatile
    private var session = -1

    /** Une version plus récente que celle-ci. */
    var release by mutableStateOf<Release?>(null)
        private set
    var stage by mutableStateOf<Stage>(Stage.Offered)
        private set

    /** Octets reçus. */
    var received by mutableLongStateOf(0)
        private set

    /** La version qui vient d'être installée, à annoncer une fois. */
    var news by mutableStateOf<Release?>(null)
        private set
    var checking by mutableStateOf(false)
        private set

    /** Réponse au dernier appui sur « Vérifier maintenant ». */
    var answer by mutableStateOf<Answer?>(null)
        private set

    /** Au lancement : le mot d'après mise à jour, et le ménage. */
    suspend fun start() {
        val store = SettingsStore(context)
        val seen = store.settings.first().seen
        val last = releases.last()
        if (seen == null) store.setSeen("$current")
        else if (seen != "$current") news = last?.takeIf { it.version == current } ?: Release(current, "", null)
        // Un écran refait ne doit pas effacer ce qui est en route.
        if (stage !is Stage.Offered) return
        withContext(Dispatchers.IO) {
            val kept = last?.takeIf { it.version > current }?.let(::file)
            folder.listFiles()?.forEach { if (it != kept) it.delete() }
            dropSessions(context)
        }
    }

    suspend fun newsSeen() {
        news = null
        SettingsStore(context).setSeen("$current")
    }

    /** `urgent` : voir [Releases.check]. */
    suspend fun check(urgent: Boolean = false) {
        if (checking) return
        checking = true
        try {
            answer = null
            val (answer, found) = releases.check(System.currentTimeMillis(), urgent)
            // Une version déjà en route n'est pas remplacée sous les pieds.
            if (stage is Stage.Offered || stage is Stage.Failed) {
                if (found != release) stage = Stage.Offered
                release = found
            }
            if (urgent) this.answer = answer
        } finally {
            checking = false
        }
    }

    /** « Installer », ou reprendre après un échec. */
    fun install() {
        val release = release ?: return
        val apk = release.apk ?: return
        if (!context.packageManager.canRequestPackageInstalls()) {
            stage = Stage.Locked
            return
        }
        val before = work
        stage = Stage.Downloading
        received = 0
        work = scope.launch {
            // Deux téléchargements ne partagent pas le même fichier.
            before?.cancelAndJoin()
            val file = file(release)
            try {
                // Le système en garde une copie le temps d'installer.
                val room = withContext(Dispatchers.IO) {
                    folder.mkdirs()
                    folder.usableSpace + file.length() > 2 * apk.size
                }
                if (!room) return@launch fail(Trouble.SPACE)
                receive(apk, file) { received = it }
                stage = Stage.Installing
                val trouble = withContext(Dispatchers.IO) { vet(context, file) }
                if (trouble != null) {
                    withContext(Dispatchers.IO) { file.delete() }
                    return@launch fail(trouble)
                }
                withContext(Dispatchers.IO) { install(context, file) { session = it } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Astre", "Mise à jour interrompue", e)
                fail(
                    when {
                        stage is Stage.Installing -> Trouble.UNKNOWN
                        e is Damaged -> Trouble.DAMAGED
                        e is Refused -> Trouble.REFUSED
                        e is IOException -> Trouble.OFFLINE
                        else -> Trouble.UNKNOWN
                    },
                )
            }
        }
    }

    /** Arrête le téléchargement ; ce qui est reçu servira. */
    fun cancel() {
        work?.cancel()
        stage = Stage.Offered
    }

    private fun fail(trouble: Trouble) {
        stage = Stage.Failed(trouble)
    }

    /** La réponse du système : voir [UpdateReceiver]. En cas de succès, il a déjà remplacé l'appli. */
    internal fun onStatus(intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        // Abandonner une vieille session la fait répondre aussi.
        if (intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != session || status == PackageInstaller.STATUS_SUCCESS) return
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            // Sur Android 13, la version typée du système lève parfois une exception.
            val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
            stage = if (confirm == null) Stage.Failed(Trouble.UNKNOWN) else Stage.Confirming(confirm)
            return
        }
        Log.w("Astre", "Installation refusée ($status) : ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
        val verification = PackageInstaller.EXTRA_DEVELOPER_VERIFICATION_FAILURE_REASON
        fail(troubleOf(status, if (intent.hasExtra(verification)) intent.getIntExtra(verification, 0) else null))
    }

    /** L'empreinte dans le nom : un fichier republié sous le même numéro ne reprend pas l'ancien. */
    private fun file(release: Release) = File(folder, "Astre-${release.version}-${release.apk?.sha256?.take(12) ?: release.apk?.size}.apk")

    companion object {
        private var shared: Updater? = null

        /** Le même pour l'écran et pour les réponses du système. Sur le fil principal. */
        fun of(context: Context) = shared ?: Updater(context.applicationContext).also { shared = it }
    }
}
