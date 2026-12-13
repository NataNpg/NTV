package app.ntv.player.core.data

import app.ntv.player.core.model.Category
import app.ntv.player.core.model.Channel
import app.ntv.player.core.model.ContentKind
import app.ntv.player.core.model.EpgProgram
import app.ntv.player.core.model.Episode
import app.ntv.player.core.model.Movie
import app.ntv.player.core.model.PlaylistConfig
import app.ntv.player.core.model.Season
import app.ntv.player.core.model.Series
import android.util.Base64
import android.util.JsonReader
import android.util.JsonToken
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

private val NAME_YEAR_REGEX = Regex("\\((\\d{4})\\)")

class XtreamApi(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    class XtreamException(message: String) : Exception(message)

    private fun normalizeServer(raw: String): String {
        var s = raw.trim()
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://$s"
        s = s.substringBefore("/player_api.php").substringBefore("/get.php").substringBefore("/xmltv.php")
        return s.trimEnd('/')
    }

    private fun apiBase(cfg: PlaylistConfig.Xtream) =
        "${normalizeServer(cfg.server)}/player_api.php?username=${cfg.username}&password=${cfg.password}"

    fun liveUrl(cfg: PlaylistConfig.Xtream, streamId: String) =
        "${normalizeServer(cfg.server)}/live/${cfg.username}/${cfg.password}/$streamId.m3u8"

    fun movieUrl(cfg: PlaylistConfig.Xtream, streamId: String, ext: String) =
        "${normalizeServer(cfg.server)}/movie/${cfg.username}/${cfg.password}/$streamId.$ext"

    fun seriesUrl(cfg: PlaylistConfig.Xtream, episodeId: String, ext: String) =
        "${normalizeServer(cfg.server)}/series/${cfg.username}/${cfg.password}/$episodeId.$ext"

    fun xmltvUrl(cfg: PlaylistConfig.Xtream) =
        "${normalizeServer(cfg.server)}/xmltv.php?username=${cfg.username}&password=${cfg.password}"

    @OptIn(ExperimentalSerializationApi::class)
    private suspend fun api(cfg: PlaylistConfig.Xtream, action: String, vararg params: Pair<String, String>): JsonElement = withContext(Dispatchers.IO) {
        val extra = params.joinToString("") { "&${it.first}=${it.second}" }
        val resp = client.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
            .newCall(Request.Builder().url(apiBase(cfg) + "&action=$action" + extra).header("User-Agent", "NTV/1.0").build())
            .execute()
        resp.use {
            if (!it.isSuccessful) throw XtreamException("HTTP ${it.code}")
            val body = it.body ?: throw XtreamException("Resposta vazia")
            json.decodeFromStream<JsonElement>(body.byteStream())
        }
    }

    suspend fun userInfo(cfg: PlaylistConfig.Xtream): JsonObject {
        val obj = api(cfg, "") as? JsonObject ?: throw XtreamException("Servidor não respondeu como Xtream Codes")
        return obj["user_info"]?.jsonObject ?: throw XtreamException("Servidor não respondeu como Xtream Codes")
    }

    suspend fun authenticate(cfg: PlaylistConfig.Xtream): String {
        val userInfo = userInfo(cfg)
        val auth = userInfo["auth"]?.jsonPrimitive?.intOrNull
        if (auth != 1) throw XtreamException("Usuário ou senha inválidos")
        val status = userInfo["status"]?.jsonPrimitive?.contentOrNull ?: "Active"
        if (status.equals("Banned", true) || status.equals("Disabled", true)) {
            throw XtreamException("Conta $status no provedor")
        }
        return status
    }

    data class Account(val status: String, val expDate: Long?)

    suspend fun account(cfg: PlaylistConfig.Xtream): Account {
        val u = userInfo(cfg)
        return Account(
            status = u["status"]?.jsonPrimitive?.contentOrNull ?: "Active",
            expDate = u["exp_date"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()?.takeIf { it > 0 },
        )
    }

    private fun categories(el: JsonElement, kind: ContentKind): List<Category> =
        (el as? JsonArray ?: JsonArray(emptyList())).mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val id = o["category_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val name = o["category_name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            Category(id, name, kind)
        }

    suspend fun liveCategories(cfg: PlaylistConfig.Xtream) = categories(api(cfg, "get_live_categories"), ContentKind.LIVE)
    suspend fun vodCategories(cfg: PlaylistConfig.Xtream) = categories(api(cfg, "get_vod_categories"), ContentKind.MOVIE)
    suspend fun seriesCategories(cfg: PlaylistConfig.Xtream) = categories(api(cfg, "get_series_categories"), ContentKind.SERIES)

    suspend fun liveStreams(cfg: PlaylistConfig.Xtream): List<Channel> {
        val arr = api(cfg, "get_live_streams") as? JsonArray ?: return emptyList()
        return arr.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val id = o["stream_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            Channel(
                id = id,
                num = o["num"]?.jsonPrimitive?.intOrNull ?: 0,
                name = o["name"]?.jsonPrimitive?.contentOrNull ?: "Canal $id",
                logo = o["stream_icon"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                categoryId = o["category_id"]?.jsonPrimitive?.contentOrNull ?: "",
                streamUrl = liveUrl(cfg, id),
                epgId = o["epg_channel_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
            )
        }
    }

    suspend fun vodStreams(cfg: PlaylistConfig.Xtream): List<Movie> {
        val arr = api(cfg, "get_vod_streams") as? JsonArray ?: return emptyList()
        return arr.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val id = o["stream_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val ext = o["container_extension"]?.jsonPrimitive?.contentOrNull ?: "mp4"
            val name = o["name"]?.jsonPrimitive?.contentOrNull ?: "Filme $id"
            Movie(
                id = id,
                name = name,
                poster = o["stream_icon"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                categoryId = o["category_id"]?.jsonPrimitive?.contentOrNull ?: "",
                streamUrl = movieUrl(cfg, id, ext),
                rating = o["rating_5based"]?.jsonPrimitive?.contentOrNull,
                year = o["releaseDate"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.take(4)
                    ?: NAME_YEAR_REGEX.find(name)?.groupValues?.get(1),
                addedAt = o["added"]?.jsonPrimitive?.longOrNull ?: 0L,
            )
        }
    }

    suspend fun seriesList(cfg: PlaylistConfig.Xtream): List<Series> {
        val arr = api(cfg, "get_series") as? JsonArray ?: return emptyList()
        return arr.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val id = o["series_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val name = o["name"]?.jsonPrimitive?.contentOrNull ?: "Série $id"
            Series(
                id = id,
                name = name,
                poster = o["cover"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                categoryId = o["category_id"]?.jsonPrimitive?.contentOrNull ?: "",
                plot = o["plot"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                year = o["releaseDate"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.take(4)
                    ?: NAME_YEAR_REGEX.find(name)?.groupValues?.get(1),
                backdrop = (o["backdrop_path"] as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull,
                addedAt = o["last_modified"]?.jsonPrimitive?.longOrNull ?: 0L,
            )
        }
    }

    suspend fun vodInfo(cfg: PlaylistConfig.Xtream, movie: Movie): Movie {
        val pid = movie.providerId ?: movie.id
        val o = (api(cfg, "get_vod_info", "vod_id" to pid) as? JsonObject) ?: return movie
        val info = o["info"] as? JsonObject ?: return movie
        val data = o["movie_data"] as? JsonObject
        val ext = data.str("container_extension")
        val mins = info.str("episode_run_time")?.toIntOrNull()
        return movie.copy(
            plot = info.str("plot", "description") ?: movie.plot,
            year = (info.str("releaseDate", "releasedate", "release_date") ?: data.str("year"))?.take(4) ?: movie.year,
            duration = info.str("duration") ?: mins?.let { "$it min" } ?: movie.duration,
            backdrop = backdropOf(info) ?: movie.backdrop,
            poster = info.str("movie_image", "cover_big") ?: movie.poster,
            rating = info.str("rating") ?: movie.rating,
            tmdbId = info.str("tmdb_id") ?: movie.tmdbId,
            // listas M3U já trazem a URL de reprodução válida; só o Xtream monta a URL pelo id
            streamUrl = if (ext != null && movie.providerId == null) movieUrl(cfg, pid, ext) else movie.streamUrl,
        )
    }

    suspend fun seriesInfo(cfg: PlaylistConfig.Xtream, series: Series): Series {
        val pid = series.providerId ?: series.id
        val o = (api(cfg, "get_series_info", "series_id" to pid) as? JsonObject) ?: return series
        val info = o["info"] as? JsonObject
        val episodesObj = o["episodes"] as? JsonObject ?: return series
        val providerSeasons = episodesObj.entries.mapNotNull { (seasonNum, epsEl) ->
            val num = seasonNum.toIntOrNull() ?: return@mapNotNull null
            val eps = (epsEl as? JsonArray ?: return@mapNotNull null).mapNotNull { e ->
                val ep = e as? JsonObject ?: return@mapNotNull null
                val id = ep["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val epInfo = ep["info"] as? JsonObject
                val ext = ep["container_extension"]?.jsonPrimitive?.contentOrNull ?: "mp4"
                Episode(
                    id = id,
                    num = ep["episode_num"]?.jsonPrimitive?.intOrNull ?: 0,
                    title = ep["title"]?.jsonPrimitive?.contentOrNull ?: "Episódio ${ep["episode_num"]?.jsonPrimitive?.contentOrNull ?: id}",
                    streamUrl = seriesUrl(cfg, id, ext),
                    plot = epInfo.str("plot", "description"),
                    duration = epInfo.str("duration") ?: epInfo.str("episode_run_time")?.toIntOrNull()?.let { "$it min" },
                    still = epInfo.str("movie_image", "cover_big"),
                )
            }.sortedBy { it.num }
            Season(num, "Temporada $num", eps)
        }.sortedBy { it.number }
        val seasons = if (series.seasons.isEmpty()) providerSeasons else series.seasons.map { s ->
            val ps = providerSeasons.firstOrNull { it.number == s.number } ?: return@map s
            s.copy(episodes = s.episodes.map { e ->
                val pe = ps.episodes.firstOrNull { it.num == e.num } ?: return@map e
                e.copy(plot = pe.plot ?: e.plot, duration = pe.duration ?: e.duration, still = pe.still ?: e.still)
            })
        }
        return series.copy(
            seasons = seasons,
            plot = info.str("plot", "description") ?: series.plot,
            year = (info.str("releaseDate", "releasedate", "release_date") ?: series.year)?.take(4),
            backdrop = backdropOf(info) ?: series.backdrop,
            poster = info.str("cover", "cover_big") ?: series.poster,
            rating = info.str("rating") ?: series.rating,
        )
    }

    private fun JsonObject?.str(vararg keys: String): String? {
        if (this == null) return null
        for (k in keys) {
            val v = this[k]?.jsonPrimitive?.contentOrNull
            if (!v.isNullOrBlank() && v != "null") return v
        }
        return null
    }

    private fun backdropOf(o: JsonObject?): String? = when (val b = o?.get("backdrop_path")) {
        is JsonArray -> b.firstOrNull()?.jsonPrimitive?.contentOrNull
        is JsonPrimitive -> b.contentOrNull
        else -> null
    }?.takeIf { it.isNotBlank() && it != "null" }

    suspend fun shortEpg(cfg: PlaylistConfig.Xtream, streamId: String, limit: Int = 8): List<EpgProgram> {
        val o = (api(cfg, "get_short_epg", "stream_id" to streamId, "limit" to limit.toString()) as? JsonObject)
            ?: return emptyList()
        val arr = o["epg_listings"] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { e ->
            val p = e as? JsonObject ?: return@mapNotNull null
            val start = p["start_timestamp"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            val end = p["stop_timestamp"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            EpgProgram(
                channelId = streamId,
                title = decode64(p["title"]?.jsonPrimitive?.contentOrNull),
                start = start * 1000,
                end = end * 1000,
                description = decode64(p["description"]?.jsonPrimitive?.contentOrNull).takeIf { it.isNotBlank() },
            )
        }
    }

    private fun decode64(s: String?): String {
        if (s.isNullOrBlank()) return ""
        return runCatching { String(Base64.decode(s, Base64.DEFAULT), Charsets.UTF_8) }.getOrDefault(s)
    }

    data class VodMeta(val poster: String?, val rating: String?, val addedAt: Long)
    data class SeriesMeta(val seriesId: String, val cover: String?, val plot: String?, val year: String?, val rating: String?, val backdrop: String?)

    // índices do provedor têm dezenas de milhares de itens; JsonReader evita a árvore JSON inteira na memória
    private suspend fun <T> readArray(cfg: PlaylistConfig.Xtream, action: String, block: (JsonReader) -> T): T = withContext(Dispatchers.IO) {
        val resp = client.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
            .newCall(Request.Builder().url(apiBase(cfg) + "&action=$action").header("User-Agent", "NTV/1.0").build())
            .execute()
        resp.use {
            if (!it.isSuccessful) throw XtreamException("HTTP ${it.code}")
            val body = it.body ?: throw XtreamException("Resposta vazia")
            JsonReader(body.byteStream().bufferedReader()).use(block)
        }
    }

    suspend fun vodIndex(cfg: PlaylistConfig.Xtream): Map<String, VodMeta> = readArray(cfg, "get_vod_streams") { r ->
        val out = HashMap<String, VodMeta>()
        r.beginArray()
        while (r.hasNext()) {
            r.beginObject()
            var id: String? = null
            var icon: String? = null
            var rating: String? = null
            var added = 0L
            while (r.hasNext()) {
                when (r.nextName()) {
                    "stream_id" -> id = r.stringOrNull()
                    "stream_icon" -> icon = r.stringOrNull()
                    "rating" -> rating = r.stringOrNull()
                    "added" -> added = r.stringOrNull()?.toLongOrNull() ?: 0L
                    else -> r.skipValue()
                }
            }
            r.endObject()
            if (id != null) out[id] = VodMeta(icon, rating, added)
        }
        r.endArray()
        out
    }

    suspend fun seriesIndex(cfg: PlaylistConfig.Xtream): Map<String, SeriesMeta> = readArray(cfg, "get_series") { r ->
        val out = HashMap<String, SeriesMeta>()
        r.beginArray()
        while (r.hasNext()) {
            r.beginObject()
            var id: String? = null
            var title: String? = null
            var name: String? = null
            var cover: String? = null
            var plot: String? = null
            var year: String? = null
            var rating: String? = null
            var backdrop: String? = null
            while (r.hasNext()) {
                when (r.nextName()) {
                    "series_id" -> id = r.stringOrNull()
                    "title" -> title = r.stringOrNull()
                    "name" -> name = r.stringOrNull()
                    "cover" -> cover = r.stringOrNull()
                    "plot" -> plot = r.stringOrNull()
                    "year" -> year = r.stringOrNull()
                    "rating" -> rating = r.stringOrNull()
                    "backdrop_path" -> backdrop = r.firstStringOrNull()
                    else -> r.skipValue()
                }
            }
            r.endObject()
            if (id != null) {
                val meta = SeriesMeta(id, cover, plot, year?.take(4), rating, backdrop)
                val keys = listOfNotNull(title, name).map { normalizeTitle(it) }.filter { it.isNotBlank() }.distinct()
                keys.forEach { k -> if (!out.containsKey(k)) out[k] = meta }
            }
        }
        r.endArray()
        out
    }

    private fun JsonReader.stringOrNull(): String? = when (peek()) {
        JsonToken.NULL -> { nextNull(); null }
        JsonToken.STRING, JsonToken.NUMBER -> nextString().ifBlank { null }
        else -> { skipValue(); null }
    }

    private fun JsonReader.firstStringOrNull(): String? = when (peek()) {
        JsonToken.BEGIN_ARRAY -> {
            beginArray()
            val v = if (hasNext()) stringOrNull() else null
            while (hasNext()) skipValue()
            endArray()
            v
        }
        else -> stringOrNull()
    }
}

private val TITLE_YEAR_REGEX = Regex("\\((\\d{4})\\)")
private val TITLE_TAG_REGEX = Regex("\\b(4k|uhd|fhd|full ?hd|hd|sd|alt|legendado|dublado|h265|hevc)\\b", RegexOption.IGNORE_CASE)

fun normalizeTitle(s: String): String =
    s.replace(TITLE_YEAR_REGEX, " ").replace(TITLE_TAG_REGEX, " ").lowercase().replace(Regex("\\s+"), " ").trim()