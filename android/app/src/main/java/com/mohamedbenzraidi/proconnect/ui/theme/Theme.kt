package com.mohamedbenzraidi.proconnect.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Pas de couleurs dynamiques (Material You) : l'identité de l'app reste la même sur tous les téléphones.

private val LightColors = lightColorScheme(
    primary = Zellige,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E8E0),
    onPrimaryContainer = ZelligeDeep,
    secondary = InkMuted,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E8E4),
    onSecondaryContainer = Ink,
    tertiary = Safran,
    onTertiary = Ink,
    tertiaryContainer = Color(0xFFFBE7C2),
    onTertiaryContainer = Color(0xFF4A3200),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE4E9E5),
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = PaperRaised,
    surfaceContainerLow = Color(0xFFF7F8F6),
    surfaceContainer = PaperRaised,
    surfaceContainerHigh = PaperRaised,
    surfaceContainerHighest = Color(0xFFE9EDEA),
    outline = Color(0xFF8A9690),
    outlineVariant = Hairline,
    error = Brick,
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = ZelligeLight,
    onPrimary = Color(0xFF00382C),
    primaryContainer = ZelligeDeep,
    onPrimaryContainer = Color(0xFFCFEADF),
    secondary = NightInkMuted,
    onSecondary = NightPaper,
    secondaryContainer = Color(0xFF26302C),
    onSecondaryContainer = NightInk,
    tertiary = SafranLight,
    onTertiary = Color(0xFF3A2600),
    tertiaryContainer = Color(0xFF4A3600),
    onTertiaryContainer = Color(0xFFFBE7C2),
    background = NightPaper,
    onBackground = NightInk,
    surface = NightPaper,
    onSurface = NightInk,
    surfaceVariant = Color(0xFF232C28),
    onSurfaceVariant = NightInkMuted,
    surfaceContainerLowest = Color(0xFF0C110F),
    surfaceContainerLow = NightRaised,
    surfaceContainer = NightRaised,
    surfaceContainerHigh = Color(0xFF212A26),
    surfaceContainerHighest = Color(0xFF29332E),
    outline = Color(0xFF6E7C76),
    outlineVariant = NightHairline,
    error = NightBrick,
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

// Arrondis selon la hiérarchie : petits pour les étiquettes, moyens pour les champs et boutons,
// grands pour les feuilles qui montent du bas.
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ProConnectTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        shapes = AppShapes,
        content = content,
    )
}
