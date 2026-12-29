package com.manifest.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

val Midnight = Color(0xFF090A12)
val Navy = Color(0xFF111629)
val Royal = Color(0xFF4B347B)
val Gold = Color(0xFFD8B66A)
val Lavender = Color(0xFFB7A4E8)
val Warm = Color(0xFFF6F2EA)

private val Dark = darkColorScheme(
    primary = Gold, onPrimary = Midnight, secondary = Lavender, onSecondary = Midnight,
    primaryContainer = Royal, onPrimaryContainer = Warm, secondaryContainer = Royal, onSecondaryContainer = Warm,
    background = Midnight, onBackground = Warm, surface = Navy, onSurface = Warm,
    surfaceVariant = Color(0xFF1A2038), onSurfaceVariant = Color(0xFFC9C4D8), outline = Color(0xFF4A4F6B),
    surfaceContainer = Navy, surfaceContainerHigh = Color(0xFF1A2038),
)

private val Light = lightColorScheme(
    primary = Royal, onPrimary = Color.White, secondary = Color(0xFF7A5C14), onSecondary = Color.White,
    primaryContainer = Color(0xFFE9E1FA), onPrimaryContainer = Midnight,
    secondaryContainer = Color(0xFFE9E1FA), onSecondaryContainer = Midnight,
    background = Warm, onBackground = Midnight, surface = Color(0xFFFFFCF6), onSurface = Midnight,
    surfaceVariant = Color(0xFFEDE8F3), onSurfaceVariant = Color(0xFF4A465A), outline = Color(0xFFB8B0C4),
)

@Composable
fun isDark(theme: String): Boolean = when (theme) { "Light" -> false; "Dark" -> true; else -> isSystemInDarkTheme() }

@Composable
fun ManifestTheme(theme: String, content: @Composable () -> Unit) {
    val base = Typography()
    val serif = FontFamily.Serif
    MaterialTheme(
        colorScheme = if (isDark(theme)) Dark else Light,
        typography = base.copy(
            displaySmall = base.displaySmall.copy(fontFamily = serif),
            headlineLarge = base.headlineLarge.copy(fontFamily = serif),
            headlineMedium = base.headlineMedium.copy(fontFamily = serif),
            headlineSmall = base.headlineSmall.copy(fontFamily = serif),
            titleLarge = base.titleLarge.copy(fontFamily = serif),
        ),
        shapes = Shapes(medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp)),
        content = content,
    )
}
