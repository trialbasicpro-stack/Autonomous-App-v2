package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.model.AppThemeOption

private val SwarmDarkColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = Color(0xFF002026),
    primaryContainer = Color(0xFF003B47),
    onPrimaryContainer = Color(0xFFB3F7FF),
    secondary = CyberCoral,
    onSecondary = Color(0xFF330012),
    secondaryContainer = Color(0xFF4D1125),
    onSecondaryContainer = Color(0xFFFFD9E1),
    tertiary = CyberAmber,
    onTertiary = Color(0xFF2B1C00),
    tertiaryContainer = Color(0xFF473000),
    onTertiaryContainer = Color(0xFFFFE099),
    background = SwarmBackgroundDark,
    onBackground = TextPrimaryDark,
    surface = SwarmSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SwarmSurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = SwarmOutlineDark,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF380005)
)

private val SwarmLightColorScheme = lightColorScheme(
    primary = CyberCyanDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4F4FC),
    onPrimaryContainer = Color(0xFF002833),
    secondary = CyberCoralAccessible,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDCE5),
    onSecondaryContainer = Color(0xFF3D0014),
    tertiary = CyberAmberAccessible,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEBB8),
    onTertiaryContainer = Color(0xFF2E1B00),
    background = SwarmBackgroundLight,
    onBackground = TextPrimaryLight,
    surface = SwarmSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SwarmSurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = SwarmOutlineLight,
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val ClaudeLightColorScheme = lightColorScheme(
    primary = ClaudeTerracotta,
    onPrimary = Color.White,
    primaryContainer = ClaudeContainerLight,
    onPrimaryContainer = Color(0xFF4F1D0D),
    secondary = ClaudeTerracottaDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E2D8),
    onSecondaryContainer = Color(0xFF3D190C),
    tertiary = Color(0xFF7D6B4F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE7DA),
    onTertiaryContainer = Color(0xFF2B2316),
    background = ClaudeBackgroundLight,
    onBackground = ClaudeTextPrimary,
    surface = ClaudeSurfaceLight,
    onSurface = ClaudeTextPrimary,
    surfaceVariant = ClaudeSurfaceVariantLight,
    onSurfaceVariant = ClaudeTextSecondary,
    outline = ClaudeOutlineLight,
    error = Color(0xFFC0392B),
    onError = Color.White
)

@Composable
fun SwarmPilotTheme(
    themeOption: AppThemeOption = AppThemeOption.LIGHT,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeOption) {
        AppThemeOption.LIGHT -> SwarmLightColorScheme
        AppThemeOption.CLAUDE_LIGHT -> ClaudeLightColorScheme
        AppThemeOption.DARK -> SwarmDarkColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SwarmTypography,
        content = content
    )
}
