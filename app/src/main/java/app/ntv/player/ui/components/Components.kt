package app.ntv.player.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvAccentLight
import app.ntv.player.ui.theme.NtvError
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvSurfaceHigh
import app.ntv.player.ui.theme.NtvText
import app.ntv.player.ui.theme.NtvTextDim
import coil3.compose.AsyncImage

@Composable
fun Modifier.tvFocus(
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(14.dp),
    onActive: (() -> Unit)? = null,
): Modifier {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val active = focused || hovered
    LaunchedEffect(active) { if (active) onActive?.invoke() }
    return this
        .onFocusChanged { focused = it.isFocused }
        .hoverable(interaction)
        .border(
            BorderStroke(if (active) 2.5.dp else 0.dp, if (active) NtvAccentLight else Color.Transparent),
            shape,
        )
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = NtvText)
            }
            Spacer(Modifier.width(8.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = NtvText, modifier = Modifier.weight(1f))
        actions()
    }
}

@Composable
fun PosterCard(
    title: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    progress: Float? = null,
) {
    Column(
        modifier
            .width(150.dp)
            .tvFocus()
            .clip(RoundedCornerShape(14.dp))
            .background(NtvSurface)
            .clickable(onClick = onClick)
            .padding(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp)).background(NtvSurfaceHigh)) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(Icons.Filled.Image, null, tint = NtvTextDim, modifier = Modifier.align(Alignment.Center).size(40.dp))
            }
            if (progress != null && progress > 0f) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                    color = NtvAccentLight,
                    trackColor = Color.Black.copy(alpha = 0.5f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.bodySmall, color = NtvText, maxLines = 2, overflow = TextOverflow.Ellipsis, minLines = 2)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = NtvTextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun <T> Shelf(title: String, items: List<T>, key: (T) -> Any, itemContent: @Composable (T) -> Unit) {
    if (items.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = NtvText,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(items, key = key) { itemContent(it) }
        }
    }
}

@Composable
fun LoadingBox(label: String = "Carregando…") {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = NtvAccentLight)
            Spacer(Modifier.height(14.dp))
            Text(label, color = NtvTextDim, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun ErrorBox(message: String, onRetry: (() -> Unit)? = null) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, color = NtvError, style = MaterialTheme.typography.bodyLarge)
            if (onRetry != null) {
                Spacer(Modifier.height(16.dp))
                Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = NtvAccent)) {
                    Text("Tentar de novo")
                }
            }
        }
    }
}

@Composable
fun EmptyBox(message: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(message, color = NtvTextDim, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun PinDialog(title: String, expectedPin: String, onOk: () -> Unit, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(20.dp)).background(NtvSurface).padding(24.dp).width(320.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = NtvText, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin = it; error = false } },
                label = { Text("Senha (4 a 6 números)") },
                singleLine = true,
                isError = error,
            )
            if (error) {
                Spacer(Modifier.height(6.dp))
                Text("Senha incorreta.", color = NtvError, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onClick = onDismiss) { Text("Cancelar", color = NtvTextDim) }
                Button(
                    onClick = { if (pin == expectedPin) onOk() else error = true },
                    colors = ButtonDefaults.buttonColors(containerColor = NtvAccent),
                ) { Text("Confirmar") }
            }
        }
    }
}

@Composable
fun PlayButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.tvFocus(RoundedCornerShape(12.dp)),
        colors = ButtonDefaults.buttonColors(containerColor = NtvAccent),
        shape = RoundedCornerShape(12.dp),
    ) {
        Icon(Icons.Filled.PlayArrow, null)
        Spacer(Modifier.width(6.dp))
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ChannelSearchRow(num: Int, name: String, logo: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp)
            .tvFocus(RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(NtvSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            num.toString().padStart(3, '0'),
            color = NtvAccentLight,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(48.dp),
        )
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(NtvSurfaceHigh), contentAlignment = Alignment.Center) {
            if (logo != null) {
                AsyncImage(model = logo, contentDescription = null, modifier = Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
            } else {
                Icon(Icons.Filled.PlayArrow, null, tint = NtvTextDim)
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(name, color = NtvText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun AvatarCircle(name: String, color: Color, size: Int = 84, selected: Boolean = false) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(color)
            .then(if (selected) Modifier.border(3.dp, NtvText, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.take(1).uppercase(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = Color.White,
        )
    }
}