package app.ntv.player.core.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.ntv.player.core.model.PlaylistConfig
import app.ntv.player.core.model.Settings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "ntv.settings")

class Prefs(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val playlistKey = stringPreferencesKey("playlist")
    private val settingsKey = stringPreferencesKey("settings")
    private val profileKey = stringPreferencesKey("active_profile")

    val playlist: Flow<PlaylistConfig?> = context.dataStore.data.map { p ->
        p[playlistKey]?.let { runCatching { json.decodeFromString<PlaylistConfig>(it) }.getOrNull() }
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        p[settingsKey]?.let { runCatching { json.decodeFromString<Settings>(it) }.getOrNull() } ?: Settings()
    }

    val activeProfileId: Flow<String?> = context.dataStore.data.map { it[profileKey] }

    suspend fun setPlaylist(config: PlaylistConfig?) {
        context.dataStore.edit { p ->
            if (config == null) p.remove(playlistKey) else p[playlistKey] = json.encodeToString(config)
        }
    }

    suspend fun setSettings(settings: Settings) {
        context.dataStore.edit { it[settingsKey] = json.encodeToString(settings) }
    }

    suspend fun setActiveProfile(id: String?) {
        context.dataStore.edit { p ->
            if (id == null) p.remove(profileKey) else p[profileKey] = id
        }
    }
}