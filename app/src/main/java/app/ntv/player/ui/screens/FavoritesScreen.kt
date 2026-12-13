package app.ntv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ntv.player.NtvApp
import app.ntv.player.core.data.CatalogState
import app.ntv.player.ui.components.ChannelSearchRow
import app.ntv.player.ui.components.EmptyBox
import app.ntv.player.ui.components.PosterCard
import app.ntv.player.ui.components.TopBar
import app.ntv.player.ui.filtered
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvText

@Composable
fun FavoritesScreen(onChannel: (String) -> Unit, onMovie: (String) -> Unit, onSeries: (String) -> Unit, onBack: () -> Unit) {
    val container = (LocalContext.current.applicationContext as NtvApp).container
    val catalogState by container.catalog.state.collectAsStateWithLifecycle()
    val unlocked by container.catalog.adultUnlocked.collectAsStateWithLifecycle()
    val profiles by container.library.profiles.collectAsStateWithLifecycle()
    val activeId by container.prefs.activeProfileId.collectAsStateWithLifecycle(initialValue = null)
    val library by container.library.library.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize().background(NtvBackground)) {
        TopBar("Favoritos", onBack)
        TabRow(selectedTabIndex = tab, containerColor = NtvSurface, contentColor = NtvAccent) {
            Tab(selected = tab == 0, onClick = { tab = 0 }) { Text("Canais", Modifier.padding(12.dp)) }
            Tab(selected = tab == 1, onClick = { tab = 1 }) { Text("Filmes", Modifier.padding(12.dp)) }
            Tab(selected = tab == 2, onClick = { tab = 2 }) { Text("Séries", Modifier.padding(12.dp)) }
        }
        val cs = catalogState
        if (cs !is CatalogState.Ready) {
            EmptyBox("Catálogo indisponível.")
        } else {
            val kidsProfile = profiles.firstOrNull { it.id == activeId }?.kids == true
            val catalog = cs.catalog.filtered(kidsProfile, unlocked)
            val prefix = when (tab) { 0 -> "live"; 1 -> "movie"; else -> "series" }
            val ids = library.favorites.filter { it.startsWith("$prefix:") }.map { it.substringAfter(":") }.toSet()
            when (tab) {
                0 -> {
                    val channels = catalog.channels.filter { it.id in ids }.sortedBy { it.num }
                    if (channels.isEmpty()) EmptyBox("Sua lista de favoritos está vazia. Adicione canais pelo botão de coração.")
                    else LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(channels, key = { it.id }) { ch ->
                            ChannelSearchRow(ch.num, ch.name, ch.logo) { onChannel(ch.id) }
                        }
                    }
                }
                1 -> {
                    val movies = catalog.movies.filter { it.id in ids }
                    if (movies.isEmpty()) EmptyBox("Sua lista de favoritos está vazia. Adicione filmes pelo botão de coração.")
                    else LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        contentPadding = PaddingValues(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(movies, key = { it.id }) { m ->
                            PosterCard(title = m.name, imageUrl = m.poster, onClick = { onMovie(m.id) }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                else -> {
                    val series = catalog.series.filter { it.id in ids }
                    if (series.isEmpty()) EmptyBox("Sua lista de favoritos está vazia. Adicione séries pelo botão de coração.")
                    else LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        contentPadding = PaddingValues(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(series, key = { it.id }) { s ->
                            PosterCard(title = s.name, imageUrl = s.poster, onClick = { onSeries(s.id) }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}