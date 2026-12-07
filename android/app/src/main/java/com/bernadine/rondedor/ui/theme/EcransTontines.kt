@file:OptIn(ExperimentalMaterial3Api::class)

package com.bernadine.rondedor.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.Cotisation
import com.bernadine.rondedor.data.NotificationRonde
import com.bernadine.rondedor.data.TableauDeBord
import com.bernadine.rondedor.data.TontineResume
import com.bernadine.rondedor.ui.theme.Alerte
import com.bernadine.rondedor.ui.theme.BrunOr
import com.bernadine.rondedor.ui.theme.Or
import com.bernadine.rondedor.ui.theme.OrFonce
import com.bernadine.rondedor.ui.theme.Succes
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

/** Date courte de la maquette : "24 oct." */
fun dateCourte(iso: String?): String = try {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso!!.take(10))!!
    SimpleDateFormat("d MMM", Locale.getDefault()).format(date)
} catch (e: Exception) {
    iso.orEmpty()
}

/** Rythme : "Chaque semaine", "Toutes les 2 semaines", "Chaque jour"... */
@Composable
fun texteRythme(valeur: Int, unite: String): String = when {
    unite == "jours" && valeur == 1 -> stringResource(R.string.rythme_jour)
    unite == "jours" -> stringResource(R.string.rythme_jours, valeur)
    valeur == 1 -> stringResource(R.string.rythme_semaine)
    else -> stringResource(R.string.rythme_semaines, valeur)
}

/* ================================================================
 * ECRAN "MES TONTINES"
 * Grille adaptative : 1 colonne sur telephone, plusieurs en paysage
 * ou sur tablette (critere 3.3). Apparition decalee des cartes.
 * ================================================================ */
@Composable
fun MesTontinesEcran(
    etat: TontinesEtat,
    nom: String,
    onOuvrir: (Int) -> Unit,
    onRafraichir: () -> Unit,
    onCreer: () -> Unit,
    onGuide: () -> Unit,
    photo: Bitmap? = null,
    notificationsNonLues: Int = 0,
    derniereActivite: NotificationRonde? = null,
    onNotifications: () -> Unit = {},
    onRejoindre: () -> Unit = {}
) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (etat.chargement && etat.tontines.isEmpty()) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 330.dp),
                contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EnTeteAccueil(nom, photo, notificationsNonLues, onGuide, onNotifications)
                }
                when {
                    etat.message != null && etat.tontines.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AfficherMessage(etat.message)
                            Button(onClick = onRafraichir) { Text(stringResource(R.string.reessayer)) }
                        }
                    }

                    etat.tontines.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                        PremiereVisite(onCreer, onRejoindre)
                    }

                    else -> {
                        val vedette = etat.tontines.firstOrNull { it.tourEnCours != null }
                        if (vedette != null) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Apparition(0) { CarteVedette(vedette) { onOuvrir(vedette.id) } }
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.mes_tontines), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                                TextButton(onClick = onRejoindre) { Text(stringResource(R.string.rejoindre_court)) }
                                TextButton(onClick = onCreer) { Text(stringResource(R.string.nouvelle_court)) }
                            }
                        }
                        itemsIndexed(etat.tontines, key = { _, t -> t.id }) { index, tontine ->
                            Apparition(index + 1) { CarteTontine(tontine) { onOuvrir(tontine.id) } }
                        }
                    }
                }
            }
        }
        // "Joel a paye 50 CAD" : derniere activite, affichee quelques secondes
        ToastActivite(derniereActivite, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

/** En-tete : photo, "Bonjour" + nom, guide et cloche des notifications. */
@Composable
private fun EnTeteAccueil(nom: String, photo: Bitmap?, nonLues: Int, onGuide: () -> Unit, onNotifications: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        PhotoOuAvatar(nom, photo, 46.dp, contour = MaterialTheme.colorScheme.primaryContainer)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.bonjour_court), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(nom, style = MaterialTheme.typography.titleMedium)
        }
        IconButton(onClick = onGuide) {
            Icon(Icons.Filled.Lightbulb, contentDescription = stringResource(R.string.comment_ca_marche), tint = MaterialTheme.colorScheme.primary)
        }
        IconButton(onClick = onNotifications) {
            BadgedBox(badge = { if (nonLues > 0) Badge { Text(nonLues.coerceAtMost(9).toString()) } }) {
                Icon(Icons.Filled.Notifications, contentDescription = stringResource(R.string.notifications))
            }
        }
    }
}

/** Grande carte sombre de la tontine en cours, avec la ronde 3D des membres. */
@Composable
private fun CarteVedette(tontine: TontineResume, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.background(DegradeNuit).padding(22.dp)) {
            Text(
                stringResource(R.string.tour_x_sur_n, tontine.tourEnCours ?: 0, tontine.nombreTours),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.7f)
            )
            Text(
                tontine.beneficiaireNom?.let { stringResource(R.string.recoit_le_pot, it) } ?: tontine.nom,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White
            )
            RondeOrbitale(
                participants = tontine.membresNoms.orEmpty(),
                beneficiaire = tontine.beneficiaireNom,
                hauteur = 200.dp,
                idsParNom = tontine.membresNoms.orEmpty().zip(tontine.membresIds.orEmpty()).toMap()
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1.4f)) {
                    Text(stringResource(R.string.pot_du_tour), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                    MontantUneLigne(formaterMontant(tontine.potCents, tontine.devise))
                    if (tontine.potConvertiCents != null && tontine.deviseUtilisateur != null) {
                        Text(
                            "≈ " + formaterMontant(tontine.potConvertiCents, tontine.deviseUtilisateur),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.limite), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                    Text(dateCourte(tontine.dateLimite), style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1)
                }
                Surface(shape = RoundedCornerShape(14.dp), color = Or) {
                    Text(
                        stringResource(R.string.voir),
                        style = MaterialTheme.typography.labelLarge,
                        color = BrunOr,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

/** Montant en blanc sur une seule ligne : police plus petite s'il est long (ex. 400 000 FCFA). */
@Composable
private fun MontantUneLigne(texte: String) {
    Text(
        texte,
        style = if (texte.length > 10) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
        color = Color.White,
        maxLines = 1,
        softWrap = false
    )
}

/** Carte d'une tontine de la liste. */
@Composable
fun CarteTontine(tontine: TontineResume, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) { PileDePieces(largeur = 26.dp, etages = 3) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tontine.nom, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        texteRythme(tontine.frequenceValeur, tontine.frequenceUnite) + " · " +
                            stringResource(R.string.n_membres, tontine.membresNoms?.size ?: 0),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formaterMontant(tontine.montantCents, tontine.devise), style = MaterialTheme.typography.titleMedium)
                    // Equivalent dans ma devise (ex. tontine en FCFA, moi au Canada)
                    if (tontine.montantConvertiCents != null && tontine.deviseUtilisateur != null) {
                        Text(
                            "≈ " + formaterMontant(tontine.montantConvertiCents, tontine.deviseUtilisateur),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { if (tontine.nombreTours > 0) (tontine.tourEnCours ?: tontine.nombreTours).toFloat() / tontine.nombreTours else 0f },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer
            )
        }
    }
}

/** Carte sombre "Joel a paye 50 CAD", qui disparait apres 5 secondes. */
@Composable
private fun ToastActivite(activite: NotificationRonde?, modifier: Modifier) {
    var visible by remember(activite?.id) { mutableStateOf(activite != null) }
    LaunchedEffect(activite?.id) {
        if (activite != null) {
            delay(5000)
            visible = false
        }
    }
    AnimatedVisibility(
        visible = visible && activite != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        if (activite != null) {
            Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF231A2E), modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(activite.donnees.nom ?: "?", taille = 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(titreNotification(activite), style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(
                            "${activite.donnees.tontine.orEmpty()} · ${stringResource(R.string.a_l_instant)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Succes)
                }
            }
        }
    }
}

/** Premiere visite : aucune tontine. */
@Composable
private fun PremiereVisite(onCreer: () -> Unit, onRejoindre: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(stringResource(R.string.mes_tontines), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.fillMaxWidth())
        Box(
            Modifier.size(220.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PieceOr(taille = 64.dp)
                PileDePieces(largeur = 80.dp, etages = 3)
            }
            RondeOrbitale(participants = emptyList(), hauteur = 200.dp)
        }
        Text(stringResource(R.string.premiere_ronde_titre), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            stringResource(R.string.premiere_ronde_texte),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onCreer, shape = RoundedCornerShape(16.dp), modifier = Modifier.height(52.dp)) {
            Text(stringResource(R.string.creer_une_tontine))
        }
        TextButton(onClick = onRejoindre) { Text(stringResource(R.string.rejoindre_avec_code)) }
    }
}

/* ================================================================
 * ECRAN "DETAIL D'UNE TONTINE" (tableau de bord)
 * ================================================================ */

/** Barre du haut : bouton retour, actions, grand titre. */
@Composable
fun BarreHaut(
    titre: String,
    onRetour: () -> Unit,
    onRafraichir: (() -> Unit)? = null,
    sousTitre: String? = null,
    onHistorique: (() -> Unit)? = null,
    onTchat: (() -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BoutonRond(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.retour), onRetour)
            Spacer(Modifier.weight(1f))
            if (onTchat != null) {
                BoutonRond(Icons.AutoMirrored.Filled.Chat, stringResource(R.string.tchat), onTchat)
                Spacer(Modifier.width(10.dp))
            }
            if (onHistorique != null) {
                BoutonRond(Icons.Filled.History, stringResource(R.string.historique), onHistorique)
                Spacer(Modifier.width(10.dp))
            }
            if (onRafraichir != null) {
                BoutonRond(Icons.Filled.Refresh, stringResource(R.string.rafraichir), onRafraichir)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(titre, style = MaterialTheme.typography.headlineMedium)
        if (sousTitre != null) {
            Text(sousTitre, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Raccourci rond avec un titre (Discussion, Membres, Calendrier...). */
@Composable
private fun Raccourci(icone: ImageVector, titre: String, onClick: () -> Unit) {
    Column(
        Modifier.width(76.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) { Icon(icone, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        Spacer(Modifier.height(6.dp))
        Text(titre, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
fun DetailTontineEcran(
    etat: DetailEtat,
    onRetour: () -> Unit,
    onRafraichir: () -> Unit,
    onSignaler: (Int) -> Unit,
    onConfirmer: (Int) -> Unit,
    onCloturer: () -> Unit,
    onFermerCelebration: () -> Unit,
    onHistorique: () -> Unit = {},
    onTchat: () -> Unit = {},
    onMembres: () -> Unit = {},
    onInviter: () -> Unit = {},
    onTirage: () -> Unit = {},
    onRecu: (Int) -> Unit = {}
) {
    val tableau = etat.tableau
    val devise = tableau?.tontine?.devise ?: "CAD"
    val largeur = Modifier.widthIn(max = 640.dp).fillMaxWidth()

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (tableau == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (etat.chargement) CircularProgressIndicator() else AfficherMessage(etat.message)
            }
            return@Box
        }
        val estOrganisateur = tableau.monRole == "organisateur"
        // Ma cotisation a payer dans ce tour (bouton "J'ai paye" en bas)
        val maCotisation = tableau.cotisations.firstOrNull { it.estAMoi && (it.statut == "en_attente" || it.statut == "en_retard") }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 20.dp, end = 20.dp, bottom = if (maCotisation != null) 96.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { Box(largeur) { BarreHaut(tableau.tontine.nom, onRetour, onRafraichir) } }
            item { Box(largeur) { Apparition(0) { CarteTourHero(tableau) } } }

            // Raccourcis vers les autres ecrans de la tontine
            item {
                LazyRow(largeur, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    item { Raccourci(Icons.AutoMirrored.Filled.Chat, stringResource(R.string.discussion), onTchat) }
                    item { Raccourci(Icons.Filled.Groups, stringResource(R.string.membres), onMembres) }
                    item { Raccourci(Icons.Filled.CalendarMonth, stringResource(R.string.onglet_calendrier), onHistorique) }
                    if (estOrganisateur) {
                        item { Raccourci(Icons.Filled.PersonAdd, stringResource(R.string.inviter), onInviter) }
                        item { Raccourci(Icons.Filled.Casino, stringResource(R.string.tirage_au_sort_court), onTirage) }
                    }
                }
            }
            item { Box(largeur) { AfficherMessage(etat.message) } }

            if (tableau.tourEnCours != null) {
                item {
                    Box(largeur) { Text(stringResource(R.string.cotisations_du_tour), style = MaterialTheme.typography.titleLarge) }
                }
                item {
                    CarteBlanche(largeur) {
                        tableau.cotisations.forEachIndexed { index, cotisation ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            LigneCotisation(
                                cotisation, devise, estOrganisateur, etat.actionEnCours,
                                onConfirmer = onConfirmer,
                                onRecu = onRecu
                            )
                        }
                    }
                }
                if (estOrganisateur) {
                    item {
                        val toutConfirme = tableau.cotisations.all { it.statut == "confirmee" }
                        Column(largeur, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = onCloturer,
                                enabled = toutConfirme && !etat.actionEnCours,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) { Text(stringResource(R.string.bouton_cloturer)) }
                            if (!toutConfirme) {
                                Text(
                                    stringResource(R.string.cloture_impossible),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                item { Box(largeur) { Text(stringResource(R.string.tontine_terminee), style = MaterialTheme.typography.titleLarge) } }
            }
        }

        // Bouton "J'ai paye" fixe en bas (maquette)
        if (maCotisation != null) {
            Button(
                onClick = { onSignaler(maCotisation.id) },
                enabled = !etat.actionEnCours,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.align(Alignment.BottomCenter).padding(20.dp).widthIn(max = 640.dp).fillMaxWidth().height(56.dp)
            ) { Text(stringResource(R.string.bouton_jai_paye), style = MaterialTheme.typography.labelLarge) }
        }
    }

    // Ecran de celebration apres une confirmation de paiement
    etat.celebration?.let { cotisation ->
        CelebrationPaiement(
            nom = cotisation.nom,
            montant = formaterMontant(cotisation.montantCents, devise),
            tour = tableau?.tourEnCours?.numero ?: 0,
            onFermer = onFermerCelebration,
            onVoirRecu = {
                onFermerCelebration()
                onRecu(cotisation.id)
            }
        )
    }
}

/** Carte sombre du tour : beneficiaire, ronde 3D des membres, progression. */
@Composable
private fun CarteTourHero(tableau: TableauDeBord) {
    val devise = tableau.tontine.devise
    val tour = tableau.tourEnCours
    val payees = tableau.cotisations.count { it.statut == "confirmee" }
    val total = tableau.cotisations.size

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.background(DegradeNuit).padding(22.dp)) {
            if (tour == null) {
                Text(stringResource(R.string.tontine_terminee), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                RondeOrbitale(participants = emptyList(), hauteur = 170.dp)
            } else {
                Text(
                    stringResource(R.string.limite_le, tour.numero, formaterDate(tour.dateLimite)),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.7f)
                )
                Text(
                    stringResource(R.string.recoit, tour.beneficiaireNom, formaterMontant(tableau.potCents, devise)),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                RondeOrbitale(
                    participants = tableau.cotisations.map { it.nom },
                    beneficiaire = tour.beneficiaireNom,
                    hauteur = 210.dp,
                    idsParNom = tableau.cotisations.associate { it.nom to it.utilisateurId }
                )
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.paye_sur), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                        Text("$payees / $total", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.chaque_main), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                        MontantUneLigne(formaterMontant(tableau.tontine.montantCents, devise))
                    }
                }
                LinearProgressIndicator(
                    progress = { if (total > 0) payees.toFloat() / total else 0f },
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = Or,
                    trackColor = Color.White.copy(alpha = 0.15f)
                )
            }
        }
    }
}

/** Une cotisation : avatar, membre, statut, montant ; Confirmer (organisatrice) ou Recu. */
@Composable
fun LigneCotisation(
    cotisation: Cotisation,
    devise: String,
    estOrganisateur: Boolean,
    occupe: Boolean,
    onConfirmer: (Int) -> Unit,
    onRecu: (Int) -> Unit
) {
    val peutConfirmer = estOrganisateur && cotisation.statut != "confirmee"
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = cotisation.statut == "confirmee") { onRecu(cotisation.id) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(cotisation.nom, taille = 42.dp, contour = MaterialTheme.colorScheme.primaryContainer, utilisateurId = cotisation.utilisateurId)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.cotisation_ligne, cotisation.nom, cotisation.mainNumero), style = MaterialTheme.typography.titleSmall)
            PastilleStatut(cotisation.statut)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(formaterMontant(cotisation.montantCents, devise), style = MaterialTheme.typography.titleSmall)
            if (peutConfirmer) {
                Surface(
                    onClick = { onConfirmer(cotisation.id) },
                    enabled = !occupe,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        stringResource(R.string.bouton_confirmer),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

/** Statut d'une cotisation, traduit et en couleur. */
@Composable
fun PastilleStatut(statut: String) {
    val (texte, couleur) = when (statut) {
        "confirmee" -> R.string.statut_confirmee to Succes
        "signalee" -> R.string.statut_signalee to OrFonce
        "en_retard" -> R.string.statut_en_retard to Alerte
        "en_attente" -> R.string.statut_en_attente to MaterialTheme.colorScheme.onSurfaceVariant
        else -> R.string.statut_inconnu to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Pastille(stringResource(texte), couleur)
}
