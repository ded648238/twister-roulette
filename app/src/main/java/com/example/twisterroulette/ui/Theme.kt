package com.example.twisterroulette.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF0D0A1E)
val InkDeep = Color(0xFF080614)
val InkSoft = Color(0xFF1A1236)
val SurfaceDark = Color(0xFF1B1535)
val Gold = Color(0xFFFFD23F)
val GoldDeep = Color(0xFFF9A825)
val TextPrimary = Color(0xFFF4F0FF)
val TextSecondary = Color(0xFFCFC6E8)
val Violet = Color(0xFF8B7CFF)

private val TwisterColors = darkColorScheme(
    primary = Gold,
    onPrimary = Color(0xFF241800),
    primaryContainer = Color(0xFF4A3A00),
    onPrimaryContainer = Color(0xFFFFE9A8),
    secondary = Violet,
    onSecondary = Color(0xFF160F3A),
    background = Ink,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF272044),
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFF4B4270),
)

@Composable
fun TwisterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TwisterColors,
        content = content,
    )
}
