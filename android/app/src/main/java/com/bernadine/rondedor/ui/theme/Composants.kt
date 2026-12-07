package com.bernadine.rondedor.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bernadine.rondedor.R
import com.bernadine.rondedor.ui.theme.BrunOr
import com.bernadine.rondedor.ui.theme.Info
import com.bernadine.rondedor.ui.theme.LocalPaletteRonde
import com.bernadine.rondedor.ui.theme.Or
import com.bernadine.rondedor.ui.theme.OrClair
import com.bernadine.rondedor.ui.theme.OrFonce
import com.bernadine.rondedor.ui.theme.Rose
import com.bernadine.rondedor.ui.theme.Sora
import com.bernadine.rondedor.ui.theme.Succes
import com.bernadine.rondedor.ui.theme.Violet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/* ================================================================
 * COMPOSANTS VISUELS DE RONDE D'OR
 * Piece d'or 3D, pluie de pieces, ronde orbitale, avatars,
 * confettis et animations d'apparition.
 * Toutes les animations s'arretent si le telephone a le reglage
 * d'accessibilite "Supprimer les animations".
 * ================================================================ */

/** Degrade des ecrans de marque (lancement, connexion), selon la palette choisie. */
val DegradeRonde: Brush
    @Composable get() = Brush.verticalGradient(LocalPaletteRonde.current.enTete.take(3))

/** Degrade complet du lancement (jusqu'au bas presque noir). */
val DegradeLancement: Brush
    @Composable get() = Brush.verticalGradient(LocalPaletteRonde.current.enTete)

/** Degrade sombre des cartes principales (tour en cours, tirage), selon la palette. */
val DegradeNuit: Brush
    @Composable get() = LocalPaletteRonde.current.let { Brush.linearGradient(listOf(it.herosHaut, it.herosBas)) }

/** Vrai si les animations du telephone sont activees (accessibilite). */
@Composable
fun animationsActivees(): Boolean {
    val contexte = LocalContext.current
    return remember(contexte) {
        Settings.Global.getFloat(contexte.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
}

/**
 * Piece d'or "R" qui tourne en 3D sur l'axe vertical.
 * graphicsLayer applique une rotation avec perspective (cameraDistance).
 * Quand on voit le dos de la piece, la lettre est masquee.
 */
@Composable
fun PieceOr(modifier: Modifier = Modifier, taille: Dp = 96.dp, tourner: Boolean = true) {
    val anime = tourner && animationsActivees()
    val transition = rememberInfiniteTransition(label = "piece")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "rotation"
    )
    val rotation = if (anime) angle else 0f
    val faceAvant = cos(rotation * PI.toFloat() / 180f) >= 0f

    Box(
        modifier = modifier
            .size(taille)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            // Ombre douce sous la piece
            drawCircle(Color.Black.copy(alpha = 0.16f), radius = r * 0.96f, center = center + Offset(0f, r * 0.07f))
            // Corps : degrade radial avec reflet en haut a gauche
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(OrClair, Or, OrFonce),
                    center = center - Offset(r * 0.35f, r * 0.35f),
                    radius = r * 1.6f
                ),
                radius = r * 0.94f
            )
            // Reliefs du bord
            drawCircle(OrFonce.copy(alpha = 0.55f), radius = r * 0.74f, style = Stroke(width = r * 0.07f))
            drawCircle(OrClair.copy(alpha = 0.7f), radius = r * 0.81f, style = Stroke(width = r * 0.03f))
        }
        if (faceAvant) {
            Text(
                text = "R",
                fontFamily = Sora,
                fontWeight = FontWeight.Bold,
                fontSize = (taille.value * 0.42f).sp,
                color = BrunOr
            )
        }
    }
}

/** Une piece de la pluie de pieces. */
private data class PieceVolante(val x: Float, val depart: Float, val vitesse: Int, val rayon: Float, val phase: Float)

/** Pluie de pieces d'or qui tombent en ondulant (ecrans de marque). */
@Composable
fun PiecesFlottantes(modifier: Modifier = Modifier, nombre: Int = 9) {
    val anime = animationsActivees()
    val pieces = remember(nombre) {
        val hasard = Random(2026)
        List(nombre) { i ->
            PieceVolante(
                x = hasard.nextFloat(),
                depart = hasard.nextFloat(),
                vitesse = 1 + i % 2,
                rayon = 5f + hasard.nextFloat() * 8f,
                phase = hasard.nextFloat() * 6.28f
            )
        }
    }
    val transition = rememberInfiniteTransition(label = "pluie")
    val progression by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing)),
        label = "chute"
    )
    Canvas(modifier) {
        pieces.forEach { p ->
            val avance = if (anime) progression * p.vitesse else 0f
            val y = ((p.depart + avance) % 1f) * (size.height + 40f) - 20f
            val x = p.x * size.width + sin(avance * 2f * PI.toFloat() + p.phase) * 12.dp.toPx()
            val r = p.rayon.dp.toPx()
            val c = Offset(x, y)
            drawCircle(
                brush = Brush.radialGradient(listOf(OrClair, Or, OrFonce), center = c - Offset(r * 0.3f, r * 0.3f), radius = r * 1.5f),
                radius = r,
                center = c
            )
            drawCircle(OrFonce.copy(alpha = 0.5f), radius = r * 0.66f, center = c, style = Stroke(width = r * 0.14f))
        }
    }
}

/** Pile de pieces d'or en perspective (ellipses empilees). */
@Composable
fun PileDePieces(modifier: Modifier = Modifier, largeur: Dp = 96.dp, etages: Int = 7) {
    val tranche = Brush.horizontalGradient(listOf(OrFonce, Or, OrClair, Or, OrFonce))
    Canvas(modifier.size(width = largeur, height = largeur * 1.15f)) {
        val w = size.width
        val ry = w * 0.17f
        val epaisseur = w * 0.11f
        val bas = size.height - ry - 2f
        for (i in 0 until etages) {
            val cy = bas - i * epaisseur
            val haut = cy - epaisseur
            // Dessous et tranche de la piece
            drawOval(tranche, topLeft = Offset(0f, cy - ry), size = Size(w, ry * 2))
            drawRect(tranche, topLeft = Offset(0f, haut), size = Size(w, epaisseur))
            for (k in 1..9) {
                val sx = w * k / 10f
                drawLine(OrFonce.copy(alpha = 0.35f), Offset(sx, haut), Offset(sx, cy), strokeWidth = 1.dp.toPx())
            }
            // Dessus de la piece
            drawOval(
                brush = Brush.radialGradient(listOf(OrClair, Or, OrFonce), center = Offset(w * 0.38f, haut - ry * 0.4f), radius = w * 0.75f),
                topLeft = Offset(0f, haut - ry),
                size = Size(w, ry * 2)
            )
            drawOval(
                color = OrFonce.copy(alpha = 0.45f),
                topLeft = Offset(w * 0.14f, haut - ry * 0.72f),
                size = Size(w * 0.72f, ry * 1.44f),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}

/** Couleurs des avatars (choisies selon le nom). */
private val CouleursAvatar = listOf(
    Color(0xFFE94B7F), Color(0xFF8B3FE0), Color(0xFF1E9E6A),
    Color(0xFF3F7BE0), Color(0xFFD99A00), Color(0xFFDB6A3A)
)

/** Avatar rond avec les initiales du membre. */
@Composable
fun Avatar(
    nom: String,
    modifier: Modifier = Modifier,
    taille: Dp = 40.dp,
    contour: Color = Color.White,
    utilisateurId: Int? = null
) {
    // Photo du membre (chargee une fois depuis le serveur), sinon ses initiales
    if (utilisateurId != null) {
        LaunchedEffect(utilisateurId) { PhotosMembres.charger(utilisateurId) }
    }
    val photo = utilisateurId?.let { PhotosMembres.photo(it) }
    if (photo != null) {
        androidx.compose.foundation.Image(
            bitmap = photo,
            contentDescription = nom,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = modifier.size(taille).clip(CircleShape).border(2.dp, contour, CircleShape)
        )
        return
    }
    val initiales = nom.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    val fond = CouleursAvatar[(nom.hashCode() and 0x7fffffff) % CouleursAvatar.size]
    Box(
        modifier = modifier
            .size(taille)
            .clip(CircleShape)
            .background(fond)
            .border(2.dp, contour, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initiales,
            color = Color.White,
            fontFamily = Sora,
            fontWeight = FontWeight.Bold,
            fontSize = (taille.value * 0.36f).sp
        )
    }
}

/**
 * Ronde 3D : les membres tournent autour d'une pile de pieces.
 * Chaque avatar suit une ellipse (perspective) : ceux de devant sont
 * plus gros, plus opaques et dessines APRES la pile ; ceux de derriere
 * sont plus petits et dessines AVANT. Sans membres : petites pieces.
 */
@Composable
fun RondeOrbitale(
    participants: List<String>,
    modifier: Modifier = Modifier,
    beneficiaire: String? = null,
    hauteur: Dp = 200.dp,
    idsParNom: Map<String, Int> = emptyMap()
) {
    val anime = animationsActivees()
    val transition = rememberInfiniteTransition(label = "ronde")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing)),
        label = "orbite"
    )
    val flottement by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "flottement"
    )
    val angleActuel = if (anime) angle else 20f
    val elements = participants.distinct().take(8).ifEmpty { List(6) { "" } }

    BoxWithConstraints(modifier.fillMaxWidth().height(hauteur), contentAlignment = Alignment.Center) {
        val rx = maxWidth * 0.38f
        val ry = hauteur * 0.2f
        val decalageOrbite = 18.dp

        // Trace de l'orbite
        Canvas(Modifier.fillMaxSize()) {
            val rxPx = rx.toPx()
            val ryPx = ry.toPx()
            drawOval(
                color = Color.White.copy(alpha = 0.18f),
                topLeft = Offset(center.x - rxPx, center.y + decalageOrbite.toPx() - ryPx),
                size = Size(rxPx * 2, ryPx * 2),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        val positions = elements.mapIndexed { i, nom ->
            val theta = (angleActuel + i * 360f / elements.size) * PI.toFloat() / 180f
            Triple(nom, cos(theta), sin(theta))
        }

        // Derriere la pile
        positions.filter { it.third < 0f }.forEach { (nom, x, z) ->
            ElementOrbite(nom, nom.isNotEmpty() && nom == beneficiaire, rx * x, ry * z + decalageOrbite, z, idsParNom[nom])
        }
        PileDePieces(Modifier.offset(y = flottement.dp), largeur = 88.dp)
        // Devant la pile
        positions.filter { it.third >= 0f }.forEach { (nom, x, z) ->
            ElementOrbite(nom, nom.isNotEmpty() && nom == beneficiaire, rx * x, ry * z + decalageOrbite, z, idsParNom[nom])
        }
    }
}

/** Un element de la ronde, mis a l'echelle selon sa profondeur. */
@Composable
private fun ElementOrbite(nom: String, estBeneficiaire: Boolean, dx: Dp, dy: Dp, profondeur: Float, utilisateurId: Int? = null) {
    val proximite = (profondeur + 1f) / 2f
    Box(
        Modifier
            .offset(x = dx, y = dy)
            .graphicsLayer {
                scaleX = 0.7f + 0.3f * proximite
                scaleY = 0.7f + 0.3f * proximite
                alpha = 0.55f + 0.45f * proximite
            }
    ) {
        if (nom.isEmpty()) {
            PieceOr(taille = 26.dp, tourner = false)
        } else {
            Avatar(nom, taille = if (estBeneficiaire) 50.dp else 42.dp, contour = if (estBeneficiaire) Or else Color.White, utilisateurId = utilisateurId)
        }
    }
}

/** En-tete de marque : degrade, orbites, pluie de pieces et piece 3D. */
@Composable
fun EnTeteMarque(modifier: Modifier = Modifier, hauteur: Dp = 260.dp) {
    Box(
        modifier = modifier.fillMaxWidth().height(hauteur).background(DegradeRonde),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            listOf(0.92f, 0.62f).forEach { facteur ->
                val rx = size.width * 0.5f * facteur
                val ry = rx * 0.3f
                drawOval(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(center.x - rx, center.y - ry - 14.dp.toPx()),
                    size = Size(rx * 2, ry * 2),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
        PiecesFlottantes(Modifier.fillMaxSize(), nombre = 8)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PieceOr(taille = 84.dp)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge, color = Color.White)
            Text(
                stringResource(R.string.slogan),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

/** Ecran de lancement anime : degrade, pluie de pieces, cercles et piece 3D. */
@Composable
fun EcranLancement() {
    val apparition = remember { Animatable(0f) }
    LaunchedEffect(Unit) { apparition.animateTo(1f, tween(900)) }
    Box(Modifier.fillMaxSize().background(DegradeLancement), contentAlignment = Alignment.Center) {
        // Deux cercles concentriques autour de la piece
        Canvas(Modifier.fillMaxSize()) {
            val centre = Offset(size.width / 2f, size.height * 0.52f)
            drawCircle(Color.White.copy(alpha = 0.16f), radius = size.width * 0.42f, center = centre, style = Stroke(1.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.22f), radius = size.width * 0.24f, center = centre, style = Stroke(1.dp.toPx()))
        }
        PiecesFlottantes(Modifier.fillMaxSize(), nombre = 14)
        Box(
            Modifier.offset(y = (-60).dp).graphicsLayer {
                alpha = apparition.value
                scaleX = 0.8f + 0.2f * apparition.value
                scaleY = 0.8f + 0.2f * apparition.value
            }
        ) { PieceOr(taille = 124.dp) }
    }
}

/** Photo en bandeau avec un degrade sombre et un titre (Calendrier, Paiements, Membres...). */
@Composable
fun BandeauPhoto(image: Int, titre: String, sousTitre: String, hauteur: Dp = 150.dp) {
    Box(Modifier.fillMaxWidth().height(hauteur).clip(RoundedCornerShape(24.dp))) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(image),
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))
            )
        )
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text(titre, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(sousTitre, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

/** Carte blanche arrondie avec un fin contour (listes de la maquette). */
@Composable
fun CarteBlanche(modifier: Modifier = Modifier, contenu: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) { Column(content = contenu) }
}

/**
 * Secousse en cas d'erreur de saisie + vibration du telephone
 * (fonction de la plateforme, critere 4.2). Renvoie le decalage en dp.
 */
@Composable
fun rememberSecousse(declencheur: Any?): Float {
    val decalage = remember { Animatable(0f) }
    val anime = animationsActivees()
    val retourHaptique = LocalHapticFeedback.current
    LaunchedEffect(declencheur) {
        if (declencheur != null) {
            retourHaptique.performHapticFeedback(HapticFeedbackType.LongPress)
            if (anime) {
                for (valeur in listOf(-16f, 14f, -10f, 6f, -3f, 0f)) decalage.animateTo(valeur, tween(45))
            }
        }
    }
    return decalage.value
}

/** Apparition decalee : chaque element arrive un peu apres le precedent. */
@Composable
fun Apparition(index: Int, contenu: @Composable () -> Unit) {
    val anime = animationsActivees()
    val etatVisible = remember { MutableTransitionState(!anime).apply { targetState = true } }
    val delai = 60 * index.coerceAtMost(8)
    AnimatedVisibility(
        visibleState = etatVisible,
        enter = fadeIn(tween(420, delayMillis = delai)) +
                slideInVertically(animationSpec = tween(420, delayMillis = delai), initialOffsetY = { it / 4 })
    ) {
        contenu()
    }
}

/** Petite etiquette coloree (statut, role). */
@Composable
fun Pastille(texte: String, couleur: Color) {
    Text(
        text = texte,
        style = MaterialTheme.typography.labelMedium,
        color = couleur,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(couleur.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/** Bouton rond (retour, actualiser). */
@Composable
fun BoutonRond(icone: ImageVector, description: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.size(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icone, contentDescription = description, modifier = Modifier.size(22.dp))
        }
    }
}

/** Carte blanche arrondie avec un petit titre en majuscules (formulaires). */
@Composable
fun SectionCarte(titre: String, contenu: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(titre.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            contenu()
        }
    }
}

/** Un confetti qui tombe. */
private data class Confetti(val x: Float, val depart: Float, val couleur: Color, val angle: Float, val vitesse: Int)

private val CouleursConfetti = listOf(Rose, Violet, Or, Succes, Info)

/** Pluie de confettis (celebration). */
@Composable
fun Confettis(modifier: Modifier = Modifier) {
    val anime = animationsActivees()
    val morceaux = remember {
        val hasard = Random(7)
        List(40) { i ->
            Confetti(
                x = hasard.nextFloat(),
                depart = hasard.nextFloat(),
                couleur = CouleursConfetti[i % CouleursConfetti.size],
                angle = hasard.nextFloat() * 360f,
                vitesse = 1 + i % 2
            )
        }
    }
    val transition = rememberInfiniteTransition(label = "confettis")
    val progression by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5000, easing = LinearEasing)),
        label = "chute"
    )
    Canvas(modifier) {
        morceaux.forEach { c ->
            val avance = if (anime) progression * c.vitesse else 0f
            val y = ((c.depart + avance) % 1f) * size.height
            val x = c.x * size.width + sin(avance * 6.283f + c.angle) * 18.dp.toPx()
            rotate(degrees = c.angle + avance * 360f, pivot = Offset(x, y)) {
                drawRect(
                    color = c.couleur,
                    topLeft = Offset(x - 5.dp.toPx(), y - 2.5.dp.toPx()),
                    size = Size(10.dp.toPx(), 5.dp.toPx())
                )
            }
        }
    }
}

/** Ecran "Paiement confirme" : grande piece d'or avec un crochet, confettis, son. */
@Composable
fun CelebrationPaiement(nom: String, montant: String, tour: Int, onFermer: () -> Unit, onVoirRecu: () -> Unit) {
    Dialog(onDismissRequest = onFermer, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val echelle = remember { Animatable(0.3f) }
        val contexte = LocalContext.current
        LaunchedEffect(Unit) {
            // Son de piece a l'ouverture de l'ecran (critere 4.4)
            jouerSonPiece(contexte)
            echelle.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Confettis(Modifier.fillMaxSize())
            Column(
                modifier = Modifier.widthIn(max = 420.dp).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Piece d'or avec un anneau et un crochet
                Box(
                    modifier = Modifier
                        .size(150.dp)
                        .graphicsLayer { scaleX = echelle.value; scaleY = echelle.value }
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(OrClair, Or, OrFonce)))
                        .border(6.dp, OrFonce.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(112.dp).border(3.dp, OrClair.copy(alpha = 0.8f), CircleShape))
                    Icon(Icons.Filled.Check, contentDescription = null, tint = BrunOr, modifier = Modifier.size(82.dp))
                }
                Spacer(Modifier.height(28.dp))
                Text(
                    stringResource(R.string.paiement_confirme),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.paiement_confirme_texte, nom, montant, tour),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onFermer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) { Text(stringResource(R.string.retour_ronde)) }
                Spacer(Modifier.height(12.dp))
                androidx.compose.material3.OutlinedButton(
                    onClick = onVoirRecu,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) { Text(stringResource(R.string.voir_recu), color = MaterialTheme.colorScheme.primary) }
            }
        }
    }
}

/** Petit espace horizontal (utilitaire). */
@Composable
fun EspaceH(largeur: Dp) = Spacer(Modifier.width(largeur))

/** Ligne vide utilitaire pour aligner deux elements. */
@Composable
fun LigneEspacee(contenu: @Composable () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) { contenu() }