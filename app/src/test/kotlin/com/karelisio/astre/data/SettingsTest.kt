package com.karelisio.astre.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.karelisio.astre.astro.Place
import com.karelisio.astre.update.Updater
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SettingsTest {
    private val app = RuntimeEnvironment.getApplication()
    private val store = SettingsStore(app)
    private fun now() = runBlocking { store.settings.first() }

    /** Les clés de la 0.3.0, écrites comme elle les écrivait. */
    @Test
    fun `les anciens reglages restent, les nouveaux prennent leur valeur d'origine`() = runBlocking {
        app.store.edit {
            it.clear()
            it[stringPreferencesKey("lieu_nom")] = "Lyon"
            it[doublePreferencesKey("lieu_latitude")] = 45.75
            it[doublePreferencesKey("lieu_longitude")] = 4.85
            it[booleanPreferencesKey("nuit_rouge")] = true
            it[booleanPreferencesKey("alertes")] = true
            it[intPreferencesKey("alertes_nuages")] = 70
        }
        assertEquals(Settings(Spot("Lyon", Place(45.75, 4.85), false), true, true, 70, welcomed = true), now())
        app.store.edit { it.clear() }
        assertFalse(now().welcomed)
        // Une valeur d'une autre version ne casse rien.
        app.store.edit { it[stringPreferencesKey("suivi")] = "INCONNU" }
        assertEquals(Feel.NORMAL, now().follow)
    }

    @Test
    fun `chaque nouveau reglage se retient`() = runBlocking {
        app.store.edit { it.clear() }
        store.setLayer(Layer.LAND, false)
        store.setLayer(Layer.NAMES, false)
        store.setLayer(Layer.LAND, true)
        store.setFollow(Feel.CALM)
        store.setDrag(Feel.LIVELY)
        store.setVibrate(false)
        store.setFrames(true)
        store.setWelcomed()
        store.postpone("0.5.0", 12)
        assertEquals(Settings(null, false, hidden = setOf(Layer.NAMES), follow = Feel.CALM, drag = Feel.LIVELY, vibrate = false, frames = true, welcomed = true, postponed = "0.5.0", postponedAt = 12), now())
    }

    @Test
    fun `le mot d'apres mise a jour ne vient qu'une fois`() = runBlocking {
        app.store.edit { it.clear() }
        Updater(app).run {
            start()
            assertNull("première installation", news)
        }
        store.setSeen("0.0.1")
        Updater(app).run {
            start()
            assertEquals(current, news?.version)
            newsSeen()
            assertNull(news)
        }
        Updater(app).run {
            start()
            assertNull(news)
        }
        assertTrue(now().seen != "0.0.1")
    }
}
