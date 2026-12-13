package app.ntv.player.core.model

import kotlinx.serialization.Serializable

@Serializable
sealed interface PlaylistConfig {
    val name: String

    @Serializable
    data class Xtream(
        override val name: String,
        val server: String,
        val username: String,
        val password: String,
    ) : PlaylistConfig

    @Serializable
    data class M3u(
        override val name: String,
        val url: String,
        val epgUrl: String? = null,
    ) : PlaylistConfig
}

enum class ContentKind { LIVE, MOVIE, SERIES }

data class Category(val id: String, val name: String, val kind: ContentKind)

data class Channel(
    val id: String,
    val num: Int,
    val name: String,
    val logo: String?,
    val categoryId: String,
    val streamUrl: String,
    val epgId: String?,
)

data class Movie(
    val id: String,
    val name: String,
    val poster: String?,
    val categoryId: String,
    val streamUrl: String,
    val rating: String? = null,
    val year: String? = null,
    val plot: String? = null,
    val backdrop: String? = null,
    val duration: String? = null,
    val addedAt: Long = 0L,
    val providerId: String? = null,
    val tmdbId: String? = null,
)

data class Series(
    val id: String,
    val name: String,
    val poster: String?,
    val categoryId: String,
    val plot: String? = null,
    val year: String? = null,
    val backdrop: String? = null,
    val seasons: List<Season> = emptyList(),
    val addedAt: Long = 0L,
    val rating: String? = null,
    val providerId: String? = null,
)

data class Season(val number: Int, val name: String, val episodes: List<Episode>)

data class Episode(
    val id: String,
    val num: Int,
    val title: String,
    val streamUrl: String,
    val plot: String? = null,
    val duration: String? = null,
    val still: String? = null,
)

data class EpgProgram(
    val channelId: String,
    val title: String,
    val start: Long,
    val end: Long,
    val description: String? = null,
)

data class Catalog(
    val channels: List<Channel> = emptyList(),
    val movies: List<Movie> = emptyList(),
    val series: List<Series> = emptyList(),
    val categories: List<Category> = emptyList(),
    val loadedAt: Long = 0L,
)

@Serializable
data class Profile(
    val id: String,
    val name: String,
    val colorIndex: Int,
    val kids: Boolean = false,
)

enum class AspectMode { ORIGINAL, PREENCHER, ESTICAR }

@Serializable
data class Settings(
    val aspect: AspectMode = AspectMode.ORIGINAL,
    val autoNext: Boolean = true,
    val fontScale: Float = 1f,
    val parentalEnabled: Boolean = true,
    val parentalPin: String = "0000",
    val shelves: Boolean = true,
    val tmdbKey: String = "",
)

@Serializable
data class ProgressEntry(
    val key: String,
    val kind: ContentKind,
    val itemId: String,
    val title: String,
    val poster: String?,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
    val episodeId: String? = null,
    val seriesId: String? = null,
)

@Serializable
data class ProfileLibrary(
    val favorites: Set<String> = emptySet(),
    val progress: Map<String, ProgressEntry> = emptyMap(),
    val history: List<String> = emptyList(),
)

fun itemKey(kind: ContentKind, id: String) = "${kind.name.lowercase()}:$id"

val KIDS_REGEX = Regex("infantil|kids|crian[cç]a|desenho|anima|cartoon|disney|pixar|dreamworks|fam[ií]lia|family", RegexOption.IGNORE_CASE)
val ADULT_REGEX = Regex("adult|adulto|\\+18|18\\+|privacy|xxx|porn|erotic|er[oó]tic", RegexOption.IGNORE_CASE)
val MOVIE_GROUP_REGEX = Regex("filme|movie|vod|cinema", RegexOption.IGNORE_CASE)
val SERIES_GROUP_REGEX = Regex("s[eé]rie|series|novela|season|temporada", RegexOption.IGNORE_CASE)