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
import com.example.data.ThemeMode

private val SmartLinkDarkScheme = darkColorScheme(
    primary = IceSky,
    onPrimary = Color(0xFF0A1D3A),
    primaryContainer = CobaltPrimary,
    onPrimaryContainer = Color.White,
    secondary = CobaltBright,
    onSecondary = Color.White,
    secondaryContainer = IceSkyDeep,
    onSecondaryContainer = IceSky,
    tertiary = EmeraldActive,
    onTertiary = Color(0xFF04221B),
    tertiaryContainer = EmeraldSurface,
    onTertiaryContainer = EmeraldActive,
    error = CoralError,
    onError = Color.White,
    errorContainer = CoralSurface,
    onErrorContainer = CoralError,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardElevated,
    surfaceContainerHighest = Color(0xFF243248),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineStrong
)

private val SmartLinkLightScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = Color(0xFF0B2552),
    secondary = CobaltBright,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6EFFC),
    onSecondaryContainer = CobaltPrimary,
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF065F46),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightCard,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightOutline,
    outlineVariant = Color(0xFFB3C3D6)
)

val SmartLinkShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun SmartLinkProTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.AUTO -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (useDark) SmartLinkDarkScheme else SmartLinkLightScheme,
        typography = Typography,
        shapes = SmartLinkShapes,
        content = content
    )
}
