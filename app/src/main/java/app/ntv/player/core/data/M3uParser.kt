package app.ntv.player.core.data

import app.ntv.player.core.model.Category
import app.ntv.player.core.model.Channel
import app.ntv.player.core.model.ContentKind
import app.ntv.player.core.model.MOVIE_GROUP_REGEX
import app.ntv.player.core.model.Movie
import app.ntv.player.core.model.SERIES_GROUP_REGEX
import app.ntv.player.core.model.Series

object M3uParser {
    data class Result(
        val channels: List<Channel>,
        val movies: List<Movie>,
        val series: List<Series>,
        val categories: List<Category>,
        val epgUrl: String?,
    )

    private val attrRegex = Regex("([a-zA-Z0-9-]+)=\"([^\"]*)\"")
    private val yearRegex = Regex("\\((\\d{4})\\)")
    private val epRegex = Regex("[\\s._-]*S(\\d{1,2})[\\s._-]*E(\\d{1,3})", RegexOption.IGNORE_CASE)
    private val epAltRegex = Regex("[\\s._-]*(\\d{1,2})x(\\d{1,3})", RegexOption.IGNORE_CASE)
    private val urlMovieRegex = Regex("/(movie|vod)/", RegexOption.IGNORE_CASE)
    private val urlSeriesRegex = Regex("/series/", RegexOption.IGNORE_CASE)
    private val urlLiveRegex = Regex("/live/", RegexOption.IGNORE_CASE)
    private val liveUrlSuffixRegex = Regex("(/ts|/m3u8|\\.ts|\\.m3u8)$", RegexOption.IGNORE_CASE)
    private val liveGroupRegex = Regex("\\b(canais|canal|live|lives|ao vivo|24 ?h|24 horas|ppv|abertos?|not[ií]cias|news|variedades|m[uú]sicas?|music|internacionais)\\b", RegexOption.IGNORE_CASE)
    private val operatorSuffixRegex = Regex("\\bclaro\\b\\s*$", RegexOption.IGNORE_CASE)
    private val qualityTagRegex = Regex("\\b(fhd|uhd|4k|8k|hd|sd)\\b", RegexOption.IGNORE_CASE)
    private val tmdbLogoRegex = Regex("image\\.tmdb\\.org|/t/p/", RegexOption.IGNORE_CASE)
    private val vodShelfRegex = Regex("^\\W*(uhd|4k|hdr)", RegexOption.IGNORE_CASE)
    private val videoExtRegex = Regex("\\.(mp4|mkv|avi|mov|m4v|webm|flv|wmv)$", RegexOption.IGNORE_CASE)
    private val bareYearRegex = Regex("\\b(19|20)\\d{2}\\b")

    // sinais de canal vêm antes dos regex de grupo: painéis nomeiam grupos de canais como "FILMES & SÉRIES"
    private fun kindOf(url: String, group: String, name: String, tvgId: String?, logo: String?): ContentKind {
        val u = url.substringBefore('?')
        val vodEvidence = (logo != null && tmdbLogoRegex.containsMatchIn(logo)) ||
            yearRegex.containsMatchIn(name) || bareYearRegex.containsMatchIn(name) || epRegex.containsMatchIn(name)
        val vodStrong = (logo != null && tmdbLogoRegex.containsMatchIn(logo)) ||
            yearRegex.containsMatchIn(name) || epRegex.containsMatchIn(name)
        return when {
            urlLiveRegex.containsMatchIn(u) -> ContentKind.LIVE
            urlMovieRegex.containsMatchIn(u) -> ContentKind.MOVIE
            urlSeriesRegex.containsMatchIn(u) -> ContentKind.SERIES
            liveUrlSuffixRegex.containsMatchIn(u) -> ContentKind.LIVE
            !tvgId.isNullOrBlank() -> ContentKind.LIVE
            liveGroupRegex.containsMatchIn(group) && !vodStrong -> ContentKind.LIVE
            operatorSuffixRegex.containsMatchIn(name) && !vodEvidence -> ContentKind.LIVE
            qualityTagRegex.containsMatchIn(name) && !vodEvidence && !logo.isNullOrBlank() &&
                !vodShelfRegex.containsMatchIn(group) -> ContentKind.LIVE
            SERIES_GROUP_REGEX.containsMatchIn(group) -> ContentKind.SERIES
            MOVIE_GROUP_REGEX.containsMatchIn(group) -> ContentKind.MOVIE
            epRegex.containsMatchIn(name) -> ContentKind.SERIES
            videoExtRegex.containsMatchIn(u) -> ContentKind.MOVIE
            // token sem extensão: id numérico (/user/pass/8170505) sem evidência de VOD é canal ao vivo
            // (marcas GLOBO/PREMIERE/ESPN e 24h); VOD de painel vem /play/<token alfanumérico> ou com ano/logo TMDB
            !u.substringAfterLast('/').contains('.') -> {
                val last = u.substringAfterLast('/')
                if (last.isNotEmpty() && last.all { it.isDigit() } && !vodStrong &&
                    !MOVIE_GROUP_REGEX.containsMatchIn(group) && !SERIES_GROUP_REGEX.containsMatchIn(group)
                ) ContentKind.LIVE else ContentKind.MOVIE
            }
            else -> ContentKind.LIVE
        }
    }

    private class SeriesBuilder(
        val id: String,
        val name: String,
        var logo: String?,
        val groupId: String,
        val seasons: MutableMap<Int, MutableList<app.ntv.player.core.model.Episode>> = sortedMapOf(),
    )

    fun parse(reader: java.io.BufferedReader): Result {
        val channels = mutableListOf<Channel>()
        val movies = mutableListOf<Movie>()
        val series = mutableListOf<Series>()
        val liveGroups = linkedMapOf<String, String>()
        val movieGroups = linkedMapOf<String, String>()
        val seriesGroups = linkedMapOf<String, String>()
        val seriesBuilders = linkedMapOf<String, SeriesBuilder>()
        var epgUrl: String? = null
        var num = 0
        val logoPool = HashMap<String, String>()
        val epgIdPool = HashMap<String, String>()

        var pendingAttrs: Map<String, String>? = null
        var pendingName: String? = null

        reader.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.startsWith("#EXTM3U") -> {
                    epgUrl = attrRegex.findAll(line).firstOrNull { it.groupValues[1].equals("url-tvg", true) || it.groupValues[1].equals("x-tvg-url", true) }?.groupValues?.get(2)
                }
                line.startsWith("#EXTINF") -> {
                    val attrs = attrRegex.findAll(line.substringBefore(",")).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    pendingAttrs = attrs
                    pendingName = line.substringAfterLast(",").trim().ifBlank { attrs["tvg-name"] ?: "Sem nome" }
                }
                line.isNotBlank() && !line.startsWith("#") && pendingName != null -> {
                    val attrs = pendingAttrs ?: emptyMap()
                    val name = pendingName!!
                    val group = attrs["group-title"]?.ifBlank { null } ?: "Geral"
                    val logo = attrs["tvg-logo"]?.ifBlank { null }?.let { logoPool.getOrPut(it) { it } }
                    val tvgId = attrs["tvg-id"]?.ifBlank { null }?.let { epgIdPool.getOrPut(it) { it } }
                    num++
                    val id = "m$num"
                    when (kindOf(line, group, name, tvgId, logo)) {
                        ContentKind.MOVIE -> {
                            val gid = "gm" + movieGroups.size
                            movieGroups.getOrPut(group) { gid }
                            movies += Movie(
                                id, name, logo, movieGroups[group]!!, line,
                                year = yearRegex.find(name)?.groupValues?.get(1),
                                providerId = attrs["xui-id"]?.ifBlank { null },
                            )
                        }
                        ContentKind.SERIES -> {
                            val gid = "gs" + seriesGroups.size
                            seriesGroups.getOrPut(group) { gid }
                            val match = epRegex.find(name) ?: epAltRegex.find(name)
                            val seasonNum = match?.groupValues?.get(1)?.toIntOrNull() ?: 1
                            val epNum = match?.groupValues?.get(2)?.toIntOrNull()
                            val baseName = if (match != null) {
                                name.removeRange(match.range).trim().trim('-', '_', '.', ' ').ifBlank { name }
                            } else name
                            val key = seriesGroups[group]!! + "|" + baseName.lowercase()
                            val builder = seriesBuilders.getOrPut(key) {
                                SeriesBuilder("s" + (seriesBuilders.size + 1), baseName, logo, seriesGroups[group]!!)
                            }
                            if (builder.logo == null) builder.logo = logo
                            val eps = builder.seasons.getOrPut(seasonNum) { mutableListOf() }
                            eps += app.ntv.player.core.model.Episode(id, epNum ?: (eps.size + 1), name, line)
                        }
                        else -> {
                            val gid = "gl" + liveGroups.size
                            liveGroups.getOrPut(group) { gid }
                            channels += Channel(id, num, name, logo, liveGroups[group]!!, line, tvgId)
                        }
                    }
                    pendingAttrs = null
                    pendingName = null
                }
            }
        }

        seriesBuilders.values.forEach { b ->
            series += Series(
                b.id, b.name, b.logo, b.groupId,
                year = yearRegex.find(b.name)?.groupValues?.get(1),
                seasons = b.seasons.map { (num, eps) ->
                    app.ntv.player.core.model.Season(num, "Temporada $num", eps.sortedBy { it.num })
                },
            )
        }

        val categories = liveGroups.map { (name, id) -> Category(id, name, ContentKind.LIVE) } +
            movieGroups.map { (name, id) -> Category(id, name, ContentKind.MOVIE) } +
            seriesGroups.map { (name, id) -> Category(id, name, ContentKind.SERIES) }

        return Result(channels, movies, series, categories, epgUrl)
    }
}