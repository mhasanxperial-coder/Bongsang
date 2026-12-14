package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = BlueprintNavy,
    onPrimary = Color.White,
    primaryContainer = BlueprintSky,
    onPrimaryContainer = BlueprintNavyDark,
    secondary = SafetyAmber,
    onSecondary = Color.White,
    secondaryContainer = SafetyAmberSoft,
    onSecondaryContainer = SafetyAmberDark,
    tertiary = StructuralTeal,
    onTertiary = Color.White,
    tertiaryContainer = StructuralTealSoft,
    onTertiaryContainer = StructuralTealDark,
    error = AlertCrimson,
    onError = Color.White,
    errorContainer = AlertCrimsonSoft,
    onErrorContainer = AlertCrimson,
    background = DraftingPaper,
    onBackground = DraftingInk,
    surface = DraftingSurface,
    onSurface = DraftingInk,
    surfaceVariant = DraftingSurfaceVariant,
    onSurfaceVariant = DraftingMutedInk,
    outline = DraftingOutline
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkSkyPrimary,
    onPrimary = BlueprintNavyDark,
    primaryContainer = BlueprintNavyLight,
    onPrimaryContainer = BlueprintSky,
    secondary = DarkAmberSecondary,
    onSecondary = Color(0xFF3F1D00),
    secondaryContainer = SafetyAmberDark,
    onSecondaryContainer = SafetyAmberSoft,
    tertiary = DarkTealTertiary,
    onTertiary = StructuralTealDark,
    tertiaryContainer = StructuralTealDark,
    onTertiaryContainer = StructuralTealSoft,
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF7F1D1D),
    background = DarkSlateBg,
    onBackground = Color(0xFFF1F5F9),
    surface = DarkSlateSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = DarkSlateSurfaceVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SiteManagerBnbTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
