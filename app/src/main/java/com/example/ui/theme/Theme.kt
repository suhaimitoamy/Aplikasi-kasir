package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ChiliTerracotta,
    onPrimary = Color.White,
    primaryContainer = ApricotContainer,
    onPrimaryContainer = ApricotOnContainer,
    secondary = EspressoRoast,
    onSecondary = Color.White,
    secondaryContainer = LatteContainer,
    onSecondaryContainer = LatteOnContainer,
    tertiary = PandanGreen,
    onTertiary = Color.White,
    tertiaryContainer = MintContainer,
    onTertiaryContainer = MintOnContainer,
    background = CreamBackground,
    onBackground = CharcoalInk,
    surface = CreamSurface,
    onSurface = CharcoalInk,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = MutedCocoa,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

private val DarkColorScheme = darkColorScheme(
    primary = ChiliTerracottaDark,
    onPrimary = Color(0xFF4A1002),
    primaryContainer = DarkTerracottaContainer,
    onPrimaryContainer = ApricotContainer,
    secondary = EspressoLight,
    onSecondary = Color(0xFF361F17),
    secondaryContainer = DarkLatteContainer,
    onSecondaryContainer = LatteContainer,
    tertiary = PandanGreenDark,
    onTertiary = Color(0xFF00391B),
    tertiaryContainer = DarkMintContainer,
    onTertiaryContainer = MintContainer,
    background = DarkEspressoBackground,
    onBackground = DarkCreamText,
    surface = DarkEspressoSurface,
    onSurface = DarkCreamText,
    surfaceVariant = DarkEspressoSurfaceVariant,
    onSurfaceVariant = DarkMutedText,
    outline = Color(0xFF5D4C44),
    outlineVariant = Color(0xFF3E312B),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KasirSebringTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
