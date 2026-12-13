package app.ntv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ntv.player.AppContainer
import app.ntv.player.NtvApp
import app.ntv.player.core.data.CatalogState
import app.ntv.player.core.model.Category
import app.ntv.player.core.model.ContentKind
import app.ntv.player.core.model.Settings
import app.ntv.player.ntvViewModel
import app.ntv.player.ui.components.BackPill
import app.ntv.player.ui.components.CategorySidebarRow
import app.ntv.player.ui.components.ErrorBox
import app.ntv.player.ui.components.LibrarySort
import app.ntv.player.ui.components.LoadingBox
import app.ntv.player.ui.components.PinDialog
import app.ntv.player.ui.components.SortFilterBar
import app.ntv.player.ui.components.TvPosterCard
import app.ntv.player.ui.filtered
import app.ntv.player.ui.isAdult
import app.ntv.player.ui.noveltyScore
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvText
import app.ntv.player.ui.theme.NtvTextDim
import app.ntv.player.ui.theme.ProfileColors
import app.ntv.player.ui.titleYear

class LibraryViewModel(private val container: AppContainer) : ViewModel() {
    fun unlockAdult() { container.catalog.adultUnlocked.value = true }
}

private data class LibItem(
    val id: String,
    val name: String,
    val poster: String?,
    val year: String?,
    val score: Long,
    val rating: String?,
    val progress: Float?,
)

private fun yearOf(year: String?): String? =
    year?.filter { it.isDigit() }?.take(4)?.takeIf { it.length == 4 }

private val LIB_YEAR_REGEX = Regex("\\((\\d{4})\\)")

private fun itemYear(year: String?, name: String): String? =
    year ?: LIB_YEAR_REGEX.find(name)?.groupValues?.get(1)

@Composable
fun LibraryScreen(kind: String, initialCategoryId: String?, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val vm: LibraryViewModel = ntvViewModel { LibraryViewModel(it) }
    val container = (LocalContext.current.applicationContext as NtvApp).container
    val catalogState by container.catalog.state.collectAsStateWithLifecycle()
    val unlocked by container.catalog.adultUnlocked.collectAsStateWithLifecycle()
    val settings by container.prefs.settings.collectAsStateWithLifecycle(initialValue = Settings())
    val profiles by container.library.profiles.collectAsStateWithLifecycle()
    val activeId by container.prefs.activeProfileId.collectAsStateWithLifecycle(initialValue = null)
    val library by container.library.library.collectAsStateWithLifecycle()

    var selectedCat by remember { mutableStateOf(initialCategoryId) }
    var pinTarget by remember { mutableStateOf<Category?>(null) }
    var sort by remember { mutableStateOf(LibrarySort.LANCAMENTO) }
    var yearFilter by remember { mutableStateOf<String?>(null) }

    val contentKind = if (kind == "movie") ContentKind.MOVIE else ContentKind.SERIES
    val title = if (kind == "movie") "Filmes" else "Séries"

    when (val cs = catalogState) {
        CatalogState.Idle, CatalogState.Loading -> LoadingBox("Carregando $title…")
        is CatalogState.Error -> ErrorBox(cs.message)
        is CatalogState.Ready -> {
            val kidsProfile = profiles.firstOrNull { it.id == activeId }?.kids == true
            val catalog = cs.catalog.filtered(kidsProfile, unlocked)
            val cats = catalog.categories.filter { it.kind == contentKind }
            val counts = remember(catalog, kind) {
                if (kind == "movie") catalog.movies.groupingBy { it.categoryId }.eachCount()
                else catalog.series.groupingBy { it.categoryId }.eachCount()
            }

            val base = remember(catalog, selectedCat, library, kind) {
                fun progress(key: String): Float? {
                    val p = library.progress[key]
                    return if (p != null && p.durationMs > 0) p.positionMs.toFloat() / p.durationMs else null
                }
                val inCat = { cid: String -> selectedCat == null || cid == selectedCat }
                if (kind == "movie") {
                    catalog.movies.filter { inCat(it.categoryId) }.map {
                        LibItem(it.id, it.name, it.poster, itemYear(it.year, it.name), it.noveltyScore(), it.rating, progress("movie:${it.id}"))
                    }
                } else {
                    catalog.series.filter { inCat(it.categoryId) }.map {
                        LibItem(it.id, it.name, it.poster, itemYear(it.year, it.name), it.noveltyScore(), it.rating, progress("series:${it.id}"))
                    }
                }
            }
            val years = remember(base) { base.mapNotNull { yearOf(it.year) }.distinct().sortedByDescending { it } }
            val shown = remember(base, sort, yearFilter) {
                val filtered = if (yearFilter == null) base else base.filter { yearOf(it.year) == yearFilter }
                when (sort) {
                    LibrarySort.LANCAMENTO -> filtered.sortedByDescending { it.score }
                    LibrarySort.ANO -> filtered.sortedWith(compareByDescending<LibItem> { titleYear(it.year) }.thenByDescending { it.score })
                    LibrarySort.AZ -> filtered.sortedBy { it.name.lowercase() }
                }
            }

            Column(Modifier.fillMaxSize().background(NtvBackground)) {
                BackPill(title, onBack)
                Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.width(220.dp).fillMaxHeight().background(NtvSurface.copy(alpha = 0.4f)).padding(12.dp),
                    ) {
                        Text(
                            "CATEGORIAS",
                            color = NtvTextDim,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            item {
                                CategorySidebarRow("Todas", counts.values.sum(), NtvAccent, selected = selectedCat == null, locked = false) {
                                    selectedCat = null
                                }
                            }
                            items(cats, key = { it.id }) { cat ->
                                val locked = settings.parentalEnabled && cat.isAdult() && !unlocked
                                CategorySidebarRow(
                                    cat.name,
                                    counts[cat.id] ?: 0,
                                    ProfileColors[cat.id.hashCode().mod(ProfileColors.size)],
                                    selected = selectedCat == cat.id,
                                    locked = locked,
                                ) {
                                    if (locked) pinTarget = cat else selectedCat = cat.id
                                }
                            }
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 14.dp)) {
                        SortFilterBar(sort, { sort = it }, years, yearFilter, { yearFilter = it }, shown.size)
                        if (shown.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Nenhum título encontrado.", color = NtvTextDim)
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 118.dp),
                                contentPadding = PaddingValues(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(shown, key = { it.id }) { item ->
                                    TvPosterCard(
                                        title = item.name,
                                        imageUrl = item.poster,
                                        onClick = { onOpen(item.id) },
                                        rating = item.rating,
                                        progress = item.progress,
                                        width = 118.dp,
                                    )
                                }
                            }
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
            onOk = { vm.unlockAdult(); selectedCat = cat.id; pinTarget = null },
            onDismiss = { pinTarget = null },
        )
    }
}