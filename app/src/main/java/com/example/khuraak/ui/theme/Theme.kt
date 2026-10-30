package com.example.khuraak.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/*
 * Every colour role is set, so Material components (dialogs, text fields, chips, switches, menus)
 * use Khuraak's warm saffron and paper tones instead of Material's default purple.
 */
private val LightColors = lightColorScheme(
    primary = Saffron,
    onPrimary = Paper,
    primaryContainer = Color(0xFFFBD9BC),
    onPrimaryContainer = Color(0xFF3A1A00),
    inversePrimary = SaffronLight,
    secondary = CurryLeaf,
    onSecondary = Paper,
    secondaryContainer = Color(0xFFCDE8D4),
    onSecondaryContainer = Color(0xFF0D2B16),
    tertiary = Haldi,
    onTertiary = Ink,
    tertiaryContainer = Color(0xFFFFE9A8),
    onTertiaryContainer = Color(0xFF3A2C00),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = CardLight,
    onSurfaceVariant = Ink,
    surfaceTint = Saffron,
    inverseSurface = Color(0xFF352F29),
    inverseOnSurface = Paper,
    error = Warning,
    onError = Paper,
    errorContainer = Color(0xFFFFDAD2),
    onErrorContainer = Color(0xFF3A0B00),
    outline = Color(0xFF8A7D6E),
    outlineVariant = Color(0xFFD9CDBE),
    scrim = Color.Black,
    surfaceBright = Paper,
    surfaceDim = Color(0xFFE4DAD0),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F1E9),
    surfaceContainer = CardLight,
    surfaceContainerHigh = Color(0xFFEEE5D9),
    surfaceContainerHighest = Color(0xFFE8DECF),
)

private val DarkColors = darkColorScheme(
    primary = SaffronLight,
    onPrimary = PaperDark,
    primaryContainer = Color(0xFF7A3A08),
    onPrimaryContainer = Color(0xFFFFDCC2),
    inversePrimary = Saffron,
    secondary = CurryLeafLight,
    onSecondary = PaperDark,
    secondaryContainer = Color(0xFF1E4A2A),
    onSecondaryContainer = Color(0xFFCDE8D4),
    tertiary = Haldi,
    onTertiary = PaperDark,
    tertiaryContainer = Color(0xFF5A4500),
    onTertiaryContainer = Color(0xFFFFE9A8),
    background = PaperDark,
    onBackground = InkLight,
    surface = PaperDark,
    onSurface = InkLight,
    surfaceVariant = CardDark,
    onSurfaceVariant = InkLight,
    surfaceTint = SaffronLight,
    inverseSurface = InkLight,
    inverseOnSurface = Ink,
    error = Color(0xFFFFB4A2),
    onError = Color(0xFF5A1A00),
    errorContainer = Color(0xFF7A2A10),
    onErrorContainer = Color(0xFFFFDAD2),
    outline = Color(0xFF9C8F80),
    outlineVariant = Color(0xFF4A4037),
    scrim = Color.Black,
    surfaceBright = Color(0xFF3A322A),
    surfaceDim = PaperDark,
    surfaceContainerLowest = Color(0xFF110E0B),
    surfaceContainerLow = Color(0xFF1F1A15),
    surfaceContainer = CardDark,
    surfaceContainerHigh = Color(0xFF342C24),
    surfaceContainerHighest = Color(0xFF3F362D),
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
