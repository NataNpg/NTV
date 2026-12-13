package app.ntv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ntv.player.AppContainer
import app.ntv.player.NtvApp
import app.ntv.player.core.data.CatalogState
import app.ntv.player.core.model.Catalog
import app.ntv.player.core.model.Category
import app.ntv.player.core.model.Channel
import app.ntv.player.core.model.ContentKind
import app.ntv.player.core.model.EpgProgram
import app.ntv.player.core.model.Movie
import app.ntv.player.core.model.Profile
import app.ntv.player.core.model.ProgressEntry
import app.ntv.player.core.model.Series
import app.ntv.player.core.model.Settings
import app.ntv.player.core.model.itemKey
import app.ntv.player.ntvViewModel
import app.ntv.player.ui.allowedCategoryIds
import app.ntv.player.ui.components.BrandTile
import app.ntv.player.ui.components.CategorySidebarRow
import app.ntv.player.ui.components.ChannelCard
import app.ntv.player.ui.components.EmptyBox
import app.ntv.player.ui.components.ErrorBox
import app.ntv.player.ui.components.HeroBanner
import app.ntv.player.ui.components.LivePreviewPane
import app.ntv.player.ui.components.LoadingBox
import app.ntv.player.ui.components.PinDialog
import app.ntv.player.ui.components.ProgramCard
import app.ntv.player.ui.components.SectionHeader
import app.ntv.player.ui.components.TopNavBar
import app.ntv.player.ui.components.TvPosterCard
import app.ntv.player.ui.components.TvTab
import app.ntv.player.ui.components.tvFocus
import app.ntv.player.ui.filtered
import app.ntv.player.ui.isAdult
import app.ntv.player.ui.isKids
import app.ntv.player.ui.noveltyScore
import app.ntv.player.ui.shelfOrder
import app.ntv.player.ui.streamingBrands
import app.ntv.player.ui.StreamingBrand
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvAccentLight
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvOutline
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvText
import app.ntv.player.ui.theme.NtvTextDim
import app.ntv.player.ui.theme.ProfileColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val catalogState: CatalogState = CatalogState.Idle,
    val catalog: Catalog = Catalog(),
    val profile: Profile? = null,
    val continueEntries: List<ProgressEntry> = emptyList(),
    val favoriteKeys: Set<String> = emptySet(),
)

class MainViewModel(private val container: AppContainer) : ViewModel() {
    var tab by mutableStateOf(TvTab.NOVIDADES)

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
        val continueEntries = library.progress.values
            .filter { it.kind != ContentKind.LIVE && it.positionMs > 10_000 && it.positionMs < it.durationMs * 0.95 }
            .sortedByDescending { it.updatedAt }
            .take(20)
        MainUiState(catalogState, catalog, profile, continueEntries, library.favorites)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MainUiState())

    val epg = container.catalog.epg
    val settings = container.prefs.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())

    fun loadEpg(channelId: String) { viewModelScope.launch { container.catalog.epgNow(channelId) } }
    fun unlockAdult() { container.catalog.adultUnlocked.value = true }
    fun toggleFavorite(key: String) { viewModelScope.launch { container.library.toggleFavorite(key) } }
}

@Composable
fun MainScreen(
    onChannel: (String) -> Unit,
    onMovie: (String) -> Unit,
    onSeries: (String) -> Unit,
    onPlayMovie: (String) -> Unit,
    onContinue: (String, String, String?) -> Unit,
    onSeeAllMovies: (String?) -> Unit,
    onSeeAllSeries: (String?) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onProfiles: () -> Unit,
) {
    val vm: MainViewModel = ntvViewModel { MainViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val container = (LocalContext.current.applicationContext as NtvApp).container
    val tab = vm.tab

    Column(Modifier.fillMaxSize().background(NtvBackground)) {
        TopNavBar(
            selected = tab,
            onSelect = { vm.tab = it },
            onSearch = onSearch,
            onSettings = onSettings,
            onProfiles = onProfiles,
            profileInitial = (state.profile?.name ?: "?").take(1).uppercase(),
            profileColor = ProfileColors[(state.profile?.colorIndex ?: 0) % ProfileColors.size],
        )
        when (val cs = state.catalogState) {
            CatalogState.Idle, CatalogState.Loading -> LoadingBox("Carregando seu catálogo…")
            is CatalogState.Error -> ErrorBox(cs.message)
            is CatalogState.Ready -> {
                when (tab) {
                    TvTab.LIVE -> LiveTab(vm, state, container, onChannel)
                    TvTab.MOVIES -> MoviesTab(state.catalog.movies, state.catalog.categories, state.favoriteKeys, onMovie, onPlayMovie, onSeeAllMovies) { vm.toggleFavorite(it) }
                    TvTab.SERIES -> SeriesTab(state, onSeries, onContinue, onSeeAllSeries)
                    TvTab.NOVIDADES -> NovidadesTab(state, onMovie, onSeries, onPlayMovie)
                    TvTab.KIDS -> KidsTab(state.catalog, onMovie, onSeries)
                    TvTab.FAVORITES -> FavoritesTab(state, onChannel, onMovie, onSeries)
                }
            }
        }
    }
}

@Composable
private fun LiveTab(vm: MainViewModel, state: MainUiState, container: AppContainer, onChannel: (String) -> Unit) {
    val catalog = state.catalog
    val settings by vm.settings.collectAsStateWithLifecycle()
    val epg by vm.epg.collectAsStateWithLifecycle()
    val unlocked by container.catalog.adultUnlocked.collectAsStateWithLifecycle()

    val liveCats = remember(catalog) { catalog.categories.filter { it.kind == ContentKind.LIVE } }
    val counts = remember(catalog) { catalog.channels.groupingBy { it.categoryId }.eachCount() }
    val favChannelIds = remember(state.favoriteKeys) { state.favoriteKeys.filter { it.startsWith("live:") }.map { it.substringAfter(":") }.toSet() }

    var selectedCat by remember { mutableStateOf<String?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var sortAz by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var searchActive by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var pinTarget by remember { mutableStateOf<Category?>(null) }

    val channels = remember(catalog, selectedCat, favoritesOnly, sortAz, query, favChannelIds) {
        var list = catalog.channels
        if (favoritesOnly) list = list.filter { it.id in favChannelIds }
        if (selectedCat != null) list = list.filter { it.categoryId == selectedCat }
        if (query.isNotBlank()) {
            val num = query.toIntOrNull()
            list = list.filter { it.name.contains(query, true) || (num != null && it.num == num) }
        }
        if (sortAz) list.sortedBy { it.name.lowercase() } else list.sortedBy { it.num }
    }
    var selectedChannel by remember { mutableStateOf<Channel?>(null) }
    val current = selectedChannel?.takeIf { ch -> channels.any { it.id == ch.id } } ?: channels.firstOrNull()
    val programs = current?.let { epg[it.id] }.orEmpty()
    val nowProgram = programs.firstOrNull { System.currentTimeMillis() in it.start until it.end }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(240.dp).fillMaxHeight().background(NtvSurface.copy(alpha = 0.4f)).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                Text("CANAIS", color = NtvTextDim, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                Box(
                    Modifier.tvFocus(RoundedCornerShape(8.dp)).clip(RoundedCornerShape(8.dp)).background(if (sortAz) NtvAccent else NtvSurface).clickable { sortAz = !sortAz }.padding(horizontal = 12.dp, vertical = 6.dp),
                ) { Text(if (sortAz) "A–Z" else "Nº", color = NtvText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item {
                    CategorySidebarRow("Todos", catalog.channels.size, NtvAccent, selected = selectedCat == null && !favoritesOnly, locked = false) {
                        selectedCat = null; favoritesOnly = false
                    }
                }
                item {
                    CategorySidebarRow("Favoritos", favChannelIds.size, NtvAccentLight, selected = favoritesOnly, locked = false) {
                        favoritesOnly = true; selectedCat = null
                    }
                }
                items(liveCats, key = { it.id }) { cat ->
                    val locked = settings.parentalEnabled && cat.isAdult() && !unlocked
                    CategorySidebarRow(cat.name, counts[cat.id] ?: 0, ProfileColors[cat.id.hashCode().mod(ProfileColors.size)], selected = selectedCat == cat.id && !favoritesOnly, locked = locked) {
                        if (locked) pinTarget = cat else { selectedCat = cat.id; favoritesOnly = false }
                    }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 14.dp)) {
            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar canal por nome ou número", color = NtvTextDim, fontSize = 14.sp) },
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
            if (channels.isEmpty()) {
                EmptyBox("Nenhum canal encontrado.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(channels, key = { it.id }) { ch ->
                        ChannelCard(
                            channel = ch,
                            program = epg[ch.id]?.firstOrNull { System.currentTimeMillis() in it.start until it.end },
                            selected = current?.id == ch.id,
                            onClick = { selectedChannel = ch; vm.loadEpg(ch.id) },
                            onFocus = { selectedChannel = ch; vm.loadEpg(ch.id) },
                        )
                    }
                }
            }
        }
        Column(Modifier.weight(1.25f).fillMaxHeight().padding(end = 18.dp, top = 12.dp, bottom = 12.dp)) {
            if (current == null) {
                EmptyBox("Selecione um canal.")
            } else {
                LivePreviewPane(
                    channel = current,
                    http = container.http,
                    favorite = itemKey(ContentKind.LIVE, current.id) in state.favoriteKeys,
                    onFullscreen = { onChannel(current.id) },
                    onFavorite = { vm.toggleFavorite(itemKey(ContentKind.LIVE, current.id)) },
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(current.num.toString().padStart(3, '0'), color = NtvTextDim, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(current.name, color = NtvText, fontWeight = FontWeight.Black, fontSize = 22.sp, modifier = Modifier.weight(1f))
                    Box(Modifier.clip(RoundedCornerShape(5.dp)).background(app.ntv.player.ui.theme.NtvLive).padding(horizontal = 8.dp, vertical = 3.dp)) {
                        Text("AO VIVO", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (nowProgram != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(nowProgram.title, color = NtvText, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 2)
                    if (!nowProgram.description.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(nowProgram.description, color = NtvTextDim, fontSize = 13.sp, maxLines = 2)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("PROGRAMAÇÃO DO CANAL", color = NtvTextDim, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                if (programs.isEmpty()) {
                    Text("Guia indisponível para este canal.", color = NtvTextDim, fontSize = 13.sp)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(programs, key = { it.start }) { p ->
                            ProgramCard(p, current = System.currentTimeMillis() in p.start until p.end) {}
                        }
                    }
                }
            }
        }
    }
    pinTarget?.let { cat ->
        PinDialog(
            title = "Categoria protegida: ${cat.name}",
            expectedPin = settings.parentalPin,
            onOk = { vm.unlockAdult(); selectedCat = cat.id; favoritesOnly = false; pinTarget = null },
            onDismiss = { pinTarget = null },
        )
    }
}

@Composable
private fun MoviesTab(
    movies: List<Movie>,
    categories: List<Category>,
    favoriteKeys: Set<String>,
    onMovie: (String) -> Unit,
    onPlayMovie: (String) -> Unit,
    onSeeAll: (String?) -> Unit,
    onToggleFav: (String) -> Unit,
) {
    if (movies.isEmpty()) { EmptyBox("Nenhum filme na lista."); return }
    val movieCats = remember(categories) { categories.filter { it.kind == ContentKind.MOVIE }.shelfOrder() }
    val byCat = remember(movies) { movies.groupBy { it.categoryId } }
    val brands = remember(movieCats) { streamingBrands(movieCats) }
    val rated = remember(movies) { movies.filter { !it.rating.isNullOrBlank() }.sortedByDescending { it.rating?.toFloatOrNull() ?: 0f }.take(30) }
    val highlightCats = remember(categories) { categories.filter { app.ntv.player.ui.HIGHLIGHT_REGEX.containsMatchIn(it.name) }.map { it.id }.toSet() }
    val top = remember(movies, rated, highlightCats) { if (rated.isNotEmpty()) rated else movies.filter { it.categoryId in highlightCats }.take(30) }
    val topTitle = if (rated.isNotEmpty()) "Top TMDB" else "Destaques"
    val featured = remember(movies) { movies.firstOrNull { it.backdrop != null } ?: movies.first() }
    val favKey = itemKey(ContentKind.MOVIE, featured.id)
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { listState.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        item {
            HeroBanner(
                title = featured.name,
                badge = "EM CARTAZ",
                backdrop = featured.backdrop ?: featured.poster,
                year = featured.year,
                rating = featured.rating,
                duration = featured.duration,
                plot = featured.plot,
                favorite = favKey in favoriteKeys,
                onPlay = { onPlayMovie(featured.id) },
                onInfo = { onMovie(featured.id) },
                onFavorite = { onToggleFav(favKey) },
            )
        }
        item { StreamingsRow(brands) { cat -> onSeeAll(cat.id) } }
        item {
            if (top.isNotEmpty()) {
                PosterShelf(topTitle, top, { it.id }, onSeeAll = { onSeeAll(null) }) { m -> TvPosterCard(m.name, m.poster, { onMovie(m.id) }, rating = m.rating) }
            }
        }
        item { PosterShelf("Em Cartaz", movies.take(30), { it.id }, onSeeAll = { onSeeAll(null) }) { m -> TvPosterCard(m.name, m.poster, { onMovie(m.id) }, rating = m.rating) } }
        items(movieCats, key = { it.id }) { cat ->
            val items = byCat[cat.id].orEmpty()
            if (items.isNotEmpty()) {
                PosterShelf(cat.name, items.take(30), { it.id }, onSeeAll = { onSeeAll(cat.id) }) { m -> TvPosterCard(m.name, m.poster, { onMovie(m.id) }, rating = m.rating) }
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}

@Composable
private fun SeriesTab(state: MainUiState, onSeries: (String) -> Unit, onContinue: (String, String, String?) -> Unit, onSeeAll: (String?) -> Unit) {
    val series = state.catalog.series
    if (series.isEmpty()) { EmptyBox("Nenhuma série na lista."); return }
    val seriesCats = remember(state.catalog) { state.catalog.categories.filter { it.kind == ContentKind.SERIES }.shelfOrder() }
    val byCat = remember(series) { series.groupBy { it.categoryId } }
    val brands = remember(seriesCats) { streamingBrands(seriesCats) }
    val featured = remember(series) { series.firstOrNull { it.backdrop != null } ?: series.first() }
    val continueSeries = state.continueEntries.filter { it.kind == ContentKind.SERIES }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { listState.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        item {
            HeroBanner(
                title = featured.name,
                badge = "EM EXIBIÇÃO",
                backdrop = featured.backdrop ?: featured.poster,
                year = featured.year,
                plot = featured.plot,
                onPlay = { onSeries(featured.id) },
                onInfo = { onSeries(featured.id) },
                onFavorite = {},
            )
        }
        item { StreamingsRow(brands) { cat -> onSeeAll(cat.id) } }
        if (continueSeries.isNotEmpty()) {
            item {
                SectionHeader("Continuar assistindo")
                LazyRow(contentPadding = PaddingValues(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(continueSeries, key = { it.key }) { e ->
                        TvPosterCard(
                            e.title, e.poster,
                            { onContinue("series", e.itemId, e.episodeId) },
                            progress = if (e.durationMs > 0) e.positionMs.toFloat() / e.durationMs else null,
                        )
                    }
                }
            }
        }
        item { PosterShelf("Em exibição", series.take(30), { it.id }, onSeeAll = { onSeeAll(null) }) { s -> TvPosterCard(s.name, s.poster, { onSeries(s.id) }, rating = s.rating) } }
        items(seriesCats, key = { it.id }) { cat ->
            val items = byCat[cat.id].orEmpty()
            if (items.isNotEmpty()) {
                PosterShelf(cat.name, items.take(30), { it.id }, onSeeAll = { onSeeAll(cat.id) }) { s -> TvPosterCard(s.name, s.poster, { onSeries(s.id) }, rating = s.rating) }
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}

@Composable
private fun KidsTab(catalog: Catalog, onMovie: (String) -> Unit, onSeries: (String) -> Unit) {
    val kidsCats = remember(catalog) { catalog.categories.filter { it.isKids() }.map { it.id }.toSet() }
    val movies = remember(catalog) { catalog.movies.filter { it.categoryId in kidsCats } }
    val series = remember(catalog) { catalog.series.filter { it.categoryId in kidsCats } }
    if (movies.isEmpty() && series.isEmpty()) {
        EmptyBox("Nenhum filme ou série infantil encontrado nesta lista.")
        return
    }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { listState.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(top = 12.dp)) {
        if (movies.isNotEmpty()) {
            item { PosterShelf("Filmes infantis", movies.take(30), { it.id }) { m -> TvPosterCard(m.name, m.poster, { onMovie(m.id) }, rating = m.rating) } }
        }
        if (series.isNotEmpty()) {
            item { PosterShelf("Séries infantis", series.take(30), { it.id }) { s -> TvPosterCard(s.name, s.poster, { onSeries(s.id) }, rating = s.rating) } }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}

@Composable
private fun FavoritesTab(state: MainUiState, onChannel: (String) -> Unit, onMovie: (String) -> Unit, onSeries: (String) -> Unit) {
    val catalog = state.catalog
    val favChannels = remember(catalog, state.favoriteKeys) { catalog.channels.filter { itemKey(ContentKind.LIVE, it.id) in state.favoriteKeys }.sortedBy { it.num } }
    val favMovies = remember(catalog, state.favoriteKeys) { catalog.movies.filter { itemKey(ContentKind.MOVIE, it.id) in state.favoriteKeys } }
    val favSeries = remember(catalog, state.favoriteKeys) { catalog.series.filter { itemKey(ContentKind.SERIES, it.id) in state.favoriteKeys } }
    if (favChannels.isEmpty() && favMovies.isEmpty() && favSeries.isEmpty()) {
        EmptyBox("Sua lista de favoritos está vazia. Toque no coração em canais, filmes e séries.")
        return
    }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { listState.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(top = 12.dp)) {
        if (favMovies.isNotEmpty()) {
            item { PosterShelf("Filmes favoritos", favMovies, { it.id }) { m -> TvPosterCard(m.name, m.poster, { onMovie(m.id) }, rating = m.rating) } }
        }
        if (favSeries.isNotEmpty()) {
            item { PosterShelf("Séries favoritas", favSeries, { it.id }) { s -> TvPosterCard(s.name, s.poster, { onSeries(s.id) }, rating = s.rating) } }
        }
        if (favChannels.isNotEmpty()) {
            item {
                SectionHeader("Canais favoritos")
                LazyRow(contentPadding = PaddingValues(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(favChannels, key = { it.id }) { ch -> TvPosterCard(ch.name, ch.logo, { onChannel(ch.id) }, width = 130.dp) }
                }
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}

@Composable
private fun <T> PosterShelf(title: String, items: List<T>, key: (T) -> Any, onSeeAll: (() -> Unit)? = null, content: @Composable (T) -> Unit) {
    if (items.isEmpty()) return
    val listState = rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        SectionHeader(
            title,
            onSeeAll = onSeeAll,
            onPrev = { scope.launch { listState.animateScrollToItem((listState.firstVisibleItemIndex - 4).coerceAtLeast(0)) } },
            onNext = { scope.launch { listState.animateScrollToItem((listState.firstVisibleItemIndex + 4).coerceAtMost(items.size - 1)) } },
        )
        LazyRow(state = listState, contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = key) { content(it) }
        }
    }
}

@Composable
private fun StreamingsRow(brands: List<StreamingBrand>, onBrand: (Category) -> Unit) {
    if (brands.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        SectionHeader("Streamings")
        LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(brands, key = { it.name }) { b -> BrandTile(b) { onBrand(b.category) } }
        }
    }
}

@Composable
private fun NovidadesTab(state: MainUiState, onMovie: (String) -> Unit, onSeries: (String) -> Unit, onPlayMovie: (String) -> Unit) {
    val releaseCats = remember(state.catalog) { state.catalog.categories.filter { app.ntv.player.ui.RELEASE_REGEX.containsMatchIn(it.name) }.map { it.id }.toSet() }
    val movies = remember(state.catalog, releaseCats) {
        state.catalog.movies.sortedWith(compareByDescending<Movie> { it.categoryId in releaseCats }.thenByDescending { it.noveltyScore() }).take(30)
    }
    val series = remember(state.catalog, releaseCats) {
        state.catalog.series.sortedWith(compareByDescending<Series> { it.categoryId in releaseCats }.thenByDescending { it.noveltyScore() }).take(30)
    }
    if (movies.isEmpty() && series.isEmpty()) { EmptyBox("Nenhum lançamento encontrado nesta lista."); return }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { listState.scrollToItem(0) }
    val featured = movies.firstOrNull()
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        if (featured != null) {
            item {
                HeroBanner(
                    title = featured.name,
                    badge = "LANÇAMENTO",
                    backdrop = featured.backdrop ?: featured.poster,
                    year = featured.year,
                    rating = featured.rating,
                    duration = featured.duration,
                    plot = featured.plot,
                    onPlay = { onPlayMovie(featured.id) },
                    onInfo = { onMovie(featured.id) },
                    onFavorite = {},
                )
            }
        }
        if (movies.isNotEmpty()) {
            item { PosterShelf("Lançamentos · Filmes", movies, { it.id }) { m -> TvPosterCard(m.name, m.poster, { onMovie(m.id) }, rating = m.rating) } }
        }
        if (series.isNotEmpty()) {
            item { PosterShelf("Lançamentos · Séries", series, { it.id }) { s -> TvPosterCard(s.name, s.poster, { onSeries(s.id) }, rating = s.rating) } }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}