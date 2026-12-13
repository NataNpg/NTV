package app.ntv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ntv.player.NtvApp
import app.ntv.player.core.data.CatalogState
import app.ntv.player.core.model.ContentKind
import app.ntv.player.core.model.Settings
import app.ntv.player.ui.components.ChannelSearchRow
import app.ntv.player.ui.components.EmptyBox
import app.ntv.player.ui.components.PosterCard
import app.ntv.player.ui.components.Shelf
import app.ntv.player.ui.components.TopBar
import app.ntv.player.ui.components.tvFocus
import app.ntv.player.ui.filtered
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvTextDim

@Composable
fun SearchScreen(onChannel: (String) -> Unit, onMovie: (String) -> Unit, onSeries: (String) -> Unit, onBack: () -> Unit) {
    val container = (LocalContext.current.applicationContext as NtvApp).container
    val catalogState by container.catalog.state.collectAsStateWithLifecycle()
    val unlocked by container.catalog.adultUnlocked.collectAsStateWithLifecycle()
    val profiles by container.library.profiles.collectAsStateWithLifecycle()
    val activeId by container.prefs.activeProfileId.collectAsStateWithLifecycle(initialValue = null)
    var query by remember { mutableStateOf("") }
    var searchActive by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    Column(Modifier.fillMaxSize().background(NtvBackground)) {
        TopBar("Buscar", onBack)
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Canais, filmes e séries (nome ou número do canal)") },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = NtvTextDim) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(searchFocus)
                    .focusProperties { canFocus = searchActive }
                    .onFocusChanged { if (!it.isFocused) searchActive = false }
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.key in setOf(Key.Back, Key.Escape, Key.DirectionDown, Key.DirectionUp)) {
                            searchActive = false
                            focusManager.clearFocus()
                        }
                        false
                    },
            )
            if (!searchActive) {
                Box(
                    Modifier.matchParentSize()
                        .tvFocus(RoundedCornerShape(4.dp))
                        .clickable(interactionSource = null, indication = null) { searchActive = true },
                )
            }
        }
        LaunchedEffect(searchActive) { if (searchActive) searchFocus.requestFocus() }
        Spacer(Modifier.height(12.dp))
        val cs = catalogState
        if (cs !is CatalogState.Ready || query.isBlank()) {
            EmptyBox(if (query.isBlank()) "Digite para buscar no seu catálogo." else "Catálogo indisponível.")
        } else {
            val kidsProfile = profiles.firstOrNull { it.id == activeId }?.kids == true
            val catalog = cs.catalog.filtered(kidsProfile, unlocked)
            val q = query.trim()
            val num = q.toIntOrNull()
            val channels = catalog.channels.filter { it.name.contains(q, true) || (num != null && it.num == num) }.take(30)
            val movies = catalog.movies.filter { it.name.contains(q, true) }.take(30)
            val series = catalog.series.filter { it.name.contains(q, true) }.take(30)
            if (channels.isEmpty() && movies.isEmpty() && series.isEmpty()) {
                EmptyBox("Nenhum título encontrado.")
            } else {
                LazyColumn {
                    if (channels.isNotEmpty()) {
                        item {
                            Text("Canais", color = NtvTextDim, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
                        }
                        items(channels, key = { "c" + it.id }) { ch ->
                            ChannelSearchRow(ch.num, ch.name, ch.logo) { onChannel(ch.id) }
                        }
                    }
                    if (movies.isNotEmpty()) {
                        item {
                            Shelf("Filmes", movies, key = { it.id }) { m ->
                                PosterCard(title = m.name, imageUrl = m.poster, onClick = { onMovie(m.id) })
                            }
                        }
                    }
                    if (series.isNotEmpty()) {
                        item {
                            Shelf("Séries", series, key = { it.id }) { s ->
                                PosterCard(title = s.name, imageUrl = s.poster, onClick = { onSeries(s.id) })
                            }
                        }
                    }
                    item { Spacer(Modifier.height(32.dp)) }
                }
            }
        }
    }
}