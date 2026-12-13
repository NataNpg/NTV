package app.ntv.player.core.data

import app.ntv.player.core.model.Catalog
import app.ntv.player.core.model.EpgProgram
import app.ntv.player.core.model.PlaylistConfig
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface CatalogState {
    data object Idle : CatalogState
    data object Loading : CatalogState
    data class Ready(val catalog: Catalog) : CatalogState
    data class Error(val message: String) : CatalogState
}

class CatalogRepository(
    private val xtream: XtreamApi,
    private val client: OkHttpClient,
) {
    private val _state = MutableStateFlow<CatalogState>(CatalogState.Idle)
    val state: StateFlow<CatalogState> = _state.asStateFlow()

    private val _epg = MutableStateFlow<Map<String, List<EpgProgram>>>(emptyMap())
    val epg: StateFlow<Map<String, List<EpgProgram>>> = _epg.asStateFlow()

    private val mutex = Mutex()
    var config: PlaylistConfig? = null
        private set

    val adultUnlocked = MutableStateFlow(false)

    suspend fun load(config: PlaylistConfig) = mutex.withLock {
        this.config = config
        _state.value = CatalogState.Loading
        _epg.value = emptyMap()
        try {
            val catalog = when (config) {
                is PlaylistConfig.Xtream -> loadXtream(config)
                is PlaylistConfig.M3u -> loadM3u(config)
            }
            _state.value = CatalogState.Ready(catalog)
            if (config is PlaylistConfig.M3u) {
                runCatching { enrichM3u(config, catalog) }
                    .onFailure { android.util.Log.w("NTV", "Metadados do provedor indisponíveis", it) }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("NTV", "Falha ao carregar catálogo", e)
            _state.value = CatalogState.Error(friendlyError(e))
        } catch (e: OutOfMemoryError) {
            android.util.Log.e("NTV", "OOM ao carregar catálogo", e)
            _state.value = CatalogState.Error("Memória insuficiente para carregar esta lista neste aparelho.")
        }
    }

    suspend fun refresh() {
        config?.let { load(it) }
    }

    private fun friendlyError(e: Exception): String = when {
        e is XtreamApi.XtreamException -> e.message ?: "Falha no provedor"
        e is java.net.UnknownHostException -> "O endereço do servidor não foi encontrado. Verifique a URL e a internet."
        e is java.net.ConnectException || e is java.net.SocketTimeoutException -> "O servidor não respondeu. Tente de novo em alguns minutos."
        e is javax.net.ssl.SSLException -> "Falha de conexão segura (HTTPS) com o servidor."
        else -> "Falha de conexão. Verifique a internet e tente novamente."
    }

    private suspend fun loadXtream(cfg: PlaylistConfig.Xtream): Catalog {
        xtream.authenticate(cfg)
        val liveCats = xtream.liveCategories(cfg)
        val vodCats = xtream.vodCategories(cfg)
        val seriesCats = xtream.seriesCategories(cfg)
        val channels = xtream.liveStreams(cfg)
        val movies = xtream.vodStreams(cfg)
        val series = xtream.seriesList(cfg)
        if (channels.isEmpty() && movies.isEmpty() && series.isEmpty()) {
            throw XtreamApi.XtreamException("O provedor não retornou nenhum conteúdo para esta conta.")
        }
        return Catalog(channels, movies, series, liveCats + vodCats + seriesCats, System.currentTimeMillis())
    }

    private suspend fun loadM3u(cfg: PlaylistConfig.M3u): Catalog = withContext(Dispatchers.IO) {
        val result = fetchStream(cfg.url).use { M3uParser.parse(it.bufferedReader()) }
        if (result.channels.isEmpty() && result.movies.isEmpty() && result.series.isEmpty()) {
            throw XtreamApi.XtreamException("A lista M3U não contém entradas válidas (#EXTINF).")
        }
        val epgUrl = cfg.epgUrl ?: result.epgUrl
        if (epgUrl != null && result.channels.isNotEmpty()) {
            runCatching {
                val ids = result.channels.mapNotNull { it.epgId }.toSet()
                if (ids.isNotEmpty()) {
                    fetchStream(epgUrl).use { input ->
                        _epg.value = XmltvParser.parse(input, ids)
                    }
                }
            }
        }
        Catalog(result.channels, result.movies, result.series, result.categories, System.currentTimeMillis())
    }

    private suspend fun enrichM3u(cfg: PlaylistConfig.M3u, catalog: Catalog) {
        val api = cfg.providerApi() ?: return
        val seriesIdx = runCatching { xtream.seriesIndex(api) }.getOrNull()
        val vodIdx = runCatching { xtream.vodIndex(api) }.getOrNull()
        if (seriesIdx == null && vodIdx == null) return
        val series = catalog.series.map { s ->
            val m = seriesIdx?.get(normalizeTitle(s.name)) ?: return@map s
            s.copy(
                poster = m.cover ?: s.poster,
                plot = m.plot ?: s.plot,
                year = m.year ?: s.year,
                rating = m.rating ?: s.rating,
                backdrop = m.backdrop ?: s.backdrop,
                providerId = m.seriesId,
            )
        }
        val movies = catalog.movies.map { mv ->
            val m = mv.providerId?.let { vodIdx?.get(it) } ?: return@map mv
            mv.copy(
                poster = mv.poster ?: m.poster,
                rating = mv.rating ?: m.rating,
                addedAt = if (mv.addedAt > 0) mv.addedAt else m.addedAt,
            )
        }
        _state.value = CatalogState.Ready(catalog.copy(movies = movies, series = series))
    }

    private fun fetchStream(url: String): java.io.InputStream {
        val resp = client.newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
            .newCall(Request.Builder().url(url).header("User-Agent", "NTV/1.0").build())
            .execute()
        if (!resp.isSuccessful) {
            resp.close()
            throw XtreamApi.XtreamException("HTTP ${resp.code} ao baixar a lista")
        }
        return resp.body!!.byteStream()
    }

    suspend fun epgNow(channelId: String): List<EpgProgram> {
        _epg.value[channelId]?.let { return it }
        val cfg = config
        if (cfg is PlaylistConfig.Xtream) {
            runCatching {
                val list = xtream.shortEpg(cfg, channelId)
                _epg.value = _epg.value + (channelId to list)
                return list
            }
        }
        return emptyList()
    }

    suspend fun connectionTest(): List<Pair<String, Boolean>> = withContext(Dispatchers.IO) {
        val results = mutableListOf<Pair<String, Boolean>>()
        val cfg = config ?: return@withContext listOf("Lista configurada" to false)
        results += "Lista configurada" to true
        when (cfg) {
            is PlaylistConfig.Xtream -> {
                results += "Autenticação no provedor" to runCatching { xtream.authenticate(cfg) }.isSuccess
                val state = _state.value
                results += "Catálogo carregado" to (state is CatalogState.Ready)
            }
            is PlaylistConfig.M3u -> {
                results += "Download da lista" to runCatching { fetchStream(cfg.url).close() }.isSuccess
                results += "Catálogo carregado" to (_state.value is CatalogState.Ready)
            }
        }
        results
    }
}

internal fun PlaylistConfig.providerApi(): PlaylistConfig.Xtream? = when (this) {
    is PlaylistConfig.Xtream -> this
    is PlaylistConfig.M3u -> {
        val uri = runCatching { java.net.URI(url) }.getOrNull()
        val host = uri?.host
        if (uri == null || host == null) null else {
            val q = (uri.rawQuery ?: "").split('&').mapNotNull { part ->
                val k = part.substringBefore('=').lowercase()
                val v = part.substringAfter('=', "")
                if (k.isBlank() || v.isBlank()) null else k to v
            }.toMap()
            val user = q["username"] ?: q["user"]
            val pass = q["password"] ?: q["pass"]
            if (user == null || pass == null) null
            else PlaylistConfig.Xtream(
                name,
                "${uri.scheme ?: "http"}://$host${if (uri.port > 0) ":${uri.port}" else ""}",
                user,
                pass,
            )
        }
    }
}