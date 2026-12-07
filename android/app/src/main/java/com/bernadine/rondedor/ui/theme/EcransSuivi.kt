@file:OptIn(ExperimentalMaterial3Api::class)

package com.bernadine.rondedor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bernadine.rondedor.data.moyenParCode
import com.bernadine.rondedor.data.PaiementTontine
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.lazy.LazyRow
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.TourInfo
import com.bernadine.rondedor.ui.theme.Or
import com.bernadine.rondedor.ui.theme.Succes
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/* ================================================================
 * ECRANS DE SUIVI : Calendrier, Paiements, Historique
 * ================================================================ */

/** Largeur maximale du contenu (lisible sur tablette et en paysage, critere 3.3). */
private val Largeur = Modifier.widthIn(max = 640.dp).fillMaxWidth()

/** Chargement ou message d'erreur avec bouton Reessayer. */
@Composable
private fun EtatChargement(chargement: Boolean, message: MessageUi?, onReessayer: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (chargement) {
            CircularProgressIndicator()
        } else if (message != null) {
            AfficherMessage(message)
            Button(onClick = onReessayer) { Text(stringResource(R.string.reessayer)) }
        }
    }
}

/** Texte gris centre (liste vide). */
@Composable
private fun TexteVide(texte: String) {
    Text(
        texte,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(24.dp)
    )
}

/* ================================================================
 * SELECTEUR DE TONTINE (onglets Calendrier et Paiements)
 * ================================================================ */
@Composable
private fun ChoixTontine(etat: SuiviEtat, onChoisir: (Int) -> Unit) {
    if (etat.tontines.size < 2) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(etat.tontines, key = { it.id }) { t ->
            FilterChip(
                selected = t.id == etat.tontineId,
                onClick = { onChoisir(t.id) },
                label = { Text(t.nom, maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

/* ================================================================
 * CALENDRIER DES TOURS (maquette) : bandeau photo et frise des tours
 * ================================================================ */
@Composable
fun CalendrierEcran(etat: SuiviEtat, onRafraichir: () -> Unit, onChoisir: (Int) -> Unit, onOuvrir: (Int) -> Unit) {
    val tontine = etat.tontine
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = MargesOnglet,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Box(Largeur) {
                TitreOnglet(stringResource(R.string.calendrier_des_tours), tontine?.let { "${it.nom} · ${texteRythme(it.frequenceValeur, it.frequenceUnite)}" })
            }
        }
        item { Box(Largeur) { ChoixTontine(etat, onChoisir) } }
        item {
            Box(Largeur) {
                BandeauPhoto(
                    R.drawable.photo_billets,
                    stringResource(R.string.bandeau_calendrier_titre),
                    tontine?.let { stringResource(R.string.tours_sur, it.toursClotures, it.nombreTours) } ?: ""
                )
            }
        }
        when {
            etat.tontines.isEmpty() && !etat.chargement && etat.message == null ->
                item { Box(Largeur) { TexteVide(stringResource(R.string.aucune_tontine_suivi)) } }
            etat.tours.isEmpty() ->
                item { Box(Largeur) { EtatChargement(etat.chargement, etat.message, onRafraichir) } }
            else -> {
                items(etat.tours, key = { it.numero }) { tour ->
                    Box(Largeur.clickable { tontine?.let { onOuvrir(it.id) } }) {
                        EtapeFrise(tour, tontine?.potCents ?: 0, tontine?.devise ?: "CAD", dernier = tour.numero == etat.tours.last().numero)
                    }
                }
            }
        }
    }
}

/* ================================================================
 * PAIEMENTS (maquette) : bandeau photo, chiffres et membres
 * ================================================================ */
@Composable
fun PaiementsEcran(
    etat: SuiviEtat,
    onRafraichir: () -> Unit,
    onChoisir: (Int) -> Unit,
    onSignaler: (Int) -> Unit,
    onRecu: (Int) -> Unit
) {
    val tontine = etat.tontine
    val devise = tontine?.devise ?: "CAD"
    // Paiements du tour en cours
    val duTour = etat.paiements.filter { it.tourNumero == tontine?.tourEnCours }
    val recu = duTour.filter { it.statut == "confirmee" }.sumOf { it.montantCents }
    val aConfirmer = duTour.count { it.statut == "signalee" }
    val enRetard = duTour.count { it.statut == "en_retard" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = MargesOnglet,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Box(Largeur) {
                TitreOnglet(
                    stringResource(R.string.onglet_paiements),
                    tontine?.tourEnCours?.let { stringResource(R.string.tour_x_sur_n, it, tontine.nombreTours) }
                )
            }
        }
        item { Box(Largeur) { ChoixTontine(etat, onChoisir) } }
        item {
            Box(Largeur) {
                BandeauPhoto(
                    R.drawable.photo_paiements,
                    stringResource(R.string.bandeau_paiements_titre),
                    tontine?.let {
                        formaterMontant(it.potCents, devise) +
                            (if (it.potConvertiCents != null && it.deviseUtilisateur != null) " (≈ " + formaterMontant(it.potConvertiCents, it.deviseUtilisateur) + ")" else "") +
                            " · " + stringResource(R.string.pot_du_tour)
                    } ?: ""
                )
            }
        }
        if (tontine != null) {
            item {
                Row(Largeur, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CaseChiffre(formaterMontant(recu, devise), stringResource(R.string.stat_recu), Modifier.weight(1f))
                    CaseChiffre(aConfirmer.toString(), stringResource(R.string.stat_a_confirmer), Modifier.weight(1f))
                    CaseChiffre(enRetard.toString(), stringResource(R.string.stat_en_retard), Modifier.weight(1f))
                }
            }
        }
        when {
            etat.tontines.isEmpty() && !etat.chargement && etat.message == null ->
                item { Box(Largeur) { TexteVide(stringResource(R.string.aucune_tontine_suivi)) } }
            duTour.isEmpty() ->
                item { Box(Largeur) { EtatChargement(etat.chargement, etat.message, onRafraichir) } }
            else -> {
                item { Box(Largeur) { Text(stringResource(R.string.membres), style = MaterialTheme.typography.titleLarge) } }
                item {
                    CarteBlanche(Largeur) {
                        duTour.forEachIndexed { index, p ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            LignePaiement(p, devise, onSignaler, onRecu)
                        }
                    }
                }
            }
        }
    }
}

/** Un membre : avatar, nom, mode de paiement, statut ; "Payer" si c'est moi. */
@Composable
private fun LignePaiement(p: PaiementTontine, devise: String, onSignaler: (Int) -> Unit, onRecu: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = p.statut == "confirmee") { onRecu(p.id) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(p.nom, taille = 40.dp, contour = MaterialTheme.colorScheme.primaryContainer, utilisateurId = p.utilisateurId)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(p.nom, style = MaterialTheme.typography.titleSmall)
            Text(
                listOfNotNull(nomModePaiement(p.modePaiement), formaterMontant(p.montantCents, devise)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (p.estAMoi && (p.statut == "en_attente" || p.statut == "en_retard")) {
            Button(onClick = { onSignaler(p.id) }, shape = RoundedCornerShape(12.dp)) { Text(stringResource(R.string.bouton_jai_paye)) }
        } else {
            PastilleStatut(p.statut)
        }
    }
}

/** Nom affichable d'un mode de paiement (Interac, Wave, Especes...). */
@Composable
fun nomModePaiement(code: String?): String? = when (code) {
    null, "" -> null
    "especes" -> stringResource(R.string.especes)
    "virement" -> stringResource(R.string.virement)
    else -> moyenParCode(code)?.nom ?: code
}

/* ================================================================
 * HISTORIQUE : frise de tous les tours d'une tontine
 * ================================================================ */
@Composable
fun HistoriqueEcran(etat: HistoriqueEtat, onRetour: () -> Unit, onRafraichir: () -> Unit) {
    val tableau = etat.tableau
    val devise = tableau?.tontine?.devise ?: "CAD"
    val clotures = etat.tours.count { it.statut == "cloture" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Box(Largeur) {
                BarreHaut(stringResource(R.string.historique), onRetour, onRafraichir, sousTitre = tableau?.tontine?.nom)
            }
        }
        if (tableau != null) {
            item {
                Row(Largeur, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CaseChiffre("$clotures / ${etat.tours.size}", stringResource(R.string.tours_clotures), Modifier.weight(1f))
                    CaseChiffre(formaterMontant(tableau.potCents, devise), stringResource(R.string.pot_par_tour), Modifier.weight(1f))
                }
            }
        }
        if (etat.tours.isEmpty()) {
            item { Box(Largeur) { EtatChargement(etat.chargement, etat.message, onRafraichir) } }
        }
        items(etat.tours, key = { it.numero }) { tour ->
            Box(Largeur) {
                EtapeFrise(tour, tableau?.potCents ?: 0, devise, dernier = tour.numero == etat.tours.last().numero)
            }
        }
    }
}

@Composable
fun CaseChiffre(valeur: String, libelle: String, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp, modifier = modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(valeur, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(libelle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Une etape de la frise : point + trait a gauche, carte a droite. */
@Composable
private fun EtapeFrise(tour: TourInfo, potCents: Long, devise: String, dernier: Boolean) {
    val enCours = tour.statut == "en_cours"
    val cloture = tour.statut == "cloture"
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(26.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            enCours -> MaterialTheme.colorScheme.primary
                            cloture -> Succes
                            else -> MaterialTheme.colorScheme.surface
                        }
                    )
                    .border(2.dp, if (enCours || cloture) Color.Transparent else MaterialTheme.colorScheme.outline, CircleShape)
            )
            if (!dernier) {
                Box(Modifier.width(2.dp).weight(1f).background(MaterialTheme.colorScheme.outlineVariant))
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).padding(bottom = if (dernier) 0.dp else 4.dp)) {
            if (enCours) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(DegradeNuit).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.tour_numero, tour.numero), style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.weight(1f))
                        Pastille(stringResource(R.string.statut_tour_en_cours), Or)
                    }
                    Text(
                        stringResource(R.string.recoit_le, tour.beneficiaireNom, formaterMontant(potCents, devise), formaterDate(tour.dateLimite)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    LinearProgressIndicator(
                        progress = { if (tour.cotisations > 0) tour.confirmees.toFloat() / tour.cotisations else 0f },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = Or,
                        trackColor = Color.White.copy(alpha = 0.15f)
                    )
                    Text(
                        stringResource(R.string.confirmees_sur, tour.confirmees, tour.cotisations),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
            } else {
                Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.tour_numero, tour.numero), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (cloture) Pastille(stringResource(R.string.cloture), Succes)
                            else Pastille(stringResource(R.string.statut_tour_a_venir), MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            if (cloture && tour.dateCloture != null)
                                stringResource(R.string.a_recu_le, tour.beneficiaireNom, formaterMontant(potCents, devise), formaterDate(tour.dateCloture))
                            else
                                stringResource(R.string.recoit_le, tour.beneficiaireNom, formaterMontant(potCents, devise), formaterDate(tour.dateLimite)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
