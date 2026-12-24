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
    primary = ArcheryCobalt,
    onPrimary = Color.White,
    primaryContainer = ArcheryCobaltSoft,
    onPrimaryContainer = ArcheryCobaltDark,
    secondary = ArcheryGoldDeep,
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = ArcheryGoldSoft,
    onSecondaryContainer = Color(0xFF4A3500),
    tertiary = ArcheryEmerald,
    onTertiary = Color.White,
    tertiaryContainer = ArcheryEmeraldSoft,
    onTertiaryContainer = Color(0xFF064E3B),
    error = ArcheryCrimson,
    onError = Color.White,
    errorContainer = ArcheryCrimsonSoft,
    onErrorContainer = Color(0xFF7F1D1D),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = Color(0xFFE2E8F0)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF38A3F1),
    onPrimary = Color(0xFF002D4F),
    primaryContainer = Color(0xFF0B3A5E),
    onPrimaryContainer = Color(0xFFCDE9FF),
    secondary = ArcheryGold,
    onSecondary = Color(0xFF1A1400),
    secondaryContainer = Color(0xFF3F3100),
    onSecondaryContainer = Color(0xFFFFE58A),
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = Color(0xFFBBF7D0),
    error = Color(0xFFFF5C6C),
    onError = Color(0xFF49000A),
    errorContainer = Color(0xFF5A121B),
    onErrorContainer = Color(0xFFFFDADE),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1E293B)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ArcheryPlayerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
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
