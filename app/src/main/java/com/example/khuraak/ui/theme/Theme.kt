package com.example.khuraak.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = Saffron,
    onPrimary = Paper,
    secondary = CurryLeaf,
    onSecondary = Paper,
    tertiary = Haldi,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = CardLight,
    onSurfaceVariant = Ink,
    error = Warning,
)

private val DarkColors = darkColorScheme(
    primary = SaffronLight,
    onPrimary = PaperDark,
    secondary = CurryLeafLight,
    onSecondary = PaperDark,
    tertiary = Haldi,
    background = PaperDark,
    onBackground = InkLight,
    surface = PaperDark,
    onSurface = InkLight,
    surfaceVariant = CardDark,
    onSurfaceVariant = InkLight,
)

/** Brand colours always (no dynamic wallpaper colours), light and dark. */
@Composable
fun KhuraakTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
