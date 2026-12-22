package es.jpe.seriesly.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import es.jpe.seriesly.domain.model.AppearanceMode
import es.jpe.seriesly.domain.model.ThemePaletteId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val PALETTE_ID = stringPreferencesKey("theme_palette_id")
        val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
    }

    val paletteIdFlow: Flow<ThemePaletteId> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.PALETTE_ID]
        ThemePaletteId.fromRaw(raw)
    }

    val appearanceModeFlow: Flow<AppearanceMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.APPEARANCE_MODE]
        AppearanceMode.fromRaw(raw)
    }

    suspend fun setPaletteId(paletteId: ThemePaletteId) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PALETTE_ID] = paletteId.name
        }
    }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APPEARANCE_MODE] = mode.name
        }
    }
}
