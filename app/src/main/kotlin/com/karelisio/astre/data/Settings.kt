package com.karelisio.astre.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.karelisio.astre.astro.Place
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Lieu d'observation choisi. `measured` : vrai s'il vient de la position du téléphone, faux si c'est une ville choisie. */
data class Spot(val name: String, val place: Place, val measured: Boolean)

/** `spot` : dernier lieu choisi, null tant qu'il n'y en a pas. */
data class Settings(val spot: Spot?, val redNight: Boolean)

private val Context.store by preferencesDataStore("reglages", ReplaceFileCorruptionHandler { emptyPreferences() })

private val NAME = stringPreferencesKey("lieu_nom")
private val LATITUDE = doublePreferencesKey("lieu_latitude")
private val LONGITUDE = doublePreferencesKey("lieu_longitude")
private val MEASURED = booleanPreferencesKey("lieu_mesure")
private val RED_NIGHT = booleanPreferencesKey("nuit_rouge")

/** Réglages gardés sur le téléphone. Pour en ajouter un : une clé, un champ de [Settings] et une fonction d'écriture. */
class SettingsStore(context: Context) {
    private val store = context.applicationContext.store

    val settings: Flow<Settings> = store.data.map {
        val name = it[NAME]
        val latitude = it[LATITUDE]
        val longitude = it[LONGITUDE]
        Settings(
            if (name == null || latitude == null || longitude == null) null else Spot(name, Place(latitude, longitude), it[MEASURED] == true),
            it[RED_NIGHT] == true,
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
}
