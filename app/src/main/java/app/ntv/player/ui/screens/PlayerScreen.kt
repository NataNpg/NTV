package app.ntv.player.ui.screens

import android.app.Activity
import android.content.Context
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.state.rememberPresentationState
import app.ntv.player.AppContainer
import app.ntv.player.PlayerRoute
import app.ntv.player.core.data.CatalogState
import app.ntv.player.core.model.AspectMode
import app.ntv.player.core.model.Channel
import app.ntv.player.core.model.ContentKind
import app.ntv.player.core.model.Episode
import app.ntv.player.core.model.ProgressEntry
import app.ntv.player.core.model.PlaylistConfig
import app.ntv.player.core.model.Settings
import app.ntv.player.core.model.itemKey
import app.ntv.player.ntvViewModel
import app.ntv.player.ui.components.tvFocus
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvAccentLight
import app.ntv.player.ui.theme.NtvError
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvText
import app.ntv.player.ui.theme.NtvTextDim
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUi(
    val title: String = "",
    val subtitle: String = "",
    val isLive: Boolean = false,
    val loading: Boolean = true,
    val error: String? = null,
)

data class PlaybackInfo(
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

class PlayerViewModel(
    private val container: AppContainer,
    private val route: PlayerRoute,
    context: Context,
) : ViewModel() {
    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(context)
                .setDataSourceFactory(OkHttpDataSource.Factory(container.http).setUserAgent("NTV/1.0")),
        )
        .build()

    val settings = container.prefs.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())

    private val _ui = MutableStateFlow(PlayerUi())
    val ui = _ui.asStateFlow()

    private val _playback = MutableStateFlow(PlaybackInfo())
    val playback = _playback.asStateFlow()

    private val _channels = MutableStateFlow<List<Channel>>(emptyList())
    val channels = _channels.asStateFlow()

    private val _episodes = MutableStateFlow<List<Episode>>(emptyList())
    val episodes = _episodes.asStateFlow()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex = _currentIndex.asStateFlow()

    private val _favorite = MutableStateFlow(false)
    val favorite = _favorite.asStateFlow()

    private fun favKey(): String = when (route.kind) {
        "live" -> itemKey(ContentKind.LIVE, _channels.value.getOrNull(_currentIndex.value)?.id ?: route.id)
        "movie" -> itemKey(ContentKind.MOVIE, route.id)
        else -> itemKey(ContentKind.SERIES, route.id)
    }

    private var contentTitle = ""
    private var contentPoster: String? = null
    private var seriesName = ""
    private var lastItemId: String? = null
    private var lastPosition = 0L
    private var lastDuration = 0L

    init {
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val newId = mediaItem?.mediaId ?: return
                if (lastItemId != null && lastItemId != newId && !ui.value.isLive) {
                    val pos = if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) lastDuration else lastPosition
                    saveEntry(lastItemId!!, pos, lastDuration)
                }
                lastItemId = newId
                if (route.kind == "series") {
                    val idx = _episodes.value.indexOfFirst { it.id == newId }
                    if (idx >= 0) {
                        _currentIndex.value = idx
                        _ui.value = _ui.value.copy(subtitle = episodeSubtitle(idx))
                    }
                } else if (route.kind == "live") {
                    val idx = _channels.value.indexOfFirst { it.id == newId }
                    if (idx >= 0) {
                        _currentIndex.value = idx
                        val ch = _channels.value[idx]
                        _ui.value = _ui.value.copy(title = ch.name, subtitle = "Canal ${ch.num}")
                    }
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) saveEntry(lastItemId, lastDuration, lastDuration)
            }

            override fun onPlayerError(error: PlaybackException) {
                _ui.value = _ui.value.copy(
                    loading = false,
                    error = "Não foi possível reproduzir este conteúdo (${error.errorCodeName}). Verifique a conexão ou tente outro.",
                )
            }
        })
        viewModelScope.launch {
            val state = container.catalog.state.first { it is CatalogState.Ready || it is CatalogState.Error }
            if (state is CatalogState.Error) {
                _ui.value = _ui.value.copy(loading = false, error = state.message)
                return@launch
            }
            val catalog = (state as CatalogState.Ready).catalog
            when (route.kind) {
                "live" -> {
                    val ch = catalog.channels.find { it.id == route.id }
                    if (ch == null) {
                        _ui.value = _ui.value.copy(loading = false, error = "Canal não encontrado na lista.")
                        return@launch
                    }
                    val zap = catalog.channels.filter { it.categoryId == ch.categoryId }.ifEmpty { listOf(ch) }
                    _channels.value = zap
                    _currentIndex.value = zap.indexOfFirst { it.id == ch.id }.coerceAtLeast(0)
                    contentTitle = ch.name
                    _ui.value = PlayerUi(title = ch.name, subtitle = "Canal ${ch.num}", isLive = true, loading = false)
                    player.setMediaItem(mediaItem(ch.streamUrl, ch.id))
                }
                "movie" -> {
                    val m = catalog.movies.find { it.id == route.id }
                    if (m == null) {
                        _ui.value = _ui.value.copy(loading = false, error = "Filme não encontrado na lista.")
                        return@launch
                    }
                    contentTitle = m.name
                    contentPoster = m.poster
                    val resume = container.library.library.value.progress[itemKey(ContentKind.MOVIE, route.id)]
                    val pos = resume?.positionMs ?: 0L
                    _ui.value = PlayerUi(title = m.name, subtitle = "Filme", loading = false)
                    player.setMediaItem(mediaItem(m.streamUrl, m.id), pos)
                }
                else -> {
                    val base = catalog.series.find { it.id == route.id }
                    val cfg = container.catalog.config
                    val s = if (base != null && cfg is PlaylistConfig.Xtream && base.seasons.isEmpty()) {
                        runCatching { container.xtream.seriesInfo(cfg, base) }.getOrDefault(base)
                    } else base
                    val eps = s?.seasons?.flatMap { it.episodes }.orEmpty()
                    if (s == null || eps.isEmpty()) {
                        _ui.value = _ui.value.copy(loading = false, error = "Série sem episódios disponíveis.")
                        return@launch
                    }
                    seriesName = s.name
                    contentTitle = s.name
                    contentPoster = s.poster
                    _episodes.value = eps
                    val progress = container.library.library.value.progress[itemKey(ContentKind.SERIES, route.id)]
                    val startId = route.episodeId ?: progress?.episodeId ?: eps.first().id
                    val idx = eps.indexOfFirst { it.id == startId }.coerceAtLeast(0)
                    _currentIndex.value = idx
                    val pos = if (progress?.episodeId == eps[idx].id) progress.positionMs else 0L
                    _ui.value = PlayerUi(title = s.name, subtitle = episodeSubtitle(idx), loading = false)
                    player.setMediaItems(eps.map { mediaItem(it.streamUrl, it.id) }, idx, pos)
                }
            }
            lastItemId = player.currentMediaItem?.mediaId
            player.prepare()
            player.playWhenReady = true
        }
        viewModelScope.launch {
            while (isActive) {
                delay(500)
                val dur = player.duration.coerceAtLeast(0L)
                lastPosition = player.currentPosition
                lastDuration = dur
                _playback.value = PlaybackInfo(
                    playing = player.isPlaying,
                    buffering = player.playbackState == Player.STATE_BUFFERING,
                    positionMs = player.currentPosition,
                    durationMs = dur,
                )
            }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(5000)
                if (player.isPlaying) saveEntry(lastItemId, lastPosition, lastDuration)
            }
        }
        viewModelScope.launch {
            combine(container.library.library, _currentIndex, _channels) { lib, _, _ -> favKey() in lib.favorites }
                .collect { _favorite.value = it }
        }
        viewModelScope.launch {
            settings.collect { player.pauseAtEndOfMediaItems = !it.autoNext }
        }
    }

    private fun episodeSubtitle(idx: Int): String {
        val ep = _episodes.value.getOrNull(idx) ?: return ""
        return "E${ep.num} · ${ep.title}"
    }

    private fun mediaItem(url: String, id: String): MediaItem =
        MediaItem.Builder().setUri(url).setMediaId(id)
            .apply { if (url.substringBefore('?').endsWith(".ts")) setMimeType(MimeTypes.VIDEO_MP2T) }
            .build()

    private fun saveEntry(itemId: String?, positionMs: Long, durationMs: Long) {
        if (ui.value.isLive || itemId == null || durationMs <= 0) return
        val kind = if (route.kind == "movie") ContentKind.MOVIE else ContentKind.SERIES
        val title = if (kind == ContentKind.SERIES) {
            val ep = _episodes.value.find { it.id == itemId }
            if (ep != null) "$seriesName · E${ep.num}" else contentTitle
        } else contentTitle
        val entry = ProgressEntry(
            key = favKey(),
            kind = kind,
            itemId = route.id,
            title = title,
            poster = contentPoster,
            positionMs = positionMs.coerceIn(0, durationMs),
            durationMs = durationMs,
            updatedAt = System.currentTimeMillis(),
            episodeId = if (kind == ContentKind.SERIES) itemId else null,
            seriesId = if (kind == ContentKind.SERIES) route.id else null,
        )
        container.scope.launch { container.library.saveProgress(entry) }
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekBy(ms: Long) {
        val dur = player.duration.coerceAtLeast(0L)
        player.seekTo((player.currentPosition + ms).coerceIn(0, dur))
    }

    fun seekTo(ms: Long) {
        player.seekTo(ms.coerceIn(0, player.duration.coerceAtLeast(0L)))
    }

    fun zap(delta: Int) {
        val list = _channels.value
        if (list.isEmpty()) return
        zapTo((_currentIndex.value + delta + list.size) % list.size)
    }

    fun zapTo(index: Int) {
        val ch = _channels.value.getOrNull(index) ?: return
        _currentIndex.value = index
        _ui.value = _ui.value.copy(title = ch.name, subtitle = "Canal ${ch.num}", error = null)
        player.setMediaItem(mediaItem(ch.streamUrl, ch.id))
        player.prepare()
        player.playWhenReady = true
    }

    fun playEpisode(id: String) {
        val idx = _episodes.value.indexOfFirst { it.id == id }
        if (idx < 0) return
        saveEntry(lastItemId, lastPosition, lastDuration)
        _currentIndex.value = idx
        _ui.value = _ui.value.copy(subtitle = episodeSubtitle(idx), error = null)
        player.seekToDefaultPosition(idx)
        player.playWhenReady = true
    }

    fun toggleFavorite() {
        container.scope.launch { container.library.toggleFavorite(favKey()) }
    }

    fun retry() {
        _ui.value = _ui.value.copy(error = null)
        player.prepare()
        player.playWhenReady = true
    }

    override fun onCleared() {
        saveEntry(lastItemId, lastPosition, lastDuration)
        player.release()
    }
}

@Composable
fun PlayerScreen(route: PlayerRoute, onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: PlayerViewModel = ntvViewModel { PlayerViewModel(it, route, context.applicationContext) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val channels by vm.channels.collectAsStateWithLifecycle()
    val episodes by vm.episodes.collectAsStateWithLifecycle()
    val currentIndex by vm.currentIndex.collectAsStateWithLifecycle()
    val favorite by vm.favorite.collectAsStateWithLifecycle()

    var overlayVisible by remember { mutableStateOf(true) }
    var listOpen by remember { mutableStateOf(false) }
    var dragPos by remember { mutableStateOf<Float?>(null) }
    val focusRequester = remember { FocusRequester() }

    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler { onBack() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    LaunchedEffect(overlayVisible, playback.playing) {
        if (overlayVisible && playback.playing) {
            delay(4000)
            overlayVisible = false
            listOpen = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.DirectionCenter, Key.Enter -> {
                        if (!overlayVisible) overlayVisible = true else vm.togglePlayPause()
                        true
                    }
                    Key.DirectionLeft -> {
                        if (ui.isLive) vm.zap(-1) else { vm.seekBy(-10_000); overlayVisible = true }
                        true
                    }
                    Key.DirectionRight -> {
                        if (ui.isLive) vm.zap(1) else { vm.seekBy(10_000); overlayVisible = true }
                        true
                    }
                    Key.DirectionUp -> {
                        if (ui.isLive || route.kind == "series") { listOpen = true; overlayVisible = true }
                        true
                    }
                    Key.DirectionDown -> { listOpen = false; overlayVisible = false; true }
                    else -> { overlayVisible = true; false }
                }
            }
            .pointerInput(Unit) { detectTapGestures { overlayVisible = !overlayVisible } },
    ) {
        val presentation = rememberPresentationState(vm.player)
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val maxW = maxWidth
            val maxH = maxHeight
            val vs = presentation.videoSizeDp
            val ar = if (vs != null && vs.width > 0f && vs.height > 0f) vs.width / vs.height else 16f / 9f
            val (w, h) = when (settings.aspect) {
                AspectMode.ORIGINAL -> { val ww = minOf(maxW, maxH * ar); ww to ww / ar }
                AspectMode.PREENCHER -> { val ww = maxOf(maxW, maxH * ar); ww to ww / ar }
                AspectMode.ESTICAR -> maxW to maxH
            }
            Box(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
                PlayerSurface(vm.player, Modifier.size(w, h))
                if (presentation.coverSurface) Box(Modifier.fillMaxSize().background(Color.Black))
            }
        }

        if (playback.buffering && ui.error == null && !ui.loading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = NtvAccentLight)
        }
        if (ui.loading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = NtvAccentLight)
        }

        if (ui.error != null) {
            Column(
                Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(ui.error!!, color = NtvText, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = vm::retry, colors = ButtonDefaults.buttonColors(containerColor = NtvAccent)) {
                        Text("Tentar de novo")
                    }
                    TextButton(onClick = onBack) { Text("Voltar", color = NtvTextDim) }
                }
            }
        }

        if (overlayVisible && ui.error == null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent)))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = NtvText)
                }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(ui.title, color = NtvText, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                    if (ui.subtitle.isNotBlank()) {
                        Text(ui.subtitle, color = NtvTextDim, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                    }
                }
                IconButton(onClick = vm::toggleFavorite) {
                    Icon(
                        if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        "Favorito",
                        tint = if (favorite) NtvError else NtvText,
                    )
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .padding(horizontal = 24.dp, vertical = 14.dp),
            ) {
                if (!ui.isLive && playback.durationMs > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatTime(dragPos?.toLong() ?: playback.positionMs), color = NtvTextDim, fontSize = 12.sp)
                        Slider(
                            value = dragPos ?: playback.positionMs.toFloat(),
                            onValueChange = { dragPos = it },
                            onValueChangeFinished = { dragPos?.let { vm.seekTo(it.toLong()) }; dragPos = null },
                            valueRange = 0f..playback.durationMs.toFloat(),
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                            colors = SliderDefaults.colors(thumbColor = NtvAccentLight, activeTrackColor = NtvAccent),
                        )
                        Text(formatTime(playback.durationMs), color = NtvTextDim, fontSize = 12.sp)
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (ui.isLive) {
                        IconButton(onClick = { vm.zap(-1) }) { Icon(Icons.Filled.SkipPrevious, "Canal anterior", tint = NtvText) }
                    } else {
                        IconButton(onClick = { vm.seekBy(-10_000) }) { Icon(Icons.Filled.Replay10, "Voltar 10s", tint = NtvText) }
                    }
                    IconButton(
                        onClick = vm::togglePlayPause,
                        modifier = Modifier.padding(horizontal = 16.dp).size(56.dp).clip(CircleShape).background(NtvAccent),
                    ) {
                        Icon(
                            if (playback.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            if (playback.playing) "Pausar" else "Reproduzir",
                            tint = NtvText,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    if (ui.isLive) {
                        IconButton(onClick = { vm.zap(1) }) { Icon(Icons.Filled.SkipNext, "Próximo canal", tint = NtvText) }
                    } else {
                        IconButton(onClick = { vm.seekBy(10_000) }) { Icon(Icons.Filled.Forward10, "Avançar 10s", tint = NtvText) }
                    }
                }
                Text(
                    if (ui.isLive) "OK pausa · ◀ ▶ troca de canal · ▲ lista de canais · Voltar fecha"
                    else "OK pausa · ◀ ▶ volta e avança 10s · Voltar fecha",
                    color = NtvTextDim,
                    fontSize = 11.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (listOpen && ui.error == null) {
            Column(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(320.dp)
                    .background(NtvSurface.copy(alpha = 0.96f))
                    .padding(12.dp),
            ) {
                Text(
                    if (ui.isLive) "Canais" else "Episódios",
                    color = NtvAccentLight,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (ui.isLive) {
                        itemsIndexed(channels, key = { _, c -> c.id }) { idx, ch ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .tvFocus(RoundedCornerShape(8.dp))
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (idx == currentIndex) NtvAccent else Color.Transparent)
                                    .clickable { vm.zapTo(idx) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(ch.num.toString().padStart(3, '0'), color = NtvTextDim, fontSize = 12.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(ch.name, color = NtvText, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                            }
                        }
                    } else {
                        itemsIndexed(episodes, key = { _, e -> e.id }) { idx, ep ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .tvFocus(RoundedCornerShape(8.dp))
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (idx == currentIndex) NtvAccent else Color.Transparent)
                                    .clickable { vm.playEpisode(ep.id) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("E${ep.num}", color = NtvTextDim, fontSize = 12.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(ep.title, color = NtvText, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}