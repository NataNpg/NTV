package app.ntv.player.core.data

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

class TmdbApi(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class Meta(
        val plot: String?,
        val poster: String?,
        val backdrop: String?,
        val rating: String?,
        val year: String?,
    )

    suspend fun movie(key: String, title: String, year: String?, tmdbId: String? = null): Meta? {
        val id = tmdbId?.takeIf { it.isNotBlank() && it != "0" }
        val obj = if (id != null) get("/movie/$id", key, "pt-BR")
        else search("/search/movie", key, title, year, "year")
        return obj?.let { meta(it, "release_date", key, "movie") }
    }

    suspend fun tv(key: String, title: String, year: String?): Meta? {
        val obj = search("/search/tv", key, title, year, "first_air_date_year") ?: return null
        return meta(obj, "first_air_date", key, "tv")
    }

    private suspend fun search(path: String, key: String, title: String, year: String?, yearParam: String): JsonObject? {
        val q = clean(title)
        if (q.isBlank()) return null
        val y = year?.filter { it.isDigit() }?.take(4)?.takeIf { it.length == 4 }
        val params = mutableListOf("query" to q)
        if (y != null) params += yearParam to y
        var results = get(path, key, "pt-BR", *params.toTypedArray())?.get("results")?.jsonArray
        var first = results?.firstOrNull()?.jsonObject
        if (first == null && y != null) {
            results = get(path, key, "pt-BR", "query" to q)?.get("results")?.jsonArray
            first = results?.firstOrNull()?.jsonObject
        }
        return first
    }

    private suspend fun meta(o: JsonObject, dateField: String, key: String, kind: String): Meta {
        var plot = o.str("overview")
        val id = o.str("id")
        if (plot == null && id != null) {
            plot = get("/$kind/$id", key, "en-US")?.str("overview")
        }
        return Meta(
            plot = plot,
            poster = o.str("poster_path")?.let { "https://image.tmdb.org/t/p/w500$it" },
            backdrop = o.str("backdrop_path")?.let { "https://image.tmdb.org/t/p/w1280$it" },
            rating = o["vote_average"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0 }?.let { String.format(java.util.Locale.US, "%.1f", it) },
            year = o.str(dateField)?.take(4),
        )
    }

    private suspend fun get(path: String, key: String, lang: String, vararg params: Pair<String, String>): JsonObject? = withContext(Dispatchers.IO) {
        val builder = HttpUrl.Builder()
            .scheme("https")
            .host("api.themoviedb.org")
            .encodedPath("/3$path")
            .addQueryParameter("api_key", key)
            .addQueryParameter("language", lang)
        params.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        val resp = client.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
            .newCall(Request.Builder().url(builder.build()).header("User-Agent", "NTV/1.0").build())
            .execute()
        resp.use {
            if (!it.isSuccessful) return@use null
            val body = it.body ?: return@use null
            runCatching { json.parseToJsonElement(body.string()).jsonObject }.getOrNull()
        }
    }

    private fun JsonObject.str(k: String): String? = this[k]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }

    private fun clean(title: String): String =
        normalizeTitle(title).replace(Regex("\\s*-?\\s*temporada\\s*\\d+"), "").trim()
}