package com.karelisio.astre.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.karelisio.astre.R

/** Une autorisation. `permission` : null si elle se donne dans les réglages du téléphone. `title` et `text` : à l'accueil. */
enum class Access(@param:StringRes val label: Int, @param:StringRes val use: Int, @param:StringRes val title: Int, @param:StringRes val text: Int, val permission: String? = null) {
    PLACE(R.string.access_place, R.string.access_place_use, R.string.place_missing_title, R.string.access_place_text, Manifest.permission.ACCESS_COARSE_LOCATION),
    NOTIFICATIONS(R.string.access_notifications, R.string.access_notifications_use, R.string.access_notifications_title, R.string.access_notifications_text, Manifest.permission.POST_NOTIFICATIONS),
    CAMERA(R.string.access_camera, R.string.access_camera_use, R.string.access_camera_title, R.string.access_camera_text, Manifest.permission.CAMERA),
    EXACT(R.string.access_exact, R.string.access_exact_use, R.string.access_exact_title, R.string.access_exact_text),
    BATTERY(R.string.access_battery, R.string.access_battery_use, R.string.access_battery_title, R.string.access_battery_text),
    INSTALL(R.string.access_install, R.string.access_install_use, R.string.access_install_title, R.string.access_install_text);

    fun isGranted(context: Context): Boolean = when (this) {
        // Les notifications se coupent aussi sans retirer l'autorisation.
        NOTIFICATIONS -> context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        EXACT -> context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        BATTERY -> context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
        INSTALL -> context.packageManager.canRequestPackageInstalls()
        else -> context.checkSelfPermission(permission!!) == PackageManager.PERMISSION_GRANTED
    }

    /** L'écran du téléphone où la donner, ou la retirer. */
    @SuppressLint("BatteryLife") // règle du Play Store, où l'appli n'est pas ; et une alerte ratée ne sert à rien
    fun settings(context: Context): Intent = when (this) {
        NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        EXACT -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, context.ownUri())
        BATTERY -> if (isGranted(context)) Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) else Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, context.ownUri())
        INSTALL -> Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, context.ownUri())
        else -> context.appSettings()
    }
}

private fun Context.ownUri() = Uri.fromParts("package", packageName, null)

/** La page d'Astre dans les réglages du téléphone. */
internal fun Context.appSettings() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, ownUri())

/** Ouvre un écran de réglages, ou celui de l'appli si ce téléphone ne le connaît pas. */
internal fun Context.show(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Log.w("Astre", "Écran de réglages absent", e)
        startActivity(appSettings())
    }
}

/** MagicOS et EMUI coupent l'arrière-plan, sans que rien ne permette de le savoir. */
internal fun cutsBackground() = Build.MANUFACTURER.lowercase() in listOf("honor", "huawei")

/** Le système a répondu seul, sans rien montrer : la question ne sera plus posée. Une demande refermée d'un geste, elle, prend du temps. `since` : l'heure de la demande. */
internal fun Activity?.refusesForGood(permission: String, since: Long) =
    this?.shouldShowRequestPermissionRationale(permission) != true && SystemClock.elapsedRealtime() - since < 300

/** `blocked` : le système ne pose plus la question. `ask` : demande, ou ouvre les réglages. */
internal class Accesses(val granted: Set<Access>, val blocked: Set<Access>, val ask: (Access) -> Unit)

/** L'état réel des autorisations, relu à chaque retour dans l'appli. `onGranted` : celle qu'on vient de demander est accordée. */
@Composable
internal fun rememberAccesses(onGranted: (Access) -> Unit = {}): Accesses {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val report by rememberUpdatedState(onGranted)
    fun read() = Access.entries.filterTo(HashSet()) { it.isGranted(context) }
    var granted by remember { mutableStateOf<Set<Access>>(read()) }
    var blocked by remember { mutableStateOf<Set<Access>>(emptySet()) }
    var asked by rememberSaveable { mutableStateOf<Access?>(null) }
    var since by remember { mutableLongStateOf(0) }
    fun refresh() {
        val now = read()
        granted = now
        // Pas seulement les nouvelles : l'appli a pu être tuée pendant qu'on était dans les réglages.
        asked?.takeIf { it in now }?.let {
            asked = null
            report(it)
        }
    }
    val request = rememberLauncherForActivityResult(RequestPermission()) { yes ->
        val access = asked
        if (!yes && access?.permission != null && activity.refusesForGood(access.permission, since)) blocked += access
        refresh()
    }
    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose {}
    }
    return Accesses(granted, blocked) {
        asked = it.takeIf { it !in granted }
        since = SystemClock.elapsedRealtime()
        if (it.permission != null && it !in granted && it !in blocked) request.launch(it.permission) else context.show(it.settings(context))
    }
}
