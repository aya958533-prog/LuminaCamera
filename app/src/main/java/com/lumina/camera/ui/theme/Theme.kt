package com.lumina.camera.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val LuminaBlack = Color(0xFF000000)
val LuminaSurface = Color(0xFF141416)
val LuminaSurfaceElevated = Color(0xFF222226)
val LuminaGold = Color(0xFFFFD60A)       // Signature iOS camera yellow
val LuminaAmber = Color(0xFFFFB800)
val LuminaRed = Color(0xFFFF3B30)        // Signature iOS record red
val LuminaGreen = Color(0xFF30D158)      // Level indicator aligned
val LuminaWhite = Color(0xFFFFFFFF)
val LuminaMuted = Color(0xB3FFFFFF)
val LuminaSubtle = Color(0x66FFFFFF)
val LuminaGlass = Color(0x66000000)
val LuminaGlassBorder = Color(0x28FFFFFF)

private val LuminaDarkColorScheme = darkColorScheme(
    primary = LuminaGold,
    onPrimary = Color.Black,
    secondary = LuminaAmber,
    onSecondary = Color.Black,
    background = LuminaBlack,
    onBackground = LuminaWhite,
    surface = LuminaSurface,
    onSurface = LuminaWhite,
    surfaceVariant = LuminaSurfaceElevated,
    onSurfaceVariant = LuminaMuted,
    error = LuminaRed
)

@Composable
fun LuminaCameraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LuminaDarkColorScheme,
        content = content
    )
}
