package app.ntv.player.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SentimentSatisfied
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ntv.player.ui.theme.Badge4k
import app.ntv.player.ui.theme.BadgeAlt
import app.ntv.player.ui.theme.BadgeFhd
import app.ntv.player.ui.theme.BadgeHd
import app.ntv.player.ui.theme.BadgeSd
import app.ntv.player.ui.theme.NtvAccent
import app.ntv.player.ui.theme.NtvAccentLight
import app.ntv.player.ui.theme.NtvBackground
import app.ntv.player.ui.theme.NtvGold
import app.ntv.player.ui.theme.NtvOutline
import app.ntv.player.ui.theme.NtvSurface
import app.ntv.player.ui.theme.NtvSurfaceHigh
import app.ntv.player.ui.theme.NtvText
import app.ntv.player.ui.theme.NtvTextDim
import coil3.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

enum class TvTab(val label: String, val icon: ImageVector) {
    NOVIDADES("Novidades", Icons.Filled.NewReleases),
    LIVE("Ao Vivo", Icons.Filled.Sensors),
    MOVIES("Filmes", Icons.Filled.Movie),
    SERIES("Séries", Icons.Filled.Tv),
    KIDS("Kids", Icons.Filled.SentimentSatisfied),
    FAVORITES("Favoritos", Icons.Filled.Favorite),
}

@Composable
fun BrandTile(brand: app.ntv.player.ui.StreamingBrand, onClick: () -> Unit) {
    Box(
        Modifier
            .width(132.dp)
            .height(74.dp)
            .tvFocus(RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(brand.color, brand.color.copy(alpha = 0.55f))))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            brand.name,
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
fun Modifier.glowBorder(active: Boolean, shape: RoundedCornerShape = RoundedCornerShape(14.dp)): Modifier =
    this
        .shadow(if (active) 14.dp else 0.dp, shape, ambientColor = NtvAccent, spotColor = NtvAccent)
        .border(BorderStroke(if (active) 2.5.dp else 0.dp, if (active) NtvAccentLight else Color.Transparent), shape)

const val WORDMARK_RATIO = 649f / 240f

@Composable
fun NtvLogo(compact: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(app.ntv.player.R.drawable.ntv_logo),
            contentDescription = "NTV",
            modifier = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)),
        )
        if (!compact) {
            Spacer(Modifier.width(7.dp))
            Image(
                painter = painterResource(app.ntv.player.R.drawable.ntv_wordmark),
                contentDescription = null,
                modifier = Modifier.height(13.dp).aspectRatio(WORDMARK_RATIO),
            )
        }
    }
}

private val QUALITY_REGEX = Regex("\\b(4K|UHD|FHD|FULL ?HD|1080|HD|720|SD|ALT|H265|HEVC)\\b", RegexOption.IGNORE_CASE)

fun qualityBadges(name: String): List<Pair<String, Color>> {
    val out = LinkedHashMap<String, Color>()
    QUALITY_REGEX.findAll(name).forEach { m ->
        when (m.value.uppercase().replace(" ", "")) {
            "4K", "UHD" -> out["4K"] = Badge4k
            "FHD", "FULLHD", "1080" -> out["FHD"] = BadgeFhd
            "HD", "720" -> out["HD"] = BadgeHd
            "SD" -> out["SD"] = BadgeSd
            "ALT" -> out["ALT"] = BadgeAlt
        }
    }
    return out.toList()
}

@Composable
fun QualityBadge(label: String, color: Color) {
    val filled = label == "4K"
    Box(
        Modifier
            .clip(RoundedCornerShape(5.dp))
            .then(if (filled) Modifier.background(color) else Modifier.border(BorderStroke(1.dp, color), RoundedCornerShape(5.dp)))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            label,
            color = if (filled) Color(0xFF1A1200) else color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun RatingBadge(rating: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.62f))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Star, null, tint = NtvGold, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(3.dp))
        Text(rating, color = NtvText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun NavPill(tab: TvTab, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier
                .tvFocus(shape)
                .clip(shape)
                .background(if (selected) NtvAccent else NtvSurface)
                .border(BorderStroke(1.dp, if (selected) NtvAccent else NtvOutline), shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(tab.icon, null, tint = if (selected) Color.White else NtvTextDim, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
            Text(tab.label, color = if (selected) Color.White else NtvText, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp)
        }
        Spacer(Modifier.height(2.dp))
        Box(Modifier.height(2.dp).width(if (selected) 18.dp else 0.dp).clip(RoundedCornerShape(2.dp)).background(NtvAccentLight))
    }
}

enum class LibrarySort(val label: String) { LANCAMENTO("Lançamento"), ANO("Ano"), AZ("A–Z") }

@Composable
fun SortFilterBar(
    sort: LibrarySort,
    onSort: (LibrarySort) -> Unit,
    years: List<String>,
    year: String?,
    onYear: (String?) -> Unit,
    count: Int,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Ordenar:", color = NtvTextDim, fontSize = 12.sp)
        LibrarySort.entries.forEach { s ->
            val sel = s == sort
            Box(
                Modifier
                    .tvFocus(RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (sel) NtvAccent else NtvSurface)
                    .border(BorderStroke(1.dp, if (sel) NtvAccent else NtvOutline), RoundedCornerShape(8.dp))
                    .clickable { onSort(s) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(s.label, color = if (sel) Color.White else NtvText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.width(8.dp))
        Box {
            Row(
                Modifier
                    .tvFocus(RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .background(NtvSurface)
                    .border(BorderStroke(1.dp, NtvOutline), RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Ano: ${year ?: "Todos"}", color = NtvText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Filled.ArrowDropDown, null, tint = NtvTextDim, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(NtvSurface),
            ) {
                DropdownMenuItem(text = { Text("Todos os anos", fontSize = 13.sp) }, onClick = { onYear(null); expanded = false })
                years.forEach { y ->
                    DropdownMenuItem(text = { Text(y, fontSize = 13.sp) }, onClick = { onYear(y); expanded = false })
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text("$count títulos", color = NtvTextDim, fontSize = 12.sp)
    }
}

@Composable
fun TopNavBar(
    selected: TvTab,
    onSelect: (TvTab) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onProfiles: () -> Unit,
    profileInitial: String,
    profileColor: Color,
) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEE., dd 'de' MMM.", Locale("pt", "BR")) }
    Row(
        Modifier.fillMaxWidth().background(NtvBackground).padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NtvLogo()
        Spacer(Modifier.width(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            TvTab.entries.forEach { tab ->
                NavPill(tab, selected == tab) { onSelect(tab) }
            }
        }
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier
                .weight(1f)
                .tvFocus(RoundedCornerShape(8.dp))
                .clip(RoundedCornerShape(8.dp))
                .background(NtvSurface)
                .border(BorderStroke(1.dp, NtvOutline), RoundedCornerShape(8.dp))
                .clickable(onClick = onSearch)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = NtvTextDim, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(6.dp))
            Text("Buscar", color = NtvTextDim, fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(28.dp).tvFocus(RoundedCornerShape(8.dp)).clip(RoundedCornerShape(8.dp)).background(NtvSurface).border(BorderStroke(1.dp, NtvOutline), RoundedCornerShape(8.dp)).clickable(onClick = onSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Info, "Configurações", tint = NtvTextDim, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(28.dp).tvFocus(CircleShape).clip(CircleShape).background(profileColor).clickable(onClick = onProfiles),
            contentAlignment = Alignment.Center,
        ) {
            Text(profileInitial, color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(timeFmt.format(now), color = NtvText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(dateFmt.format(now).replaceFirstChar { it.uppercase() }, color = NtvTextDim, fontSize = 9.sp, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun SectionHeader(title: String, onSeeAll: (() -> Unit)? = null, onPrev: (() -> Unit)? = null, onNext: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = NtvText, fontWeight = FontWeight.Bold, fontSize = 15.5.sp, modifier = Modifier.weight(1f))
        if (onSeeAll != null) {
            Row(Modifier.tvFocus(RoundedCornerShape(8.dp)).clickable(onClick = onSeeAll).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Ver todos", color = NtvTextDim, fontSize = 11.5.sp)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = NtvTextDim, modifier = Modifier.size(13.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        if (onPrev != null) {
            Box(Modifier.size(28.dp).tvFocus(RoundedCornerShape(7.dp)).clip(RoundedCornerShape(7.dp)).background(NtvSurface).clickable(onClick = onPrev), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = NtvTextDim, modifier = Modifier.size(13.dp))
            }
            Spacer(Modifier.width(5.dp))
        }
        if (onNext != null) {
            Box(Modifier.size(28.dp).tvFocus(RoundedCornerShape(7.dp)).clip(RoundedCornerShape(7.dp)).background(NtvSurface).clickable(onClick = onNext), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = NtvTextDim, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
fun TvPosterCard(
    title: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rating: String? = null,
    progress: Float? = null,
    width: androidx.compose.ui.unit.Dp = 120.dp,
) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val active = focused || hovered
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier
            .width(width)
            .onFocusChanged { focused = it.isFocused }
            .hoverable(interaction)
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .glowBorder(active, shape)
                .clip(shape)
                .background(NtvSurfaceHigh),
        ) {
            if (imageUrl != null) {
                AsyncImage(model = imageUrl, contentDescription = title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Filled.Image, null, tint = NtvTextDim, modifier = Modifier.align(Alignment.Center).size(40.dp))
            }
            if (rating != null && rating.isNotBlank()) {
                RatingBadge(rating, Modifier.align(Alignment.TopStart).padding(6.dp))
            }
            if (progress != null && progress > 0f) {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp).background(Color.Black.copy(alpha = 0.5f))) {
                    Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).background(NtvAccentLight))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            color = if (active) NtvText else NtvTextDim,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun HeroBanner(
    title: String,
    badge: String,
    backdrop: String?,
    year: String? = null,
    rating: String? = null,
    duration: String? = null,
    plot: String? = null,
    favorite: Boolean = false,
    onPlay: () -> Unit,
    onInfo: () -> Unit,
    onFavorite: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().height(300.dp)) {
        if (backdrop != null) {
            AsyncImage(model = backdrop, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(NtvSurfaceHigh, NtvBackground))))
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(NtvBackground, NtvBackground.copy(alpha = 0.7f), Color.Transparent))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, NtvBackground.copy(alpha = 0.4f), NtvBackground))))
        Column(
            Modifier.fillMaxWidth(0.6f).align(Alignment.CenterStart).padding(start = 32.dp, end = 24.dp),
        ) {
            Box(Modifier.clip(RoundedCornerShape(6.dp)).background(NtvAccent).padding(horizontal = 9.dp, vertical = 3.dp)) {
                Text(badge, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                title,
                color = NtvText,
                fontWeight = FontWeight.Black,
                fontSize = 32.sp,
                lineHeight = 34.sp,
                letterSpacing = (-0.5).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (year != null) MetaChip(year)
                if (duration != null) MetaChip(duration)
                if (rating != null && rating.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Star, null, tint = NtvGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(rating, color = NtvText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (!plot.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(plot, color = NtvTextDim, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeroButton("Assistir", Icons.Filled.PlayArrow, primary = true, onClick = onPlay)
                HeroButton("Mais informações", Icons.Filled.Info, primary = false, onClick = onInfo)
                Box(
                    Modifier.size(40.dp).tvFocus(RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(NtvSurface.copy(alpha = 0.8f)).border(BorderStroke(1.dp, NtvOutline), RoundedCornerShape(10.dp)).clickable(onClick = onFavorite),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favorito", tint = if (favorite) NtvAccentLight else NtvText, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

@Composable
private fun MetaChip(text: String) {
    Box(Modifier.clip(RoundedCornerShape(6.dp)).border(BorderStroke(1.dp, NtvOutline), RoundedCornerShape(6.dp)).padding(horizontal = 9.dp, vertical = 3.dp)) {
        Text(text, color = NtvTextDim, fontSize = 13.sp)
    }
}

@Composable
private fun HeroButton(label: String, icon: ImageVector, primary: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .tvFocus(shape)
            .clip(shape)
            .background(if (primary) NtvAccent else NtvSurface.copy(alpha = 0.7f))
            .border(BorderStroke(1.dp, if (primary) NtvAccent else NtvOutline), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (primary) Color.White else NtvText, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, color = if (primary) Color.White else NtvText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun BackPill(label: String, onClick: () -> Unit) {
    Row(
        Modifier.padding(start = 28.dp, top = 14.dp, bottom = 6.dp).tvFocus(RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(NtvSurface).border(BorderStroke(1.dp, NtvOutline), RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = NtvText, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = NtvText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}