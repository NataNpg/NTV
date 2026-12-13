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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ntv.player.AppContainer
import app.ntv.player.core.data.CatalogState
import app.ntv.player.core.model.Category
import app.ntv.player.core.model.Channel
import app.ntv.player.core.model.ContentKind
import app.ntv.player.core.model.EpgProgram
import app.ntv.player.ntvViewModel
import app.ntv.player.ui.components.ErrorBox
import app.ntv.player.ui.components.LoadingBox
import app.ntv.player.ui.components.PinDialog
import app.ntv.player.ui.components.TopBar
import app.ntv.player.ui.components.tvFocus
import app.ntv.player.ui.filtered
import app.ntv.player.ui.isAdult
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvAccentLight
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvLive
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvSurfaceHigh
import app.ntv.player.ui.theme.NtvText
import app.ntv.player.ui.theme.NtvTextDim
import coil3.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class LiveViewModel(private val container: AppContainer) : ViewModel() {
    val epg = container.catalog.epg

    fun loadEpg(channel: Channel) {
        viewModelScope.launch { container.catalog.epgNow(channel.id) }
    }

    fun unlockAdult() { container.catalog.adultUnlocked.value = true }
}

@Composable
fun LiveScreen(initialCategoryId: String?, onPlay: (String) -> Unit, onBack: () -> Unit) {
    val vm: LiveViewModel = ntvViewModel { LiveViewModel(it) }
    val container = (androidx.compose.ui.platform.LocalContext.current.applicationContext as app.ntv.player.NtvApp).container
    val catalogState by container.catalog.state.collectAsStateWithLifecycle()
    val unlocked by container.catalog.adultUnlocked.collectAsStateWithLifecycle()
    val settings by container.prefs.settings.collectAsStateWithLifecycle(initialValue = app.ntv.player.core.model.Settings())
    val profiles by container.library.profiles.collectAsStateWithLifecycle()
    val activeId by container.prefs.activeProfileId.collectAsStateWithLifecycle(initialValue = null)
    val epg by vm.epg.collectAsStateWithLifecycle()

    var selectedCat by remember { mutableStateOf(initialCategoryId) }
    var query by remember { mutableStateOf("") }
    var pinTarget by remember { mutableStateOf<Category?>(null) }

    when (val cs = catalogState) {
        CatalogState.Idle, CatalogState.Loading -> LoadingBox("Carregando canais…")
        is CatalogState.Error -> ErrorBox(cs.message)
        is CatalogState.Ready -> {
            val kidsProfile = profiles.firstOrNull { it.id == activeId }?.kids == true
            val catalog = cs.catalog.filtered(kidsProfile, unlocked)
            val cats = catalog.categories.filter { it.kind == ContentKind.LIVE }
            val channels = catalog.channels
                .filter { selectedCat == null || it.categoryId == selectedCat }
                .filter {
                    query.isBlank() || it.name.contains(query, true) ||
                        (query.toIntOrNull() != null && it.num == query.toIntOrNull())
                }
                .sortedBy { it.num }

            Column(Modifier.fillMaxSize().background(NtvBackground)) {
                TopBar("Ao Vivo", onBack)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Buscar canais por nome ou número") },
                    leadingIcon = { Icon(Icons.Filled.Search, null, tint = NtvTextDim) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCat == null,
                            onClick = { selectedCat = null },
                            label = { Text("Todos") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NtvAccent, selectedLabelColor = NtvText),
                        )
                    }
                    items(cats, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCat == cat.id,
                            onClick = {
                                if (settings.parentalEnabled && cat.isAdult() && !unlocked) pinTarget = cat
                                else selectedCat = cat.id
                            },
                            label = { Text(cat.name, maxLines = 1) },
                            leadingIcon = if (cat.isAdult() && !unlocked) {
                                { Icon(Icons.Filled.Lock, null, Modifier.size(14.dp), tint = NtvTextDim) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NtvAccent, selectedLabelColor = NtvText),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (channels.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Nenhum canal encontrado.", color = NtvTextDim)
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(channels, key = { it.id }) { channel ->
                            ChannelRow(
                                channel = channel,
                                programs = epg[channel.id],
                                onFocus = { vm.loadEpg(channel) },
                                onClick = { onPlay(channel.id) },
                            )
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

@Composable
private fun ChannelRow(channel: Channel, programs: List<EpgProgram>?, onFocus: () -> Unit, onClick: () -> Unit) {
    val now = programs?.firstOrNull { System.currentTimeMillis() in it.start until it.end }
    Row(
        Modifier
            .fillMaxWidth()
            .tvFocus(RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(NtvSurface)
            .onFocusChanged { if (it.isFocused) onFocus() }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            channel.num.toString().padStart(3, '0'),
            color = NtvAccentLight,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.width(48.dp),
        )
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(NtvSurfaceHigh), contentAlignment = Alignment.Center) {
            if (channel.logo != null) {
                AsyncImage(model = channel.logo, contentDescription = null, modifier = Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
            } else {
                Icon(Icons.Filled.PlayArrow, null, tint = NtvTextDim)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(channel.name, color = NtvText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (now != null) {
                val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                Text(
                    "${fmt.format(Date(now.start))} · ${now.title}",
                    color = NtvTextDim,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            Modifier.clip(RoundedCornerShape(6.dp)).background(NtvLive.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text("AO VIVO", color = NtvLive, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}