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
data class LabSemanticColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val chartPrevious: Color,
    val chartCurrent: Color,
    val border: Color,
)

private val LightSemanticColors = LabSemanticColors(
    success = StatusGreen,
    successContainer = StatusGreenSoft,
    warning = StatusAmber,
    warningContainer = StatusAmberSoft,
    danger = StatusRed,
    dangerContainer = StatusRedSoft,
    info = DentalSky,
    infoContainer = StatusInfoSoft,
    chartPrevious = StatusRedChart,
    chartCurrent = DentalSky,
    border = LightBorder,
)

private val DarkSemanticColors = LabSemanticColors(
    success = Color(0xFF4ADE80),
    successContainer = StatusGreenSoftDark,
    warning = Color(0xFFFBBF24),
    warningContainer = StatusAmberSoftDark,
    danger = Color(0xFFF87171),
    dangerContainer = StatusRedSoftDark,
    info = Color(0xFF38BDF8),
    infoContainer = StatusInfoSoftDark,
    chartPrevious = Color(0xFFEF4444),
    chartCurrent = Color(0xFF38BDF8),
    border = DarkBorder,
)

val LocalLabColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = DentalBlue,
    onPrimary = Color.White,
    primaryContainer = DentalBlueSoft,
    onPrimaryContainer = DentalBlueDark,
    secondary = DentalSky,
    onSecondary = Color.White,
    secondaryContainer = StatusInfoSoft,
    onSecondaryContainer = DentalBlueDark,
    tertiary = StatusGreen,
    onTertiary = Color.White,
    tertiaryContainer = StatusGreenSoft,
    onTertiaryContainer = Color(0xFF0E5C2A),
    error = StatusRed,
    onError = Color.White,
    errorContainer = StatusRedSoft,
    onErrorContainer = Color(0xFF7F1D1D),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightBorder,
    outlineVariant = Color(0xFFEDF2F7),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF5FA3FF),
    onPrimary = Color(0xFF062040),
    primaryContainer = DentalBlueSoftDark,
    onPrimaryContainer = Color(0xFFD6E7FF),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF04253A),
    secondaryContainer = StatusInfoSoftDark,
    onSecondaryContainer = Color(0xFFC7EAFF),
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = StatusGreenSoftDark,
    onTertiaryContainer = Color(0xFFBBF7D0),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = StatusRedSoftDark,
    onErrorContainer = Color(0xFFFECACA),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkBorder,
    outlineVariant = Color(0xFF202F45),
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LabProteseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalLabColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

val MaterialTheme.labColors: LabSemanticColors
    @Composable get() = LocalLabColors.current
