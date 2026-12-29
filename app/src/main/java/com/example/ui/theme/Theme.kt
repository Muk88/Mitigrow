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

private val MitiLightColorScheme = lightColorScheme(
    primary = DuoGreen,
    onPrimary = Color.White,
    primaryContainer = DuoGreenTint,
    onPrimaryContainer = Color(0xFF286100),
    secondary = DuoBlue,
    onSecondary = Color.White,
    secondaryContainer = DuoBlueTint,
    onSecondaryContainer = Color(0xFF004F76),
    tertiary = DuoOrange,
    onTertiary = Color.White,
    tertiaryContainer = DuoOrangeTint,
    onTertiaryContainer = Color(0xFF7A4400),
    background = SnowWhite,
    onBackground = EelInk,
    surface = SnowWhite,
    onSurface = EelInk,
    surfaceVariant = PolarSurface,
    onSurfaceVariant = HareMuted,
    outline = SwanBorder,
    outlineVariant = SwanBorder,
    error = DuoRed,
    onError = Color.White,
    errorContainer = DuoRedTint,
    onErrorContainer = Color(0xFF8B0000)
)

private val MitiDarkColorScheme = darkColorScheme(
    primary = DuoGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF203D14),
    onPrimaryContainer = DuoGreenTint,
    secondary = DuoBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF143547),
    onSecondaryContainer = DuoBlueTint,
    tertiary = DuoOrange,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF3E2908),
    onTertiaryContainer = DuoOrangeTint,
    background = NightCanvas,
    onBackground = NightInk,
    surface = NightCard,
    onSurface = NightInk,
    surfaceVariant = Color(0xFF22343D),
    onSurfaceVariant = NightMuted,
    outline = NightBorder,
    outlineVariant = NightBorder,
    error = DuoRed,
    onError = Color.White,
    errorContainer = Color(0xFF4A1818),
    onErrorContainer = DuoRedTint
)

val MitiGrowShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MitiGrowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MitiDarkColorScheme else MitiLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MitiGrowTypography,
        shapes = MitiGrowShapes,
        content = content
    )
}
