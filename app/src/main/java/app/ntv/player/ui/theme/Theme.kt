package app.ntv.player.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val NtvBackground = Color(0xFF0B0A0C)
val NtvSurface = Color(0xFF151316)
val NtvSurfaceHigh = Color(0xFF201D21)
val NtvAccent = Color(0xFFD31F26)
val NtvAccentLight = Color(0xFFFF4D42)
val NtvText = Color(0xFFF7F4F5)
val NtvTextDim = Color(0xFFB3ACAF)
val NtvError = Color(0xFFFF4D6D)
val NtvLive = Color(0xFFFF3B30)
val NtvGold = Color(0xFFFFC24D)
val NtvOutline = Color(0xFF322E33)

val Badge4k = Color(0xFFFFC24D)
val BadgeFhd = Color(0xFFEDE7E9)
val BadgeHd = Color(0xFF2BE0A8)
val BadgeAlt = Color(0xFFFF8A4C)
val BadgeSd = Color(0xFF9A9296)

private val NtvColors = darkColorScheme(
    primary = NtvAccent,
    onPrimary = Color.White,
    primaryContainer = NtvSurfaceHigh,
    onPrimaryContainer = NtvText,
    secondary = NtvAccentLight,
    onSecondary = NtvBackground,
    background = NtvBackground,
    onBackground = NtvText,
    surface = NtvSurface,
    onSurface = NtvText,
    surfaceVariant = NtvSurfaceHigh,
    onSurfaceVariant = NtvTextDim,
    error = NtvError,
    onError = Color.White,
    outline = Color(0xFF3E3940),
)

val ProfileColors = listOf(
    Color(0xFFE5252A), Color(0xFFFF8A4C), Color(0xFFFFC24D),
    Color(0xFF2BE0A8), Color(0xFF4CC3FF), Color(0xFFC77DFF),
)

@Composable
fun NtvTheme(fontScale: Float = 1f, content: @Composable () -> Unit) {
    val base = Typography()
    val typo = Typography(
        displayLarge = base.displayLarge.scaled(fontScale),
        displayMedium = base.displayMedium.scaled(fontScale),
        displaySmall = base.displaySmall.scaled(fontScale),
        headlineLarge = base.headlineLarge.scaled(fontScale),
        headlineMedium = base.headlineMedium.scaled(fontScale),
        headlineSmall = base.headlineSmall.scaled(fontScale),
        titleLarge = base.titleLarge.scaled(fontScale),
        titleMedium = base.titleMedium.scaled(fontScale),
        titleSmall = base.titleSmall.scaled(fontScale),
        bodyLarge = base.bodyLarge.scaled(fontScale),
        bodyMedium = base.bodyMedium.scaled(fontScale),
        bodySmall = base.bodySmall.scaled(fontScale),
        labelLarge = base.labelLarge.scaled(fontScale),
        labelMedium = base.labelMedium.scaled(fontScale),
        labelSmall = base.labelSmall.scaled(fontScale),
    )
    MaterialTheme(
        colorScheme = NtvColors,
        typography = typo,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp),
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(20.dp),
            extraLarge = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}

private fun androidx.compose.ui.text.TextStyle.scaled(f: Float) =
    if (f == 1f) this else copy(fontSize = fontSize * f, lineHeight = lineHeight * f)