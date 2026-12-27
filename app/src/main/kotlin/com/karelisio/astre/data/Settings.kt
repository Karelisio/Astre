package com.karelisio.astre.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.karelisio.astre.astro.Place
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Lieu d'observation choisi. `measured` : vrai s'il vient de la position du téléphone, faux si c'est une ville choisie. */
data class Spot(val name: String, val place: Place, val measured: Boolean)

/** Ce que le ciel peut montrer ou cacher. */
enum class Layer { LINES, NAMES, MILKY_WAY, LAND, CARDINALS, STATION }

/** Réaction du ciel au téléphone (`pace`, vivacité du lissage) et au doigt (`reach`, chemin du ciel pour celui du doigt). */
enum class Feel(val pace: Float, val reach: Float) { CALM(.4f, .6f), NORMAL(1f, 1f), LIVELY(2.5f, 1.6f) }

/**
 * `spot` : dernier lieu choisi, null tant qu'il n'y en a pas. `alerts` : prévenir des passages de l'ISS, sauf si les nuages prévus
 * dépassent `cloudLimit` pour cent du ciel. `handled` : début du dernier passage traité, annoncé ou non. `aligned` : l'aide de la vue
 * caméra a servi. `hidden` : couches cachées. `welcomed` : l'accueil est fait, ou inutile. `seen` : dernière version ouverte.
 * `postponed` : mise à jour remise à plus tard, à `postponedAt`.
 */
data class Settings(
    val spot: Spot?, val redNight: Boolean, val alerts: Boolean = false, val cloudLimit: Int = 40, val handled: Long = 0, val aligned: Boolean = false,
    val hidden: Set<Layer> = emptySet(), val follow: Feel = Feel.NORMAL, val drag: Feel = Feel.NORMAL, val vibrate: Boolean = true, val frames: Boolean = false,
    val welcomed: Boolean = false, val seen: String? = null, val postponed: String? = null, val postponedAt: Long = 0,
)

internal val Context.store by preferencesDataStore("reglages", ReplaceFileCorruptionHandler { emptyPreferences() })

private val NAME = stringPreferencesKey("lieu_nom")
private val LATITUDE = doublePreferencesKey("lieu_latitude")
private val LONGITUDE = doublePreferencesKey("lieu_longitude")
private val MEASURED = booleanPreferencesKey("lieu_mesure")
private val RED_NIGHT = booleanPreferencesKey("nuit_rouge")
private val ALERTS = booleanPreferencesKey("alertes")
private val CLOUD_LIMIT = intPreferencesKey("alertes_nuages")
private val HANDLED = longPreferencesKey("alertes_dernier")
private val ALIGNED = booleanPreferencesKey("camera_aide_vue")
private val HIDDEN = stringSetPreferencesKey("couches_cachees")
private val FOLLOW = stringPreferencesKey("suivi")
private val DRAG = stringPreferencesKey("glisser")
private val VIBRATE = booleanPreferencesKey("vibrations")
private val FRAMES = booleanPreferencesKey("compteur_images")
private val WELCOMED = booleanPreferencesKey("accueil_fait")
private val SEEN = stringPreferencesKey("version_ouverte")
private val POSTPONED = stringPreferencesKey("maj_plus_tard")
private val POSTPONED_AT = longPreferencesKey("maj_plus_tard_le")

/** Réglages gardés sur le téléphone. Pour en ajouter un : une clé, un champ de [Settings] et une fonction d'écriture. */
class SettingsStore(context: Context) {
    private val store = context.applicationContext.store

    val settings: Flow<Settings> = store.data.map {
        val name = it[NAME]
        val latitude = it[LATITUDE]
        val longitude = it[LONGITUDE]
        val spot = if (name == null || latitude == null || longitude == null) null else Spot(name, Place(latitude, longitude), it[MEASURED] == true)
        fun feel(key: Preferences.Key<String>) = Feel.entries.find { feel -> feel.name == it[key] } ?: Feel.NORMAL
        Settings(
            spot, it[RED_NIGHT] == true, it[ALERTS] == true, it[CLOUD_LIMIT] ?: 40, it[HANDLED] ?: 0, it[ALIGNED] == true,
            it[HIDDEN].orEmpty().let { names -> Layer.entries.filterTo(HashSet()) { layer -> layer.name in names } }, feel(FOLLOW), feel(DRAG), it[VIBRATE] != false, it[FRAMES] == true,
            // Qui a déjà choisi son lieu connaît l'appli : l'accueil ne l'arrête pas.
            it[WELCOMED] == true || spot != null, it[SEEN], it[POSTPONED], it[POSTPONED_AT] ?: 0,
        )
    }

    suspend fun setSpot(spot: Spot) {
        store.edit {
            it[NAME] = spot.name
            it[LATITUDE] = spot.place.latitude
            it[LONGITUDE] = spot.place.longitude
            it[MEASURED] = spot.measured
        }
    }

    suspend fun setRedNight(on: Boolean) {
        store.edit { it[RED_NIGHT] = on }
    }

    suspend fun setAlerts(on: Boolean) {
        store.edit { it[ALERTS] = on }
    }

    suspend fun setCloudLimit(percent: Int) {
        store.edit { it[CLOUD_LIMIT] = percent }
    }

    /** Réserve le passage qui commence à `start`. Faux si un passage à moins de `apart` l'est déjà. */
    suspend fun claim(start: Long, apart: Long): Boolean {
        var free = false
        store.edit {
            free = abs((it[HANDLED] ?: 0) - start) >= apart
            if (free) it[HANDLED] = start
        }
        return free
    }

    suspend fun setAligned() {
        store.edit { it[ALIGNED] = true }
    }

    suspend fun setLayer(layer: Layer, on: Boolean) {
        store.edit { it[HIDDEN] = if (on) it[HIDDEN].orEmpty() - layer.name else it[HIDDEN].orEmpty() + layer.name }
    }

    suspend fun setFollow(feel: Feel) {
        store.edit { it[FOLLOW] = feel.name }
    }

    suspend fun setDrag(feel: Feel) {
        store.edit { it[DRAG] = feel.name }
    }

    suspend fun setVibrate(on: Boolean) {
        store.edit { it[VIBRATE] = on }
    }

    suspend fun setFrames(on: Boolean) {
        store.edit { it[FRAMES] = on }
    }

    suspend fun setWelcomed() {
        store.edit { it[WELCOMED] = true }
    }

    suspend fun setSeen(version: String) {
        store.edit { it[SEEN] = version }
    }

    suspend fun postpone(version: String, now: Long) {
        store.edit {
            it[POSTPONED] = version
            it[POSTPONED_AT] = now
        }
    }
}
