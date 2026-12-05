package com.bernadine.rondedor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/* Theme clair "Rose poudre" (par defaut). */
private val ThemeRosePoudre = lightColorScheme(
    primary = Rose,
    onPrimary = Color.White,
    primaryContainer = RoseClair,
    onPrimaryContainer = Encre,
    secondary = Violet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE3FF),
    onSecondaryContainer = Nuit,
    tertiary = OrFonce,
    onTertiary = Encre,
    tertiaryContainer = OrClair,
    onTertiaryContainer = BrunOr,
    background = RosePoudre,
    onBackground = Encre,
    surface = Color.White,
    onSurface = Encre,
    surfaceVariant = RoseClair,
    onSurfaceVariant = EncreDouce,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF8FA),
    surfaceContainer = Color(0xFFFFF0F5),
    surfaceContainerHigh = Color(0xFFFFE9F0),
    surfaceContainerHighest = Color(0xFFFFE2EB),
    outline = Color(0xFFF0C9D7),
    outlineVariant = Color(0xFFF6DCE6),
    error = Alerte,
    onError = Color.White
)

/* Theme sombre "Nuit" (suit le reglage du telephone). */
private val ThemeNuit = darkColorScheme(
    primary = Color(0xFFFF7EA6),
    onPrimary = Color(0xFF3B0A1E),
    primaryContainer = Color(0xFF5A2443),
    onPrimaryContainer = Color(0xFFFFD9E5),
    secondary = Color(0xFFC49BFF),
    onSecondary = Nuit,
    tertiary = Or,
    onTertiary = BrunOr,
    background = Nuit,
    onBackground = Color(0xFFF6EEFB),
    surface = Color(0xFF1F1238),
    onSurface = Color(0xFFF6EEFB),
    surfaceVariant = Color(0xFF2F1D52),
    onSurfaceVariant = Color(0xFFC8B9DA),
    surfaceContainerLowest = Color(0xFF120A24),
    surfaceContainerLow = Color(0xFF1B1033),
    surfaceContainer = Color(0xFF22143D),
    surfaceContainerHigh = Color(0xFF2A1A49),
    surfaceContainerHighest = Color(0xFF321F55),
    outline = Color(0xFF4D3A70),
    outlineVariant = Color(0xFF3A2A5A),
    error = Color(0xFFFF8A80),
    onError = Nuit
)

/* Coins arrondis genereux, comme dans la maquette. */
private val FormesRonde = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun RondeDorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) ThemeNuit else ThemeRosePoudre,
        typography = Typography,
        shapes = FormesRonde,
        content = content
    )
}