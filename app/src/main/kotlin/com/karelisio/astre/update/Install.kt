package com.karelisio.astre.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import com.karelisio.astre.R
import java.io.File

/** Pourquoi la mise à jour s'est arrêtée. `retry` : recommencer peut suffire. */
enum class Trouble(@param:StringRes val text: Int, val retry: Boolean = true) {
    OFFLINE(R.string.update_offline),
    REFUSED(R.string.update_refused),
    SPACE(R.string.update_space),
    DAMAGED(R.string.update_damaged),
    FOREIGN(R.string.update_foreign, retry = false),
    OLDER(R.string.update_older, retry = false),
    CANCELLED(R.string.update_cancelled),
    BLOCKED(R.string.update_blocked),
    INCOMPATIBLE(R.string.update_incompatible, retry = false),
    UNVERIFIED(R.string.update_unverified, retry = false),
    UNVERIFIED_OFFLINE(R.string.update_unverified_offline),
    UNKNOWN(R.string.update_unknown),
}

private const val SIGNATURES = PackageManager.GET_SIGNING_CERTIFICATES

/** Ce fichier peut-il remplacer l'appli installée ? Null si oui. */
internal fun vet(context: Context, file: File): Trouble? {
    val packages = context.packageManager
    return vet(packages.getPackageInfo(context.packageName, SIGNATURES), packages.getPackageArchiveInfo(file.path, SIGNATURES))
}

internal fun vet(mine: PackageInfo, theirs: PackageInfo?): Trouble? {
    if (theirs == null) return Trouble.DAMAGED
    val keys = theirs.signingInfo?.apkContentsSigners?.toSet()
    return when {
        theirs.packageName != mine.packageName || keys.isNullOrEmpty() || keys != mine.signingInfo?.apkContentsSigners?.toSet() -> Trouble.FOREIGN
        theirs.longVersionCode <= mine.longVersionCode -> Trouble.OLDER
        else -> null
    }
}

/** Confie le fichier au système, qui répond à [UpdateReceiver]. `onSession` reçoit le numéro de la session, avant toute réponse. */
internal fun install(context: Context, file: File, onSession: (Int) -> Unit) {
    val installer = context.packageManager.packageInstaller
    dropSessions(context)
    val parameters = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
        setAppPackageName(context.packageName)
        setSize(file.length())
        // Une fois Astre installée par elle-même, Android peut se passer de demander. Sinon, il demande.
        setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
    }
    val id = installer.createSession(parameters)
    onSession(id)
    try {
        installer.openSession(id).use { session ->
            session.openWrite("astre.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            // Modifiable : le système y écrit son résultat.
            val answer = PendingIntent.getBroadcast(context, id, Intent(context, UpdateReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            session.commit(answer.intentSender)
        }
    } catch (e: Exception) {
        installer.abandonSession(id)
        throw e
    }
}

/** Oublie les installations restées en plan. */
internal fun dropSessions(context: Context) {
    val installer = context.packageManager.packageInstaller
    for (session in installer.mySessions) try {
        installer.abandonSession(session.sessionId)
    } catch (_: SecurityException) {
        // Finie entre-temps.
    }
}

/** `unverified` : ce que dit la vérification des développeurs d'Android, null si elle n'y est pour rien. */
internal fun troubleOf(status: Int, unverified: Int?): Trouble = when {
    unverified == PackageInstaller.DEVELOPER_VERIFICATION_FAILED_REASON_NETWORK_UNAVAILABLE -> Trouble.UNVERIFIED_OFFLINE
    unverified != null -> Trouble.UNVERIFIED
    status == PackageInstaller.STATUS_FAILURE_ABORTED -> Trouble.CANCELLED
    status == PackageInstaller.STATUS_FAILURE_BLOCKED -> Trouble.BLOCKED
    status == PackageInstaller.STATUS_FAILURE_STORAGE -> Trouble.SPACE
    status == PackageInstaller.STATUS_FAILURE_INVALID -> Trouble.DAMAGED
    status == PackageInstaller.STATUS_FAILURE_CONFLICT || status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> Trouble.INCOMPATIBLE
    else -> Trouble.UNKNOWN
}

/** La réponse du système à une installation. Non exporté : lui seul y accède, par notre PendingIntent. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Updater.of(context).onStatus(intent)
}
