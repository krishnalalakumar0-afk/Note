package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoPrimaryContainer,
    onPrimaryContainer = IndigoOnPrimaryContainer,
    secondary = TerracottaAccent,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = TerracottaOnContainer,
    tertiary = SageTertiary,
    onTertiary = Color.White,
    tertiaryContainer = SageContainer,
    background = LightDeskBackground,
    onBackground = LightOnSurface,
    surface = LightChromeSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightChromeElevated,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightChromeElevated,
    surfaceContainerLow = LightChromeSurface,
    surfaceContainer = Color(0xFFF1EFEA),
    surfaceContainerHigh = Color(0xFFE7E4DC),
    outline = LightOutline,
    outlineVariant = Color(0xFFE2DFD7)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8BB2ED),
    onPrimary = Color(0xFF0C2446),
    primaryContainer = Color(0xFF203A63),
    onPrimaryContainer = Color(0xFFD9E4F5),
    secondary = Color(0xFFF09B7A),
    onSecondary = Color(0xFF4A1806),
    secondaryContainer = Color(0xFF6B2D16),
    onSecondaryContainer = Color(0xFFFBE2D8),
    tertiary = Color(0xFF7AD3BE),
    onTertiary = Color(0xFF0A382E),
    tertiaryContainer = Color(0xFF195446),
    background = DarkDeskBackground,
    onBackground = DarkOnSurface,
    surface = DarkChromeSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkChromeElevated,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF17191D),
    surfaceContainerLow = DarkChromeSurface,
    surfaceContainer = DarkChromeElevated,
    surfaceContainerHigh = Color(0xFF31363F),
    outline = DarkOutline,
    outlineVariant = Color(0xFF2E333B)
)

@Composable
fun FolioNoteTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (isDark) DarkColorScheme else LightColorScheme,
        typography = AppTypography,
        content = content
    )
}
