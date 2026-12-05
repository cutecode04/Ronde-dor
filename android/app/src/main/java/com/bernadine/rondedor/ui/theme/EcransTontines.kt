@file:OptIn(ExperimentalMaterial3Api::class)

package com.bernadine.rondedor.ui

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.Cotisation
import com.bernadine.rondedor.data.TableauDeBord
import com.bernadine.rondedor.data.TontineResume
import com.bernadine.rondedor.data.TourHistorique
import com.bernadine.rondedor.ui.theme.Alerte
import com.bernadine.rondedor.ui.theme.BrunOr
import com.bernadine.rondedor.ui.theme.Or
import com.bernadine.rondedor.ui.theme.OrFonce
import com.bernadine.rondedor.ui.theme.Succes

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
    onDeconnexion: () -> Unit,
    onCreer: () -> Unit
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { marges ->
        Box(Modifier.fillMaxSize().padding(marges)) {
            if (etat.chargement && etat.tontines.isEmpty()) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
                return@Box
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 330.dp),
                contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EnTeteAccueil(nom, onRafraichir, onDeconnexion)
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
                        PremiereVisite(onCreer)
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
                                Text(
                                    stringResource(R.string.mes_tontines),
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.weight(1f)
                                )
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
    }
}

/** En-tete : avatar, "Bonjour" + nom, actions. */
@Composable
private fun EnTeteAccueil(nom: String, onRafraichir: () -> Unit, onDeconnexion: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(nom.ifBlank { "?" }, taille = 46.dp, contour = MaterialTheme.colorScheme.primaryContainer)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.bonjour_court),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(nom, style = MaterialTheme.typography.titleMedium)
        }
        IconButton(onClick = onRafraichir) {
            Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.rafraichir))
        }
        IconButton(onClick = onDeconnexion) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = stringResource(R.string.deconnexion))
        }
    }
}

/** Grande carte violette de la tontine en cours, avec la ronde 3D. */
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
            Text(tontine.nom, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            RondeOrbitale(participants = emptyList(), hauteur = 190.dp)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.pot_du_tour),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                    Text(
                        formaterMontant(tontine.potCents, tontine.devise),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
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

/** Carte d'une tontine de la liste. */
@Composable
fun CarteTontine(tontine: TontineResume, onClick: () -> Unit) {
    val unite = stringResource(if (tontine.frequenceUnite == "jours") R.string.jours else R.string.semaines)
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    PieceOr(taille = 30.dp, tourner = false)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        tontine.nom,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        stringResource(R.string.resume_rythme, tontine.frequenceValeur, unite),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(formaterMontant(tontine.montantCents, tontine.devise), style = MaterialTheme.typography.titleMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pastille(
                    stringResource(if (tontine.role == "organisateur") R.string.role_organisateur else R.string.role_membre),
                    MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (tontine.tourEnCours != null)
                        stringResource(R.string.tour_x_sur_n, tontine.tourEnCours, tontine.nombreTours)
                    else
                        stringResource(R.string.tontine_terminee),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LinearProgressIndicator(
                progress = { if (tontine.nombreTours > 0) tontine.toursClotures.toFloat() / tontine.nombreTours else 0f },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer
            )
        }
    }
}

/** Etat vide : premiere visite. */
@Composable
private fun PremiereVisite(onCreer: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier.size(230.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            RondeOrbitale(participants = emptyList(), hauteur = 210.dp)
        }
        Text(
            stringResource(R.string.premiere_ronde_titre),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Text(
            stringResource(R.string.premiere_ronde_texte),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onCreer, shape = RoundedCornerShape(16.dp), modifier = Modifier.height(52.dp)) {
            Text(stringResource(R.string.creer_une_tontine))
        }
    }
}

/* ================================================================
 * ECRAN "DETAIL D'UNE TONTINE" (tableau de bord)
 * ================================================================ */

/** Barre du haut : bouton retour, actualiser, grand titre. */
@Composable
fun BarreHaut(
    titre: String,
    onRetour: () -> Unit,
    onRafraichir: (() -> Unit)? = null,
    sousTitre: String? = null
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BoutonRond(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.retour), onRetour)
            Spacer(Modifier.weight(1f))
            if (onRafraichir != null) {
                BoutonRond(Icons.Filled.Refresh, stringResource(R.string.rafraichir), onRafraichir)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(titre, style = MaterialTheme.typography.headlineMedium)
        if (sousTitre != null) {
            Text(
                sousTitre,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
    onFermerCelebration: () -> Unit
) {
    val tableau = etat.tableau
    val devise = tableau?.tontine?.devise ?: "CAD"
    val largeur = Modifier.widthIn(max = 640.dp).fillMaxWidth()

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { marges ->
        if (tableau == null) {
            Box(Modifier.fillMaxSize().padding(marges), contentAlignment = Alignment.Center) {
                if (etat.chargement) CircularProgressIndicator() else AfficherMessage(etat.message)
            }
            return@Scaffold
        }
        val estOrganisateur = tableau.monRole == "organisateur"

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(marges),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { Box(largeur) { BarreHaut(tableau.tontine.nom, onRetour, onRafraichir) } }
            item { Box(largeur) { Apparition(0) { CarteTourHero(tableau) } } }
            item { Box(largeur) { AfficherMessage(etat.message) } }

            if (tableau.tourEnCours != null) {
                item {
                    Box(largeur) {
                        Text(stringResource(R.string.cotisations_du_tour), style = MaterialTheme.typography.titleLarge)
                    }
                }
                itemsIndexed(tableau.cotisations, key = { _, c -> c.id }) { index, cotisation ->
                    Box(largeur) {
                        Apparition(index + 1) {
                            LigneCotisation(cotisation, devise, estOrganisateur, etat.actionEnCours, onSignaler, onConfirmer)
                        }
                    }
                }
                if (estOrganisateur) {
                    item {
                        val toutConfirme = tableau.cotisations.all { it.statut == "confirmee" }
                        Column(largeur, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = onCloturer,
                                enabled = toutConfirme && !etat.actionEnCours,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(54.dp)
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
            }

            item { Box(largeur) { Text(stringResource(R.string.historique), style = MaterialTheme.typography.titleLarge) } }
            if (etat.historique.isEmpty()) {
                item {
                    Box(largeur) {
                        Text(
                            stringResource(R.string.historique_vide),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(etat.historique, key = { "tour-${it.numero}" }) { tour ->
                Box(largeur) { LigneHistorique(tour, devise) }
            }
        }
    }

    // Ecran de celebration apres une confirmation de paiement
    etat.celebration?.let { cotisation ->
        CelebrationPaiement(
            nom = cotisation.nom,
            montant = formaterMontant(cotisation.montantCents, devise),
            onFermer = onFermerCelebration
        )
    }
}

/** Carte violette du tour : beneficiaire, ronde 3D des membres, progression. */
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
                    stringResource(R.string.limite_le, tour.numero, tour.dateLimite),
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
                    hauteur = 210.dp
                )
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.paye_sur), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                        Text("$payees / $total", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.chaque_main), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                        Text(
                            formaterMontant(tableau.tontine.montantCents, devise),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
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

/** Une cotisation : avatar, membre, statut, montant et boutons. */
@Composable
fun LigneCotisation(
    cotisation: Cotisation,
    devise: String,
    estOrganisateur: Boolean,
    occupe: Boolean,
    onSignaler: (Int) -> Unit,
    onConfirmer: (Int) -> Unit
) {
    val peutSignaler = cotisation.estAMoi && (cotisation.statut == "en_attente" || cotisation.statut == "en_retard")
    val peutConfirmer = estOrganisateur && cotisation.statut != "confirmee"

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(cotisation.nom, taille = 42.dp, contour = MaterialTheme.colorScheme.primaryContainer)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.cotisation_ligne, cotisation.nom, cotisation.mainNumero),
                        style = MaterialTheme.typography.titleSmall
                    )
                    PastilleStatut(cotisation.statut)
                }
                Text(formaterMontant(cotisation.montantCents, devise), style = MaterialTheme.typography.titleMedium)
            }
            if (peutSignaler || peutConfirmer) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Le membre signale SA propre cotisation
                    if (peutSignaler) {
                        Button(
                            onClick = { onSignaler(cotisation.id) },
                            enabled = !occupe,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.bouton_jai_paye)) }
                    }
                    // L'organisateur confirme
                    if (peutConfirmer) {
                        OutlinedButton(
                            onClick = { onConfirmer(cotisation.id) },
                            enabled = !occupe,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.bouton_confirmer)) }
                    }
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

/** Un tour cloture, presente comme une etape de frise. */
@Composable
private fun LigneHistorique(tour: TourHistorique, devise: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(Succes))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.tour_numero, tour.numero), style = MaterialTheme.typography.titleSmall)
                Text(
                    tour.beneficiaireNom,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Pastille(stringResource(R.string.cloture), Succes)
                Text(formaterMontant(tour.potVerseCents ?: 0, devise), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}