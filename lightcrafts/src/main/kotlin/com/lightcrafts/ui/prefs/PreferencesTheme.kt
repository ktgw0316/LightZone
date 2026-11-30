package com.lightcrafts.ui.prefs

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import java.awt.Color as AwtColor
import javax.swing.UIManager

@Composable
internal fun PreferencesTheme(content: @Composable () -> Unit) {
    val colorScheme = remember { colorSchemeFromLookAndFeel() }
    MaterialTheme(colorScheme = colorScheme, content = content)
}

private fun colorSchemeFromLookAndFeel() = run {
    val panel = uiColor("OptionPane.background")
        ?: uiColor("Panel.background")
        ?: Color(0xFF303030)
    val foreground = uiColor("Label.foreground")
        ?: Color(0xFFE5E5E5)
    val accent = uiColor("Component.accentColor")
        ?: uiColor("List.selectionBackground")
        ?: Color(0xFFFE9B0E)
    val field = uiColor("TextField.background") ?: panel
    val dark = panel.luminance() < 0.5f
    val button = uiColor("Button.background")
        ?: if (dark) Color(0xFF454545) else Color(0xFFEFEFEF)
    val border = uiColor("Component.borderColor")
        ?: uiColor("TextField.borderColor")
        ?: foreground.copy(alpha = 0.35f)
    val defaults = if (dark) darkColorScheme() else lightColorScheme()

    defaults.copy(
        primary = accent,
        onPrimary = uiColor("Button.foreground") ?: foreground,
        secondary = accent,
        onSecondary = uiColor("Button.foreground") ?: foreground,
        tertiary = accent,
        onTertiary = uiColor("Button.foreground") ?: foreground,
        background = panel,
        onBackground = foreground,
        surface = panel,
        onSurface = foreground,
        surfaceVariant = field,
        onSurfaceVariant = foreground,
        surfaceContainerLowest = panel,
        surfaceContainerLow = panel,
        surfaceContainer = panel,
        surfaceContainerHigh = button,
        surfaceContainerHighest = field,
        outline = border,
        outlineVariant = border,
    )
}

private fun uiColor(key: String): Color? =
    UIManager.getColor(key)?.toComposeColor()

private fun AwtColor.toComposeColor() = Color(
    red / 255f,
    green / 255f,
    blue / 255f,
    alpha / 255f,
)

private fun Color.luminance(): Float =
    0.2126f * red + 0.7152f * green + 0.0722f * blue
