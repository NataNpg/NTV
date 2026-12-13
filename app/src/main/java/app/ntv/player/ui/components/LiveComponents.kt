package app.ntv.player.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.state.rememberPresentationState
import app.ntv.player.core.model.Channel
import app.ntv.player.core.model.EpgProgram
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvAccentLight
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvLive
import app.ntv.player.ui.theme.NtvOutline
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvSurfaceHigh
import app.ntv.player.ui.theme.NtvText
import app.ntv.player.ui.theme.NtvTextDim
import coil3.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import okhttp3.OkHttpClient

@Composable
fun CategorySidebarRow(name: String, count: Int, color: Color, selected: Boolean, locked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .tvFocus(RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) NtvAccent.copy(alpha = 0.22f) else Color.Transparent)
            .border(BorderStroke(if (selected) 1.5.dp else 0.dp, if (selected) NtvAccentLight else Color.Transparent), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(color.copy(alpha = 0.9f)), contentAlignment = Alignment.Center) {
            Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(name, color = NtvText, fontSize = 13.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (locked) {
            Text("🔒", fontSize = 11.sp)
            Spacer(Modifier.width(5.dp))
        }
        Text(count.toString(), color = NtvTextDim, fontSize = 12.sp)
    }
}

@Composable
fun ChannelCard(
    channel: Channel,
    program: EpgProgram?,
    selected: Boolean,
    onClick: () -> Unit,
    onFocus: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val active = selected || focused || hovered
    LaunchedEffect(hovered) { if (hovered) onFocus() }
    val shape = RoundedCornerShape(12.dp)
    val badges = remember(channel.name) { qualityBadges(channel.name) }
    Row(
        Modifier
            .fillMaxWidth()
            .glowBorder(active, shape)
            .clip(shape)
            .background(if (selected) NtvSurfaceHigh else NtvSurface)
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() }
            .hoverable(interaction)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(channel.num.toString().padStart(3, '0'), color = NtvTextDim, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(32.dp))
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)).background(Color.White), contentAlignment = Alignment.Center) {
            var logoFailed by remember(channel.id) { mutableStateOf(false) }
            if (channel.logo != null && !logoFailed) {
                AsyncImage(
                    model = channel.logo,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(4.dp),
                    contentScale = ContentScale.Fit,
                    onError = { logoFailed = true },
                )
            } else {
                Text(channel.name.filter { it.isLetterOrDigit() }.take(2).uppercase(), color = NtvBackground, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(channel.name, color = NtvText, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (badges.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        badges.forEach { (label, color) -> QualityBadge(label, color) }
                    }
                }
            }
            if (program != null) {
                Spacer(Modifier.height(2.dp))
                Text(program.title, color = NtvTextDim, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val now = System.currentTimeMillis()
                if (now in program.start until program.end && program.end > program.start) {
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(2.dp)).background(NtvSurfaceHigh)) {
                        Box(Modifier.fillMaxWidth(((now - program.start).toFloat() / (program.end - program.start)).coerceIn(0f, 1f)).height(2.dp).background(NtvAccentLight))
                    }
                }
            }
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Text("Ao Vivo", color = NtvAccentLight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun LivePreviewPane(
    channel: Channel,
    http: OkHttpClient,
    favorite: Boolean,
    onFullscreen: () -> Unit,
    onFavorite: () -> Unit,
) {
    val context = LocalContext.current
    val player = remember(channel.id) {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(context).setDataSourceFactory(OkHttpDataSource.Factory(http).setUserAgent("NTV/1.0")))
            .build()
            .apply {
                val item = MediaItem.Builder().setUri(channel.streamUrl).setMediaId(channel.id)
                    .apply { if (channel.streamUrl.substringBefore('?').endsWith(".ts")) setMimeType(MimeTypes.VIDEO_MP2T) }
                    .build()
                setMediaItem(item)
                prepare()
                playWhenReady = true
            }
    }
    DisposableEffect(channel.id) {
        onDispose { player.release() }
    }
    var playing by remember { mutableStateOf(true) }
    var muted by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlaybackStateChanged(state: Int) { buffering = state == Player.STATE_BUFFERING }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    val presentation = rememberPresentationState(player)
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)).background(Color.Black)) {
        PlayerSurface(player, Modifier.fillMaxSize())
        if (presentation.coverSurface) Box(Modifier.fillMaxSize().background(Color.Black))
        if (buffering) CircularProgressIndicator(Modifier.align(Alignment.Center).size(36.dp), color = NtvAccentLight, strokeWidth = 3.dp)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent, Color.Black.copy(alpha = 0.6f)))))
        Row(Modifier.align(Alignment.TopStart).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(5.dp)).background(NtvLive).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White))
                    Spacer(Modifier.width(5.dp))
                    Text("AO VIVO", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(channel.name, color = NtvText, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            PreviewControl(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pausar" else "Reproduzir") {
                if (player.isPlaying) player.pause() else player.play()
            }
            Spacer(Modifier.width(14.dp))
            PreviewControl(if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, "Volume") {
                muted = !muted
                player.volume = if (muted) 0f else 1f
            }
            Spacer(Modifier.width(14.dp))
            PreviewControl(if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favorito", tint = if (favorite) NtvAccentLight else NtvText, onClick = onFavorite)
            Spacer(Modifier.width(14.dp))
            PreviewControl(Icons.Filled.Fullscreen, "Tela cheia", onClick = onFullscreen)
        }
    }
}

@Composable
private fun PreviewControl(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, tint: Color = NtvText, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).tvFocus(CircleShape).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun ProgramCard(program: EpgProgram, current: Boolean, onClick: () -> Unit) {
    val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dayFmt = remember { SimpleDateFormat("dd/MM", Locale.getDefault()) }
    Column(
        Modifier
            .fillMaxWidth()
            .tvFocus(RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(if (current) NtvAccent.copy(alpha = 0.18f) else NtvSurface)
            .border(BorderStroke(if (current) 1.5.dp else 1.dp, if (current) NtvAccentLight else NtvOutline), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Text("${dayFmt.format(Date(program.start))} · ${fmt.format(Date(program.start))} – ${fmt.format(Date(program.end))}", color = NtvAccentLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(program.title, color = NtvText, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!program.description.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(program.description, color = NtvTextDim, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}