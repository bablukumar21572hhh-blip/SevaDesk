package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SevaSemanticColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val headerDeep: Color,
    val headerDeepAccent: Color,
    val cardBorder: Color
)

private val LightSemanticColors = SevaSemanticColors(
    success = Emerald700,
    successContainer = Emerald100,
    onSuccessContainer = Color(0xFF064E3B),
    warning = Saffron700,
    warningContainer = Saffron100,
    onWarningContainer = Color(0xFF78350F),
    danger = Crimson700,
    dangerContainer = Crimson100,
    onDangerContainer = Color(0xFF7F1D1D),
    headerDeep = Indigo800,
    headerDeepAccent = Indigo900,
    cardBorder = WarmOutline
)

private val DarkSemanticColors = SevaSemanticColors(
    success = Color(0xFF2DD4BF),
    successContainer = EmeraldDarkContainer,
    onSuccessContainer = Color(0xFF99F6E4),
    warning = Saffron500,
    warningContainer = Color(0xFF3E2B0D),
    onWarningContainer = Color(0xFFFDE68A),
    danger = Color(0xFFF87171),
    dangerContainer = CrimsonDarkContainer,
    onDangerContainer = Color(0xFFFECACA),
    headerDeep = Color(0xFF192242),
    headerDeepAccent = Color(0xFF10172F),
    cardBorder = ObsidianOutline
)

val LocalSevaColors = staticCompositionLocalOf { LightSemanticColors }

private val SevaLightColorScheme = lightColorScheme(
    primary = Indigo800,
    onPrimary = PureSurface,
    primaryContainer = Indigo100,
    onPrimaryContainer = Indigo900,
    secondary = Saffron600,
    onSecondary = PureSurface,
    secondaryContainer = Saffron100,
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = Emerald700,
    onTertiary = PureSurface,
    tertiaryContainer = Emerald100,
    onTertiaryContainer = Color(0xFF064E3B),
    error = Crimson700,
    onError = PureSurface,
    errorContainer = Crimson100,
    onErrorContainer = Color(0xFF7F1D1D),
    background = AlabasterCanvas,
    onBackground = InkPrimary,
    surface = PureSurface,
    onSurface = InkPrimary,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = WarmOutline,
    outlineVariant = Color(0xFFE7E3D9)
)

private val SevaDarkColorScheme = darkColorScheme(
    primary = Indigo200,
    onPrimary = Indigo900,
    primaryContainer = Indigo700,
    onPrimaryContainer = Indigo50,
    secondary = Saffron500,
    onSecondary = Color(0xFF2A1700),
    secondaryContainer = Color(0xFF472D07),
    onSecondaryContainer = Saffron100,
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = EmeraldDarkContainer,
    onTertiaryContainer = Emerald100,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = CrimsonDarkContainer,
    onErrorContainer = Crimson100,
    background = ObsidianCanvas,
    onBackground = DarkInkPrimary,
    surface = ObsidianSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF252E47)
)

val SevaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SevaDeskTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SevaDarkColorScheme else SevaLightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalSevaColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SevaDeskTypography,
            shapes = SevaShapes,
            content = content
        )
    }
}
