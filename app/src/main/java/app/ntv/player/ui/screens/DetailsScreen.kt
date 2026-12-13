package app.ntv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ntv.player.AppContainer
import app.ntv.player.core.data.CatalogState
import app.ntv.player.core.data.providerApi
import app.ntv.player.core.model.ContentKind
import app.ntv.player.core.model.Movie
import app.ntv.player.core.model.PlaylistConfig
import app.ntv.player.core.model.ProgressEntry
import app.ntv.player.core.model.Series
import app.ntv.player.core.model.itemKey
import app.ntv.player.ntvViewModel
import app.ntv.player.ui.components.ErrorBox
import app.ntv.player.ui.components.LoadingBox
import app.ntv.player.ui.components.PlayButton
import app.ntv.player.ui.components.TopBar
import app.ntv.player.ui.components.tvFocus
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvAccentLight
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvError
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvSurfaceHigh
import app.ntv.player.ui.theme.NtvText
import app.ntv.player.ui.theme.NtvTextDim
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailsUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val movie: Movie? = null,
    val series: Series? = null,
    val favorite: Boolean = false,
    val progress: ProgressEntry? = null,
)

class DetailsViewModel(
    private val container: AppContainer,
    private val kind: String,
    private val id: String,
) : ViewModel() {
    private val _state = MutableStateFlow(DetailsUiState())
    val state = _state.asStateFlow()

    private val key = itemKey(if (kind == "movie") ContentKind.MOVIE else ContentKind.SERIES, id)

    init {
        viewModelScope.launch {
            val cs = container.catalog.state.first { it is CatalogState.Ready || it is CatalogState.Error }
            if (cs is CatalogState.Error) {
                _state.update { it.copy(loading = false, error = cs.message) }
                return@launch
            }
            val catalog = (cs as CatalogState.Ready).catalog
            val rawCfg = container.catalog.config
            val cfg = rawCfg?.providerApi()
            val tmdbKey = container.prefs.settings.first().tmdbKey.trim()
            try {
                if (kind == "movie") {
                    var movie = catalog.movies.firstOrNull { it.id == id }
                    if (movie == null) {
                        _state.update { it.copy(loading = false, error = "Filme não encontrado no catálogo.") }
                        return@launch
                    }
                    if (cfg != null && (rawCfg is PlaylistConfig.Xtream || movie.providerId != null)) {
                        movie = container.xtream.vodInfo(cfg, movie)
                    }
                    if (tmdbKey.isNotBlank()) {
                        runCatching { container.tmdb.movie(tmdbKey, movie.name, movie.year, movie.tmdbId) }.getOrNull()?.let { m ->
                            movie = movie.copy(
                                plot = m.plot ?: movie.plot,
                                poster = m.poster ?: movie.poster,
                                backdrop = m.backdrop ?: movie.backdrop,
                                rating = m.rating ?: movie.rating,
                                year = m.year ?: movie.year,
                            )
                        }
                    }
                    _state.update { it.copy(loading = false, movie = movie) }
                } else {
                    var series = catalog.series.firstOrNull { it.id == id }
                    if (series == null) {
                        _state.update { it.copy(loading = false, error = "Série não encontrada no catálogo.") }
                        return@launch
                    }
                    if (cfg != null && (series.seasons.isEmpty() || series.plot == null) && (rawCfg is PlaylistConfig.Xtream || series.providerId != null)) {
                        series = container.xtream.seriesInfo(cfg, series)
                    }
                    if (tmdbKey.isNotBlank()) {
                        runCatching { container.tmdb.tv(tmdbKey, series.name, series.year) }.getOrNull()?.let { m ->
                            series = series.copy(
                                plot = m.plot ?: series.plot,
                                poster = m.poster ?: series.poster,
                                backdrop = m.backdrop ?: series.backdrop,
                                rating = m.rating ?: series.rating,
                                year = m.year ?: series.year,
                            )
                        }
                    }
                    _state.update { it.copy(loading = false, series = series) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Falha ao carregar detalhes.") }
            }
        }
        viewModelScope.launch {
            container.library.library.collect { lib ->
                _state.update { it.copy(favorite = key in lib.favorites, progress = lib.progress[key]) }
            }
        }
    }

    fun toggleFavorite() {
        viewModelScope.launch { container.library.toggleFavorite(key) }
    }
}

@Composable
fun DetailsScreen(kind: String, id: String, onPlay: (String?) -> Unit, onBack: () -> Unit) {
    val vm: DetailsViewModel = ntvViewModel { DetailsViewModel(it, kind, id) }
    val state by vm.state.collectAsStateWithLifecycle()

    when {
        state.loading -> LoadingBox()
        state.error != null -> ErrorBox(state.error!!)
        else -> {
            val movie = state.movie
            val series = state.series
            val title = movie?.name ?: series?.name ?: ""
            val poster = movie?.poster ?: series?.poster
            val backdrop = movie?.backdrop ?: series?.backdrop ?: poster
            val plot = movie?.plot ?: series?.plot
            val progress = state.progress

            LazyColumn(Modifier.fillMaxSize().background(NtvBackground)) {
                item {
                    Box(Modifier.fillMaxWidth().height(280.dp)) {
                        if (backdrop != null) {
                            AsyncImage(model = backdrop, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(listOf(Color.Transparent, NtvBackground)),
                            ),
                        )
                        TopBar(title, onBack)
                    }
                }
                item {
                    Row(Modifier.padding(horizontal = 24.dp)) {
                        if (poster != null) {
                            AsyncImage(
                                model = poster,
                                contentDescription = title,
                                modifier = Modifier.width(150.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)).background(NtvSurface),
                                contentScale = ContentScale.Crop,
                            )
                            Spacer(Modifier.width(20.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = NtvText)
                            Spacer(Modifier.height(6.dp))
                            val meta = listOfNotNull(
                                movie?.year ?: series?.year,
                                (movie?.rating ?: series?.rating)?.let { "★ $it" },
                                movie?.duration,
                                if (series != null) "${series.seasons.size} temporada(s)" else null,
                            ).joinToString(" · ")
                            if (meta.isNotBlank()) Text(meta, color = NtvTextDim, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                plot ?: "Sinopse não disponível.",
                                color = NtvTextDim,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val resume = progress != null && progress.positionMs > 10_000
                                PlayButton(if (resume) "Continuar" else "Assistir") {
                                    onPlay(progress?.episodeId ?: series?.seasons?.firstOrNull()?.episodes?.firstOrNull()?.id)
                                }
                                Spacer(Modifier.width(12.dp))
                                IconButton(onClick = vm::toggleFavorite) {
                                    Icon(
                                        if (state.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        "Favorito",
                                        tint = if (state.favorite) NtvError else NtvText,
                                    )
                                }
                            }
                        }
                    }
                }
                if (series != null && series.seasons.isNotEmpty()) {
                    item { SeasonEpisodes(series, progress, onPlay) }
                }
                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

@Composable
private fun SeasonEpisodes(series: Series, progress: ProgressEntry?, onPlay: (String?) -> Unit) {
    var seasonIdx by remember { mutableIntStateOf(0) }
    val season = series.seasons.getOrNull(seasonIdx) ?: series.seasons.first()
    Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
        if (series.seasons.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(series.seasons.size) { idx ->
                    FilterChip(
                        selected = idx == seasonIdx,
                        onClick = { seasonIdx = idx },
                        label = { Text(series.seasons[idx].name) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NtvAccent, selectedLabelColor = NtvText),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Text("Episódios", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NtvText)
        Spacer(Modifier.height(8.dp))
        season.episodes.forEach { ep ->
            val epProgress = if (progress?.episodeId == ep.id) progress else null
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .tvFocus(RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(NtvSurface)
                    .clickable { onPlay(ep.id) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    ep.num.toString().padStart(2, '0'),
                    color = NtvAccentLight,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.width(36.dp),
                )
                if (ep.still != null) {
                    AsyncImage(
                        model = ep.still,
                        contentDescription = null,
                        modifier = Modifier.width(110.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(NtvSurfaceHigh),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(ep.title, color = NtvText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (ep.plot != null) {
                        Text(ep.plot, color = NtvTextDim, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (epProgress != null && epProgress.durationMs > 0) {
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth(0.5f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(NtvSurfaceHigh)) {
                            Box(
                                Modifier
                                    .fillMaxWidth((epProgress.positionMs.toFloat() / epProgress.durationMs).coerceIn(0f, 1f))
                                    .height(3.dp)
                                    .background(NtvAccentLight),
                            )
                        }
                    }
                }
                if (ep.duration != null) {
                    Text(ep.duration, color = NtvTextDim, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}