@file:OptIn(ExperimentalMaterial3Api::class)

package com.bernadine.rondedor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.Cotisation
import com.bernadine.rondedor.data.TableauDeBord
import com.bernadine.rondedor.data.TontineResume

/* ================================================================
 * ECRAN "MES TONTINES"
 * La grille adaptative affiche 1 colonne sur un telephone et
 * plusieurs colonnes en paysage ou sur tablette (critere 3.3).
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
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.mes_tontines))
                        Text(stringResource(R.string.bonjour, nom), style = MaterialTheme.typography.bodySmall)
                    }
                },
                actions = {
                    IconButton(onClick = onRafraichir) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.rafraichir))
                    }
                    IconButton(onClick = onDeconnexion) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = stringResource(R.string.deconnexion))
                    }
                }
            )
        },
        // Bouton flottant pour creer une tontine
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreer,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.nouvelle_tontine)) }
            )
        }
    ) { marges ->
        Box(Modifier.fillMaxSize().padding(marges)) {
            when {
                etat.chargement && etat.tontines.isEmpty() ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center))

                etat.message != null && etat.tontines.isEmpty() ->
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AfficherMessage(etat.message)
                        Button(onClick = onRafraichir) { Text(stringResource(R.string.reessayer)) }
                    }

                etat.tontines.isEmpty() ->
                    Text(
                        stringResource(R.string.aucune_tontine),
                        modifier = Modifier.align(Alignment.Center).padding(24.dp)
                    )

                else ->
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 320.dp),
                        // Marge du bas plus grande : le bouton flottant ne cache pas la derniere carte
                        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(etat.tontines, key = { it.id }) { tontine ->
                            CarteTontine(tontine) { onOuvrir(tontine.id) }
                        }
                    }
            }
        }
    }
}

/** Carte d'une tontine : nom, role, pot, tour en cours et progression. */
@Composable
fun CarteTontine(tontine: TontineResume, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tontine.nom, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    stringResource(
                        if (tontine.role == "organisateur") R.string.role_organisateur else R.string.role_membre
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(stringResource(R.string.pot, formaterMontant(tontine.potCents, tontine.devise)))
            Text(
                if (tontine.tourEnCours != null)
                    stringResource(R.string.tour_x_sur_n, tontine.tourEnCours, tontine.nombreTours)
                else
                    stringResource(R.string.tontine_terminee),
                style = MaterialTheme.typography.bodyMedium
            )
            LinearProgressIndicator(
                progress = {
                    if (tontine.nombreTours > 0) tontine.toursClotures.toFloat() / tontine.nombreTours else 0f
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/* ================================================================
 * ECRAN "DETAIL D'UNE TONTINE" (tableau de bord)
 * ================================================================ */
@Composable
fun DetailTontineEcran(
    etat: DetailEtat,
    onRetour: () -> Unit,
    onRafraichir: () -> Unit,
    onSignaler: (Int) -> Unit,
    onConfirmer: (Int) -> Unit,
    onCloturer: () -> Unit
) {
    val tableau = etat.tableau
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tableau?.tontine?.nom ?: "") },
                navigationIcon = {
                    IconButton(onClick = onRetour) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.retour))
                    }
                },
                actions = {
                    IconButton(onClick = onRafraichir) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.rafraichir))
                    }
                }
            )
        }
    ) { marges ->
        // Premier chargement : roue ou message d'erreur
        if (tableau == null) {
            Box(Modifier.fillMaxSize().padding(marges), contentAlignment = Alignment.Center) {
                if (etat.chargement) CircularProgressIndicator() else AfficherMessage(etat.message)
            }
            return@Scaffold
        }

        val devise = tableau.tontine.devise
        val estOrganisateur = tableau.monRole == "organisateur"

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(marges),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { CarteTourEnCours(tableau) }
            item { AfficherMessage(etat.message) }

            if (tableau.tourEnCours != null) {
                item { Text(stringResource(R.string.cotisations), style = MaterialTheme.typography.titleMedium) }
                items(tableau.cotisations, key = { it.id }) { cotisation ->
                    LigneCotisation(cotisation, devise, estOrganisateur, etat.actionEnCours, onSignaler, onConfirmer)
                }
                // Seul l'organisateur peut cloturer, quand tout est confirme
                if (estOrganisateur) {
                    item {
                        val toutConfirme = tableau.cotisations.all { it.statut == "confirmee" }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Button(
                                onClick = onCloturer,
                                enabled = toutConfirme && !etat.actionEnCours,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(stringResource(R.string.bouton_cloturer)) }
                            if (!toutConfirme) {
                                Text(stringResource(R.string.cloture_impossible), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            item { Text(stringResource(R.string.historique), style = MaterialTheme.typography.titleMedium) }
            if (etat.historique.isEmpty()) {
                item { Text(stringResource(R.string.historique_vide)) }
            }
            items(etat.historique, key = { "tour-${it.numero}" }) { tour ->
                Text(
                    stringResource(
                        R.string.historique_ligne,
                        tour.numero,
                        tour.beneficiaireNom,
                        formaterMontant(tour.potVerseCents ?: 0, devise)
                    )
                )
            }
        }
    }
}

/** Carte du tour en cours : numero, pot, beneficiaire, date limite. */
@Composable
fun CarteTourEnCours(tableau: TableauDeBord) {
    val devise = tableau.tontine.devise
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val tour = tableau.tourEnCours
            if (tour == null) {
                Text(stringResource(R.string.tontine_terminee), style = MaterialTheme.typography.titleLarge)
            } else {
                Text(
                    stringResource(R.string.tour_x_sur_n, tour.numero, tableau.nombreTours),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    stringResource(R.string.pot, formaterMontant(tableau.potCents, devise)),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(stringResource(R.string.beneficiaire, tour.beneficiaireNom, tour.beneficiaireMain))
                Text(stringResource(R.string.date_limite, tour.dateLimite))
                Text(
                    stringResource(
                        R.string.total_confirme,
                        formaterMontant(tableau.totalConfirmeCents, devise),
                        formaterMontant(tableau.potCents, devise)
                    )
                )
            }
        }
    }
}

/** Une cotisation : membre, main, montant, statut et boutons d'action. */
@Composable
fun LigneCotisation(
    cotisation: Cotisation,
    devise: String,
    estOrganisateur: Boolean,
    occupe: Boolean,
    onSignaler: (Int) -> Unit,
    onConfirmer: (Int) -> Unit
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.cotisation_ligne, cotisation.nom, cotisation.mainNumero),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(formaterMontant(cotisation.montantCents, devise), style = MaterialTheme.typography.bodyMedium)
                PastilleStatut(cotisation.statut)
            }
            // Le membre signale SA propre cotisation
            if (cotisation.estAMoi && (cotisation.statut == "en_attente" || cotisation.statut == "en_retard")) {
                FilledTonalButton(onClick = { onSignaler(cotisation.id) }, enabled = !occupe) {
                    Text(stringResource(R.string.bouton_jai_paye))
                }
            }
            // L'organisateur confirme
            if (estOrganisateur && cotisation.statut != "confirmee") {
                Button(onClick = { onConfirmer(cotisation.id) }, enabled = !occupe) {
                    Text(stringResource(R.string.bouton_confirmer))
                }
            }
        }
    }
}

/** Statut d'une cotisation, traduit et en couleur. */
@Composable
fun PastilleStatut(statut: String) {
    val (texte, couleur) = when (statut) {
        "confirmee" -> R.string.statut_confirmee to Color(0xFF2E7D32)
        "signalee" -> R.string.statut_signalee to Color(0xFF1565C0)
        "en_retard" -> R.string.statut_en_retard to MaterialTheme.colorScheme.error
        "en_attente" -> R.string.statut_en_attente to MaterialTheme.colorScheme.onSurfaceVariant
        else -> R.string.statut_inconnu to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(stringResource(texte), color = couleur, style = MaterialTheme.typography.labelLarge)
}