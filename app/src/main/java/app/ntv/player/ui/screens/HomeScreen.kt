package app.ntv.player.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ntv.player.AppContainer
import app.ntv.player.R
import app.ntv.player.ui.components.WORDMARK_RATIO
import app.ntv.player.core.data.CatalogState
import app.ntv.player.core.model.Catalog
import app.ntv.player.core.model.ContentKind
import app.ntv.player.core.model.Profile
import app.ntv.player.core.model.ProgressEntry
import app.ntv.player.ntvViewModel
import app.ntv.player.ui.allowedCategoryIds
import app.ntv.player.ui.components.AvatarCircle
import app.ntv.player.ui.components.ErrorBox
import app.ntv.player.ui.components.LoadingBox
import app.ntv.player.ui.components.PosterCard
import app.ntv.player.ui.components.Shelf
import app.ntv.player.ui.components.tvFocus
import app.ntv.player.ui.filtered
import app.ntv.player.ui.isKids
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvSurfaceHigh
import app.ntv.player.ui.theme.NtvText
import app.ntv.player.ui.theme.NtvTextDim
import app.ntv.player.ui.theme.ProfileColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.viewModelScope

data class FavPoster(val kind: String, val id: String, val name: String, val poster: String?)

data class HomeUiState(
    val catalogState: CatalogState = CatalogState.Idle,
    val catalog: Catalog = Catalog(),
    val profile: Profile? = null,
    val continueEntries: List<ProgressEntry> = emptyList(),
    val favoritePosters: List<FavPoster> = emptyList(),
    val kidsAvailable: Boolean = false,
)

class HomeViewModel(container: AppContainer) : ViewModel() {
    val state = combine(
        container.catalog.state,
        container.library.profiles,
        container.prefs.activeProfileId,
        container.library.library,
        container.catalog.adultUnlocked,
    ) { catalogState, profiles, activeId, library, unlocked ->
        val profile = profiles.firstOrNull { it.id == activeId } ?: profiles.firstOrNull()
        val raw = (catalogState as? CatalogState.Ready)?.catalog ?: Catalog()
        val catalog = raw.filtered(profile?.kids == true, unlocked)
        val allowed = allowedCategoryIds(raw, profile?.kids == true, unlocked)
        val continueEntries = library.progress.values
            .filter { it.kind != ContentKind.LIVE && it.positionMs > 10_000 && it.positionMs < it.durationMs * 0.95 }
            .sortedByDescending { it.updatedAt }
            .take(12)
        val favs = library.favorites.mapNotNull { key ->
            val parts = key.split(":", limit = 2)
            if (parts.size != 2) return@mapNotNull null
            when (parts[0]) {
                "movie" -> raw.movies.firstOrNull { it.id == parts[1] && it.categoryId in allowed }?.let { FavPoster("movie", it.id, it.name, it.poster) }
                "series" -> raw.series.firstOrNull { it.id == parts[1] && it.categoryId in allowed }?.let { FavPoster("series", it.id, it.name, it.poster) }
                else -> null
            }
        }.take(12)
        HomeUiState(
            catalogState = catalogState,
            catalog = catalog,
            profile = profile,
            continueEntries = continueEntries,
            favoritePosters = favs,
            kidsAvailable = raw.categories.any { it.isKids() },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())
}

@Composable
fun HomeScreen(
    onLive: (String?) -> Unit,
    onMovies: (String?) -> Unit,
    onSeries: (String?) -> Unit,
    onSearch: () -> Unit,
    onFavorites: () -> Unit,
    onSettings: () -> Unit,
    onProfiles: () -> Unit,
    onMovie: (String) -> Unit,
    onSeriesDetail: (String) -> Unit,
    onChannel: (String) -> Unit,
    onContinue: (String, String, String?) -> Unit,
) {
    val vm: HomeViewModel = ntvViewModel { HomeViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()

    when (val cs = state.catalogState) {
        CatalogState.Idle, CatalogState.Loading -> LoadingBox("Carregando seu catálogo…")
        is CatalogState.Error -> ErrorBox(cs.message)
        is CatalogState.Ready -> {
            val catalog = state.catalog
            LazyColumn(Modifier.fillMaxSize().background(NtvBackground)) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ntv_wordmark),
                            contentDescription = "NTV",
                            modifier = Modifier.height(24.dp).aspectRatio(WORDMARK_RATIO),
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(
                            "Olá, ${state.profile?.name ?: "visitante"}",
                            color = NtvTextDim,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, "Buscar", tint = NtvText) }
                        IconButton(onClick = onFavorites) { Icon(Icons.Filled.Favorite, "Favoritos", tint = NtvText) }
                        IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Configurações", tint = NtvText) }
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.tvFocus(RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).clickable(onClick = onProfiles)) {
                            AvatarCircle(state.profile?.name ?: "?", ProfileColors[(state.profile?.colorIndex ?: 0) % ProfileColors.size], 40)
                        }
                    }
                }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        item { NavTile("Ao Vivo", Icons.Filled.LiveTv, Color(0xFFD31F26), catalog.channels.size) { onLive(null) } }
                        item { NavTile("Filmes", Icons.Filled.Movie, Color(0xFF8C1D18), catalog.movies.size) { onMovies(null) } }
                        item { NavTile("Séries", Icons.Filled.Tv, Color(0xFF3E3940), catalog.series.size) { onSeries(null) } }
                    }
                }
                if (state.continueEntries.isNotEmpty()) {
                    item {
                        Shelf("Continuar assistindo", state.continueEntries, key = { it.key }) { entry ->
                            PosterCard(
                                title = entry.title,
                                imageUrl = entry.poster,
                                onClick = { onContinue(entry.kind.name.lowercase(), entry.itemId, entry.episodeId) },
                                progress = if (entry.durationMs > 0) entry.positionMs.toFloat() / entry.durationMs else null,
                            )
                        }
                    }
                }
                if (state.favoritePosters.isNotEmpty()) {
                    item {
                        Shelf("Favoritos", state.favoritePosters, key = { it.kind + it.id }) { fav ->
                            PosterCard(title = fav.name, imageUrl = fav.poster, onClick = { if (fav.kind == "movie") onMovie(fav.id) else onSeriesDetail(fav.id) })
                        }
                    }
                }
                val liveCats = catalog.categories.filter { it.kind == ContentKind.LIVE }
                if (liveCats.isNotEmpty()) {
                    item {
                        Shelf("Canais por categoria", liveCats, key = { it.id }) { cat ->
                            CategoryCard(cat.name, catalog.channels.count { it.categoryId == cat.id }) { onLive(cat.id) }
                        }
                    }
                }
                val movieCats = catalog.categories.filter { it.kind == ContentKind.MOVIE }
                if (movieCats.isNotEmpty()) {
                    item {
                        Shelf("Filmes por categoria", movieCats, key = { it.id }) { cat ->
                            CategoryCard(cat.name, catalog.movies.count { it.categoryId == cat.id }) { onMovies(cat.id) }
                        }
                    }
                }
                val seriesCats = catalog.categories.filter { it.kind == ContentKind.SERIES }
                if (seriesCats.isNotEmpty()) {
                    item {
                        Shelf("Séries por categoria", seriesCats, key = { it.id }) { cat ->
                            CategoryCard(cat.name, catalog.series.count { it.categoryId == cat.id }) { onSeries(cat.id) }
                        }
                    }
                }
                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

@Composable
private fun NavTile(label: String, icon: ImageVector, color: Color, count: Int, onClick: () -> Unit) {
    Column(
        Modifier
            .width(200.dp)
            .tvFocus()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.55f))))
            .clickable(onClick = onClick)
            .padding(18.dp),
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(10.dp))
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Text("$count títulos", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun CategoryCard(name: String, count: Int, onClick: () -> Unit) {
    Box(
        Modifier
            .width(180.dp)
            .height(84.dp)
            .tvFocus()
            .clip(RoundedCornerShape(14.dp))
            .background(NtvSurfaceHigh)
            .clickable(onClick = onClick)
            .padding(14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column {
            Text(name, color = NtvText, fontWeight = FontWeight.SemiBold, maxLines = 2, style = MaterialTheme.typography.bodyMedium)
            Text("$count", color = NtvTextDim, style = MaterialTheme.typography.labelSmall)
        }
    }
}