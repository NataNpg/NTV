package app.ntv.player.core.data

import android.content.Context
import app.ntv.player.core.model.Profile
import app.ntv.player.core.model.ProfileLibrary
import app.ntv.player.core.model.ProgressEntry
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class LibraryStore(context: Context) {
    private val dir = File(context.filesDir, "library").apply { mkdirs() }
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()

    private val _profiles = MutableStateFlow<List<Profile>>(emptyList())
    val profiles: StateFlow<List<Profile>> = _profiles.asStateFlow()

    private val _library = MutableStateFlow(ProfileLibrary())
    val library: StateFlow<ProfileLibrary> = _library.asStateFlow()

    private var activeId: String? = null

    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val profilesFile = File(dir, "profiles.json")
            val list = if (profilesFile.exists()) {
                runCatching { json.decodeFromString<List<Profile>>(profilesFile.readText()) }.getOrDefault(emptyList())
            } else emptyList()
            val final = if (list.isEmpty()) listOf(Profile("main", "Principal", 0)) else list
            _profiles.value = final
            if (final.none { it.id == activeId }) activeId = final.first().id
            loadLibraryLocked()
        }
    }

    suspend fun setActiveProfile(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            activeId = id
            loadLibraryLocked()
        }
    }

    private fun loadLibraryLocked() {
        val f = File(dir, "${activeId ?: "main"}.json")
        _library.value = if (f.exists()) {
            runCatching { json.decodeFromString<ProfileLibrary>(f.readText()) }.getOrDefault(ProfileLibrary())
        } else ProfileLibrary()
    }

    private fun persistLocked() {
        File(dir, "profiles.json").writeText(json.encodeToString(_profiles.value))
        File(dir, "${activeId ?: "main"}.json").writeText(json.encodeToString(_library.value))
    }

    suspend fun addProfile(name: String, kids: Boolean) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val id = "p" + System.currentTimeMillis().toString(36)
            _profiles.value = _profiles.value + Profile(id, name, _profiles.value.size % 6, kids)
            persistLocked()
        }
    }

    suspend fun removeProfile(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (_profiles.value.size <= 1) return@withLock
            _profiles.value = _profiles.value.filterNot { it.id == id }
            File(dir, "$id.json").delete()
            if (activeId == id) activeId = _profiles.value.first().id
            loadLibraryLocked()
            persistLocked()
        }
    }

    suspend fun toggleFavorite(key: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val fav = _library.value.favorites
            _library.value = _library.value.copy(favorites = if (key in fav) fav - key else fav + key)
            persistLocked()
        }
    }

    suspend fun saveProgress(entry: ProgressEntry) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val lib = _library.value
            val history = (listOf(entry.key) + lib.history.filterNot { it == entry.key }).take(200)
            _library.value = lib.copy(progress = lib.progress + (entry.key to entry), history = history)
            persistLocked()
        }
    }

    suspend fun clearProgress() = withContext(Dispatchers.IO) {
        mutex.withLock {
            _library.value = _library.value.copy(progress = emptyMap(), history = emptyList())
            persistLocked()
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        mutex.withLock {
            _library.value = ProfileLibrary()
            persistLocked()
        }
    }
}