package com.lightcrafts.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val AppDarkColors = darkColorScheme(
    primary = Color(0xFFFF9800),
    onPrimary = Color(0xFF212121),
    primaryContainer = Color(0xFF404040),
    onPrimaryContainer = Color(0xFFFFFFFF),

    secondary = Color(0xFF89DDFF),
    onSecondary = Color(0xFF212121),
    secondaryContainer = Color(0xFF323232),
    onSecondaryContainer = Color(0xFFEEFFFF),

    tertiary = Color(0xFFC792EA),
    onTertiary = Color(0xFF212121),
    tertiaryContainer = Color(0xFF323232),
    onTertiaryContainer = Color(0xFFEEFFFF),

    background = Color(0xFF212121),
    onBackground = Color(0xFFB0BEC5),
    surface = Color(0xFF212121),
    onSurface = Color(0xFFB0BEC5),
    surfaceVariant = Color(0xFF323232),
    onSurfaceVariant = Color(0xFFB0BEC5),

    surfaceContainerLowest = Color(0xFF1A1A1A),
    surfaceContainerLow = Color(0xFF292929),
    surfaceContainer = Color(0xFF323232),
    surfaceContainerHigh = Color(0xFF404040),
    surfaceContainerHighest = Color(0xFF474747),

    inverseSurface = Color(0xFFEEFFFF),
    inverseOnSurface = Color(0xFF212121),
    inversePrimary = Color(0xFF616161),

    outline = Color(0xFF292929),
    outlineVariant = Color(0xFF3F3F3F),

    scrim = Color(0xFF000000),
    error = Color(0xFFF07178),
    onError = Color(0xFF212121),
    errorContainer = Color(0xFF323232),
    onErrorContainer = Color(0xFFF07178),
)

private val AppLightColors = lightColorScheme(
    primary = Color(0xFFFF9800),
    onPrimary = Color(0xFF212121),
    primaryContainer = Color(0xFFFFE0B2),
    onPrimaryContainer = Color(0xFF4A3000),

    secondary = Color(0xFF607D8B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFD8DC),
    onSecondaryContainer = Color(0xFF263238),

    tertiary = Color(0xFF7E57C2),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEDE7F6),
    onTertiaryContainer = Color(0xFF311B92),

    background = Color(0xFFF5F5F5),
    onBackground = Color(0xFF212121),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF212121),
    surfaceVariant = Color(0xFFECEFF1),
    onSurfaceVariant = Color(0xFF455A64),

    outline = Color(0xFF90A4AE),
    outlineVariant = Color(0xFFCFD8DC),

    error = Color(0xFFB00020),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val LightZoneTypography = Typography().run {
    copy(
        displayLarge = displayLarge.lightZoneFont(20, 24),
        displayMedium = displayMedium.lightZoneFont(18, 22),
        displaySmall = displaySmall.lightZoneFont(16, 20),
        headlineLarge = headlineLarge.lightZoneFont(18, 22),
        headlineMedium = headlineMedium.lightZoneFont(16, 20),
        headlineSmall = headlineSmall.lightZoneFont(15, 19),
        titleLarge = titleLarge.lightZoneFont(16, 20),
        titleMedium = titleMedium.lightZoneFont(14, 18),
        titleSmall = titleSmall.lightZoneFont(13, 17),
        bodyLarge = bodyLarge.lightZoneFont(14, 18),
        bodyMedium = bodyMedium.lightZoneFont(13, 18),
        bodySmall = bodySmall.lightZoneFont(12, 16),
        labelLarge = labelLarge.lightZoneFont(13, 16),
        labelMedium = labelMedium.lightZoneFont(12, 16),
        labelSmall = labelSmall.lightZoneFont(11, 14),
    )
}

private fun TextStyle.lightZoneFont(size: Int, lineHeight: Int) = copy(
    fontFamily = FontFamily.SansSerif,
    fontSize = size.sp,
    fontWeight = FontWeight.Normal,
    letterSpacing = 0.sp,
    lineHeight = lineHeight.sp,
)

@Composable
fun LightZoneTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) AppDarkColors else AppLightColors

    MaterialTheme(
        colorScheme = colors,
        typography = LightZoneTypography,
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
            content()
        }
    }
}
