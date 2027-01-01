package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MarwatLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = EmeraldDeep,
    secondary = SaffronGold,
    onSecondary = SaffronOnGold,
    secondaryContainer = SaffronGoldSoft,
    onSecondaryContainer = Color(0xFF4A3200),
    tertiary = EmeraldBright,
    onTertiary = Color.White,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = PureCardSurface,
    onSurface = InkPrimary,
    surfaceVariant = SoftTintSurface,
    onSurfaceVariant = InkSecondary,
    outline = SurfaceOutlineLight,
    outlineVariant = Color(0xFFE1ECE9),
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorSoft,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val MarwatDarkColorScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF00201C),
    primaryContainer = EmeraldDeep,
    onPrimaryContainer = EmeraldSoft,
    secondary = SaffronGoldBright,
    onSecondary = SaffronOnGold,
    secondaryContainer = Color(0xFF4A3608),
    onSecondaryContainer = SaffronGoldSoft,
    tertiary = Color(0xFF56CFC0),
    onTertiary = Color(0xFF00201C),
    background = ObsidianBackground,
    onBackground = DarkInkPrimary,
    surface = JadeDarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = JadeDarkElevated,
    onSurfaceVariant = DarkInkSecondary,
    outline = SurfaceOutlineDark,
    outlineVariant = Color(0xFF1B332F),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5A1515),
    onErrorContainer = Color(0xFFFEE2E2)
)

val MarwatShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MarwatVoiceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    largeText: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MarwatDarkColorScheme else MarwatLightColorScheme
    val typography = remember(largeText) { buildMarwatTypography(largeText) }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = MarwatShapes,
        content = content
    )
}
