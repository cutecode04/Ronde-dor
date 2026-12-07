package com.bernadine.rondedor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Une palette de l'ecran Apparence : couleur principale, fonds,
 * degrade des cartes "heros" et degrade de l'en-tete de connexion.
 */
data class PaletteRonde(
    val code: String,
    val principale: Color,
    val principaleClaire: Color,   // fonds des champs et des puces
    val fond: Color,               // fond des ecrans (mode clair)
    val herosHaut: Color,          // cartes sombres (tour en cours...)
    val herosBas: Color,
    val enTete: List<Color>,       // degrade de l'en-tete (lancement, connexion)
    val principaleNuit: Color,     // couleur principale en mode sombre
    val fondNuit: Color,
    val surfaceNuit: Color
)

/* Les 4 palettes de la maquette (ecran Apparence). */
val PALETTES = listOf(
    PaletteRonde(
        "rose", Rose, RoseClair, RosePoudre, Color(0xFF3D1E73), Color(0xFF1F1040),
        listOf(Color(0xFFF46B9A), Color(0xFFC04FD6), Color(0xFF6A2FC2), Color(0xFF2A1550)),
        Color(0xFFFF7EA6), Nuit, Color(0xFF1F1238)
    ),
    PaletteRonde(
        "bleu", Color(0xFF2F5BEA), Color(0xFFE2E9FF), Color(0xFFF5F7FF), Color(0xFF1B2A5C), Color(0xFF0D1533),
        listOf(Color(0xFF5B8BFF), Color(0xFF2F5BEA), Color(0xFF1B2A7A), Color(0xFF0D1533)),
        Color(0xFF8CA8FF), Color(0xFF0B1226), Color(0xFF141E3D)
    ),
    PaletteRonde(
        "emeraude", Color(0xFF12976E), Color(0xFFDDF5EC), Color(0xFFF3FBF7), Color(0xFF0E4D3B), Color(0xFF06261D),
        listOf(Color(0xFF3BCB98), Color(0xFF12976E), Color(0xFF0A5A43), Color(0xFF06261D)),
        Color(0xFF5FD9AC), Color(0xFF07170F), Color(0xFF10261C)
    ),
    PaletteRonde(
        "lilas", Color(0xFF7C4DFF), Color(0xFFEDE5FF), Color(0xFFF8F5FF), Color(0xFF3A2477), Color(0xFF1C1040),
        listOf(Color(0xFFB39DFF), Color(0xFF7C4DFF), Color(0xFF4A2BA8), Color(0xFF1C1040)),
        Color(0xFFB39DFF), Color(0xFF120B26), Color(0xFF1F1640)
    )
)

fun paletteParCode(code: String): PaletteRonde = PALETTES.firstOrNull { it.code == code } ?: PALETTES.first()

/** Palette en cours, lue par les composants (cartes heros, en-tetes). */
val LocalPaletteRonde = staticCompositionLocalOf { PALETTES.first() }

/* Coins arrondis genereux, comme dans la maquette. */
private val FormesRonde = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/**
 * Theme de l'application.
 * palette : rose, bleu, emeraude ou lilas ; mode : clair, auto ou sombre.
 */
@Composable
fun RondeDorTheme(
    palette: String = "rose",
    mode: String = "clair",
    content: @Composable () -> Unit
) {
    val p = paletteParCode(palette)
    val sombre = when (mode) {
        "sombre" -> true
        "clair" -> false
        else -> isSystemInDarkTheme()
    }
    val couleurs = if (sombre) {
        darkColorScheme(
            primary = p.principaleNuit,
            onPrimary = Color(0xFF1A0B14),
            primaryContainer = p.principale.copy(alpha = 0.35f).compositeOver(p.surfaceNuit),
            onPrimaryContainer = Color.White,
            secondary = p.principaleNuit,
            secondaryContainer = p.surfaceNuit,
            onSecondaryContainer = Color(0xFFF6EEFB),
            tertiary = Or,
            onTertiary = BrunOr,
            background = p.fondNuit,
            onBackground = Color(0xFFF6EEFB),
            surface = p.surfaceNuit,
            onSurface = Color(0xFFF6EEFB),
            surfaceVariant = p.surfaceNuit,
            onSurfaceVariant = Color(0xFFC8B9DA),
            surfaceContainerLowest = p.fondNuit,
            surfaceContainerLow = p.surfaceNuit,
            surfaceContainer = p.surfaceNuit,
            surfaceContainerHigh = p.surfaceNuit,
            surfaceContainerHighest = p.surfaceNuit,
            outline = Color(0xFF4D3A70),
            outlineVariant = Color(0xFF3A2A5A),
            error = Color(0xFFFF8A80),
            onError = Color.Black
        )
    } else {
        lightColorScheme(
            primary = p.principale,
            onPrimary = Color.White,
            primaryContainer = p.principaleClaire,
            onPrimaryContainer = Encre,
            secondary = p.herosHaut,
            onSecondary = Color.White,
            secondaryContainer = p.principaleClaire,
            onSecondaryContainer = Encre,
            tertiary = OrFonce,
            onTertiary = Encre,
            tertiaryContainer = OrClair,
            onTertiaryContainer = BrunOr,
            background = p.fond,
            onBackground = Encre,
            surface = Color.White,
            onSurface = Encre,
            surfaceVariant = p.principaleClaire,
            onSurfaceVariant = EncreDouce,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = p.fond,
            surfaceContainer = p.fond,
            surfaceContainerHigh = p.principaleClaire,
            surfaceContainerHighest = p.principaleClaire,
            outline = p.principale.copy(alpha = 0.25f).compositeOver(Color.White),
            outlineVariant = p.principale.copy(alpha = 0.12f).compositeOver(Color.White),
            error = Alerte,
            onError = Color.White
        )
    }
    CompositionLocalProvider(LocalPaletteRonde provides p) {
        MaterialTheme(
            colorScheme = couleurs,
            typography = Typography,
            shapes = FormesRonde,
            content = content
        )
    }
}

/** Superpose une couleur transparente sur un fond opaque. */
private fun Color.compositeOver(fond: Color): Color {
    val a = alpha
    return Color(
        red = red * a + fond.red * (1 - a),
        green = green * a + fond.green * (1 - a),
        blue = blue * a + fond.blue * (1 - a),
        alpha = 1f
    )
}
