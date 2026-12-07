package com.bernadine.rondedor.ui

import android.content.Context
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.VideoView
import android.net.Uri
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bernadine.rondedor.ui.theme.LocalPaletteRonde
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.Image
import androidx.compose.ui.unit.Dp
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.AccountBalance
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.bernadine.rondedor.R
import com.bernadine.rondedor.ui.theme.Nuit
import com.bernadine.rondedor.ui.theme.Or

/* ================================================================
 * ACCUEIL (presentation), GUIDE EN IMAGES, SON et DEVERROUILLAGE PAR EMPREINTE
 * ================================================================ */

/**
 * Ecran d'accueil (maquette) : photo plein ecran, degrade sombre,
 * pieces qui tombent, titre, "Commencer" et "J'ai deja un compte".
 */
@Composable
fun AccueilEcran(onCommencer: () -> Unit, onDejaCompte: () -> Unit) {
    val p = LocalPaletteRonde.current
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Image(
            painter = painterResource(R.drawable.photo_accueil),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Degrade : transparent en haut, couleur de la palette en bas
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.25f),
                    0.45f to Color.Transparent,
                    0.72f to p.herosBas.copy(alpha = 0.85f),
                    1f to p.herosHaut
                )
            )
        )
        PiecesFlottantes(Modifier.fillMaxSize(), nombre = 5)
        // Logo en haut a gauche
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            PieceOr(taille = 26.dp, tourner = false)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).widthIn(max = 560.dp).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.accueil_titre), style = MaterialTheme.typography.headlineLarge, color = Color.White)
            Text(stringResource(R.string.accueil_texte), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onCommencer,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = p.herosHaut),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) { Text(stringResource(R.string.commencer), style = MaterialTheme.typography.labelLarge) }
            OutlinedButton(
                onClick = onDejaCompte,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) { Text(stringResource(R.string.deja_un_compte), color = Color.White, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

/** Une page du guide : illustration, titre et explication. */
private data class PageGuide(val titre: Int, val texte: Int, val illustration: @Composable () -> Unit)

/** Pastille ronde avec une icone (pour les illustrations du guide). */
@Composable
private fun BadgeIcone(icone: ImageVector, fond: Color, taille: Dp = 64.dp) {
    Box(Modifier.size(taille).clip(CircleShape).background(fond), contentAlignment = Alignment.Center) {
        Icon(icone, contentDescription = null, tint = Color.White, modifier = Modifier.size(taille * 0.5f))
    }
}

/**
 * Ecran "Comment ca marche ?" : 5 pages illustrees qu'on fait defiler
 * avec le doigt (HorizontalPager). Les illustrations sont dessinees
 * dans l'application (piece d'or, ronde, avatars) : aucune image externe.
 */
@Composable
fun EcranGuide(onRetour: () -> Unit) {
    val pages = listOf(
        PageGuide(R.string.guide_titre1, R.string.guide_texte1) {
            // Video de presentation (res/raw/video_intro.mp4, critere 4.4)
            VideoIntro(Modifier.fillMaxSize())
        },
        PageGuide(R.string.guide_titre2, R.string.guide_texte2) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar("Awa", taille = 52.dp)
                PieceOr(taille = 70.dp)
                PileDePieces(largeur = 90.dp)
                PieceOr(taille = 70.dp)
                Avatar("Bob", taille = 52.dp)
            }
        },
        PageGuide(R.string.guide_titre3, R.string.guide_texte3) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar("Nadia", taille = 92.dp, contour = Or)
                PileDePieces(largeur = 80.dp, etages = 5)
            }
        },
        PageGuide(R.string.guide_titre4, R.string.guide_texte4) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                BadgeIcone(Icons.Filled.AccountBalance, Color(0xFFE94B7F))
                BadgeIcone(Icons.Filled.PhoneAndroid, Color(0xFFD99A00))
                BadgeIcone(Icons.Filled.VerifiedUser, Color(0xFF1E9E6A))
            }
        },
        PageGuide(R.string.guide_titre5, R.string.guide_texte5) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                BadgeIcone(Icons.Filled.NotificationsActive, Color(0xFF8B3FE0))
                BadgeIcone(Icons.Filled.CalendarMonth, Color(0xFF3F7BE0))
                BadgeIcone(Icons.Filled.Forum, Color(0xFFE94B7F))
            }
        }
    )
    val etatPages = rememberPagerState(pageCount = { pages.size })
    val portee = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BarreHaut(stringResource(R.string.comment_ca_marche), onRetour)
            HorizontalPager(state = etatPages, modifier = Modifier.weight(1f).fillMaxWidth()) { index ->
                val page = pages[index]
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(32.dp)).background(DegradeNuit),
                        contentAlignment = Alignment.Center
                    ) { page.illustration() }
                    Text(
                        stringResource(R.string.guide_etape, index + 1, pages.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(stringResource(page.titre), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        stringResource(page.texte),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // Points de progression
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                repeat(pages.size) { i ->
                    val actif = i == etatPages.currentPage
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .size(width = if (actif) 22.dp else 8.dp, height = 8.dp)
                            .clip(CircleShape)
                            .background(if (actif) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                    )
                }
            }
            val derniere = etatPages.currentPage == pages.size - 1
            Button(
                onClick = {
                    if (derniere) onRetour()
                    else portee.launch { etatPages.animateScrollToPage(etatPages.currentPage + 1) }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) { Text(stringResource(if (derniere) R.string.compris else R.string.suivant)) }
        }
    }
}

/**
 * Video de presentation (critere 4.4) : res/raw/video_intro.mp4,
 * jouee en boucle avec son son (tintement des pieces).
 * Toucher la video la met en pause ou la relance.
 * VideoView est une vue Android classique, integree a Compose avec AndroidView.
 */
@Composable
fun VideoIntro(modifier: Modifier = Modifier) {
    val contexte = LocalContext.current
    val idVideo = remember { idRessourceBrute(contexte, "video_intro") }
    if (idVideo == 0) {
        // Video absente : on garde l'illustration dessinee
        RondeOrbitale(participants = listOf("Awa", "Bob", "Kim", "Nadia", "Jules"), hauteur = 230.dp)
        return
    }
    var enPause by remember { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(Uri.parse("android.resource://${ctx.packageName}/$idVideo"))
                    setOnPreparedListener { lecteur ->
                        lecteur.isLooping = true
                        start()
                    }
                    setOnClickListener {
                        if (isPlaying) pause() else start()
                        enPause = !isPlaying
                    }
                }
            },
            onRelease = { vue -> vue.stopPlayback() },   // libere le lecteur en quittant l'ecran
            modifier = Modifier.fillMaxSize()
        )
        if (enPause) {
            Icon(Icons.Filled.PlayCircle, contentDescription = stringResource(R.string.lire_video), tint = Color.White, modifier = Modifier.size(64.dp))
        }
    }
}

/** Identifiant d'un fichier de res/raw, ou 0 s'il n'existe pas encore. */
@Suppress("DiscouragedApi")
fun idRessourceBrute(contexte: Context, nom: String): Int =
    contexte.resources.getIdentifier(nom, "raw", contexte.packageName)

/**
 * Son de piece a la confirmation d'un paiement (critere 4.4).
 * Joue res/raw/son_piece.mp3 avec MediaPlayer ; si le fichier manque,
 * un petit son systeme (ToneGenerator) le remplace.
 */
fun jouerSonPiece(contexte: Context) {
    val idSon = idRessourceBrute(contexte, "son_piece")
    if (idSon != 0) {
        val lecteur = MediaPlayer.create(contexte, idSon) ?: return
        lecteur.setOnCompletionListener { it.release() }   // libere le lecteur a la fin
        lecteur.start()
    } else {
        try {
            val tonalite = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tonalite.startTone(ToneGenerator.TONE_PROP_ACK, 400)
            Handler(Looper.getMainLooper()).postDelayed({ tonalite.release() }, 600)
        } catch (e: RuntimeException) {
            // Pas de son disponible (rare) : on ignore
        }
    }
}

/* ---------------- Empreinte digitale (critere 4.2) ---------------- */

/** Vrai si le telephone a un capteur ET une empreinte enregistree. */
fun empreinteDisponible(contexte: Context): Boolean =
    BiometricManager.from(contexte).canAuthenticate(BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

/** Affiche la fenetre systeme "Touchez le capteur". */
fun demanderEmpreinte(
    activite: FragmentActivity,
    titre: String,
    sousTitre: String,
    texteAnnuler: String,
    onSucces: () -> Unit
) {
    val invite = BiometricPrompt(
        activite,
        ContextCompat.getMainExecutor(activite),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(resultat: BiometricPrompt.AuthenticationResult) = onSucces()
        }
    )
    val infos = BiometricPrompt.PromptInfo.Builder()
        .setTitle(titre)
        .setSubtitle(sousTitre)
        .setNegativeButtonText(texteAnnuler)
        .setAllowedAuthenticators(BIOMETRIC_WEAK)
        .build()
    invite.authenticate(infos)
}

/**
 * Ecran de deverrouillage : a la reouverture d'une session,
 * l'empreinte est demandee avant d'afficher les tontines.
 */
@Composable
fun EcranDeverrouillage(nom: String, photo: Bitmap?, onDeverrouille: () -> Unit, onMotDePasse: () -> Unit) {
    val activite = LocalContext.current as? FragmentActivity
    val titre = stringResource(R.string.deverrouiller_titre)
    val sousTitre = stringResource(R.string.deverrouiller_sous)
    val annuler = stringResource(R.string.utiliser_mot_de_passe)
    val demander = {
        if (activite != null) demanderEmpreinte(activite, titre, sousTitre, annuler, onDeverrouille) else onDeverrouille()
    }
    // La fenetre s'ouvre toute seule a l'arrivee sur l'ecran
    LaunchedEffect(Unit) { demander() }

    val transition = rememberInfiniteTransition(label = "onde")
    val onde by transition.animateFloat(0.85f, 1.25f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "echelle")

    Box(Modifier.fillMaxSize().background(Nuit), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PhotoOuAvatar(nom, photo, 76.dp)
            Text(stringResource(R.string.bon_retour), style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.75f))
            Text(nom, style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Spacer(Modifier.height(24.dp))
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(132.dp)
                        .graphicsLayer { scaleX = onde; scaleY = onde; alpha = 1.3f - onde }
                        .clip(CircleShape)
                        .background(Or.copy(alpha = 0.25f))
                )
                Surface(
                    onClick = demander,
                    shape = CircleShape,
                    color = Or.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Or.copy(alpha = 0.6f)),
                    modifier = Modifier.size(112.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = titre, tint = Or, modifier = Modifier.size(60.dp))
                    }
                }
            }
            Text(stringResource(R.string.touchez_capteur), style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(
                stringResource(R.string.empreinte_protege),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = onMotDePasse,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(annuler, color = Color.White) }
        }
    }
}
