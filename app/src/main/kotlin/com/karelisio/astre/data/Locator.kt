package com.karelisio.astre.data

import android.Manifest
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.annotation.RequiresPermission
import com.karelisio.astre.astro.Place
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

private const val FRESH = 3_600_000L // une heure : le ciel ne change pas à quelques kilomètres près
private const val PATIENCE = 15_000L

/** Position approximative du téléphone, ou null si elle est désactivée ou introuvable en 15 secondes. */
@RequiresPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
suspend fun locate(context: Context): Place? {
    val manager = context.getSystemService(LocationManager::class.java)
    val providers = manager.getProviders(true)
    val known = providers.mapNotNull(manager::getLastKnownLocation).maxByOrNull { it.time }
    val location = if (known != null && System.currentTimeMillis() - known.time < FRESH) known else {
        val provider = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).firstOrNull { it in providers }
        provider?.let { withTimeoutOrNull(PATIENCE) { manager.current(it, context) } } ?: known
    }
    return location?.let { Place(it.latitude, it.longitude) }
}

@RequiresPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
private suspend fun LocationManager.current(provider: String, context: Context): Location? = suspendCancellableCoroutine { waiting ->
    val signal = CancellationSignal()
    waiting.invokeOnCancellation { signal.cancel() }
    getCurrentLocation(provider, signal, context.mainExecutor) { waiting.resume(it) }
}
