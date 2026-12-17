package com.ratings2k.tracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ratings2k.tracker.domain.Tier
import com.ratings2k.tracker.domain.tierOf

object Palette {
    val Background = Color(0xFF07070B)
    val Surface = Color(0xFF12121A)
    val SurfaceHigh = Color(0xFF1B1B27)
    val Outline = Color(0xFF2A2A3A)
    val Text = Color(0xFFF2F2F7)
    val TextDim = Color(0xFF9A9AB0)
    val Accent = Color(0xFFFF3D6E)          // hot pink / red gaming accent
    val Purple = Color(0xFF8B5CF6)
    val Gold = Color(0xFFF5C542)
    val Green = Color(0xFF22C55E)
    val Blue = Color(0xFF3B82F6)
    val Gray = Color(0xFF6B7280)
    val Up = Color(0xFF2EE58B)
    val Down = Color(0xFFFF4D5E)
    val Same = Color(0xFF7C7C90)
}

fun tierBrush(rating: Int): Brush = when (tierOf(rating)) {
    Tier.ELITE -> Brush.linearGradient(listOf(Palette.Purple, Palette.Gold))
    Tier.GREEN -> Brush.linearGradient(listOf(Color(0xFF16A34A), Palette.Green))
    Tier.BLUE -> Brush.linearGradient(listOf(Color(0xFF1D4ED8), Palette.Blue))
    Tier.GRAY -> Brush.linearGradient(listOf(Color(0xFF4B5563), Palette.Gray))
}

fun tierColor(rating: Int): Color = when (tierOf(rating)) {
    Tier.ELITE -> Palette.Gold
    Tier.GREEN -> Palette.Green
    Tier.BLUE -> Palette.Blue
    Tier.GRAY -> Palette.Gray
}

fun changeColor(change: Int): Color = when {
    change > 0 -> Palette.Up
    change < 0 -> Palette.Down
    else -> Palette.Same
}

private val scheme = darkColorScheme(
    primary = Palette.Accent,
    onPrimary = Color.White,
    secondary = Palette.Purple,
    tertiary = Palette.Gold,
    background = Palette.Background,
    onBackground = Palette.Text,
    surface = Palette.Surface,
    onSurface = Palette.Text,
    surfaceVariant = Palette.SurfaceHigh,
    onSurfaceVariant = Palette.TextDim,
    surfaceContainer = Palette.Surface,
    surfaceContainerHigh = Palette.SurfaceHigh,
    surfaceContainerHighest = Palette.SurfaceHigh,
    outline = Palette.Outline,
    outlineVariant = Palette.Outline,
    secondaryContainer = Color(0xFF3A1730),
    onSecondaryContainer = Palette.Text,
)

private val base = Typography()
private val typography = Typography(
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Black),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Black),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.Bold),
)

val NumberStyle = TextStyle(fontWeight = FontWeight.Black, fontSize = 16.sp)

@Composable
fun RatingsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
