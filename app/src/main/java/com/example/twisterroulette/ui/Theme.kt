package com.example.twisterroulette.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Ink = Color(0xFF0B081A)
val InkDeep = Color(0xFF060411)
val InkSoft = Color(0xFF181132)
val SurfaceDark = Color(0xFF17112F)
val SurfaceElevated = Color(0xFF231B48)
val Gold = Color(0xFFFFD54A)
val GoldDeep = Color(0xFFF5A623)
val GoldLight = Color(0xFFFFEEA6)
val TextPrimary = Color(0xFFF7F3FF)
val TextSecondary = Color(0xFFC9BFE6)
val Violet = Color(0xFF9B8CFF)
val VioletDeep = Color(0xFF6C5CE7)
val Magenta = Color(0xFFFF6FB5)
val Mint = Color(0xFF4FE3C1)
val GlassFill = Color(0x12FFFFFF)
val GlassBorder = Color(0x24FFFFFF)

private val TwisterColors = darkColorScheme(
    primary = Gold,
    onPrimary = Color(0xFF241800),
    primaryContainer = Color(0xFF4A3A00),
    onPrimaryContainer = Color(0xFFFFE9A8),
    secondary = Violet,
    onSecondary = Color(0xFF160F3A),
    tertiary = Magenta,
    onTertiary = Color(0xFF3A0A22),
    background = Ink,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF272044),
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFF4B4270),
)

private val TwisterShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun TwisterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TwisterColors,
        shapes = TwisterShapes,
        content = content,
    )
}
