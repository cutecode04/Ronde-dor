@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.bernadine.rondedor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bernadine.rondedor.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Devises proposees (code ISO a 3 lettres). */
private val DEVISES = listOf("CAD", "USD", "EUR", "XAF", "XOF")

/** Nombre maximal de mains par membre propose dans le formulaire. */
private const val MAINS_MAX_PERMIS = 5

/** Date du jour au format AAAA-MM-JJ. */
fun aujourdhui(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

/** Convertit la date choisie dans le calendrier (millisecondes UTC) en AAAA-MM-JJ. */
fun formaterDateIso(millis: Long): String {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(Date(millis))
}

/*
 * Ecran de creation d'une tontine.
 * Elements graphiques choisis selon la saisie (critere 3.1) :
 * champs texte, puces de choix (devise, unite), boutons radio (ordre),
 * compteurs (mains) et calendrier (date de debut).
 */
@Composable
fun CreationTontineEcran(
    etat: CreationEtat,
    onRetour: () -> Unit,
    onAjouterMembre: (String) -> Unit,
    onRetirerMembre: (Int) -> Unit,
    onChangerMains: (Int, Int) -> Unit,
    onMainsMaxChange: (Int) -> Unit,
    onCreer: (FormulaireTontine) -> Unit
) {
    var nom by rememberSaveable { mutableStateOf("") }
    var montant by rememberSaveable { mutableStateOf("") }
    var devise by rememberSaveable { mutableStateOf("CAD") }
    var frequence by rememberSaveable { mutableStateOf("1") }
    var unite by rememberSaveable { mutableStateOf("semaines") }
    var dateDebut by rememberSaveable { mutableStateOf(aujourdhui()) }
    var mode by rememberSaveable { mutableStateOf("fixe") }
    var mainsMax by rememberSaveable { mutableIntStateOf(1) }
    var courriel by rememberSaveable { mutableStateOf("") }
    var afficherCalendrier by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nouvelle_tontine)) },
                navigationIcon = {
                    IconButton(onClick = onRetour) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.retour))
                    }
                }
            )
        }
    ) { marges ->
        Box(
            modifier = Modifier.fillMaxSize().padding(marges).verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // --- Informations de la tontine ---
                OutlinedTextField(
                    value = nom,
                    onValueChange = { nom = it },
                    label = { Text(stringResource(R.string.nom_tontine)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = montant,
                    onValueChange = { montant = it },
                    label = { Text(stringResource(R.string.montant_cotisation)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(stringResource(R.string.devise), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DEVISES.forEach { code ->
                        FilterChip(selected = devise == code, onClick = { devise = code }, label = { Text(code) })
                    }
                }

                Text(stringResource(R.string.frequence), style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = frequence,
                        onValueChange = { texte -> frequence = texte.filter { it.isDigit() } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(80.dp)
                    )
                    FilterChip(selected = unite == "jours", onClick = { unite = "jours" },
                        label = { Text(stringResource(R.string.jours)) })
                    FilterChip(selected = unite == "semaines", onClick = { unite = "semaines" },
                        label = { Text(stringResource(R.string.semaines)) })
                }

                OutlinedTextField(
                    value = dateDebut,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.date_debut)) },
                    trailingIcon = {
                        IconButton(onClick = { afficherCalendrier = true }) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = stringResource(R.string.choisir_date))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // --- Ordre des beneficiaires (regle 5) ---
                Text(stringResource(R.string.mode_ordre), style = MaterialTheme.typography.titleSmall)
                listOf(
                    "fixe" to R.string.mode_fixe,
                    "inscription" to R.string.mode_inscription,
                    "tirage" to R.string.mode_tirage
                ).forEach { (code, libelle) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = mode == code, onClick = { mode = code }, role = Role.RadioButton),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = mode == code, onClick = null)
                        Text(stringResource(libelle), modifier = Modifier.padding(start = 8.dp))
                    }
                }

                // --- Mains maximum par membre (regle 3) ---
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.mains_max, mainsMax), modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = { mainsMax -= 1; onMainsMaxChange(mainsMax) },
                        enabled = mainsMax > 1
                    ) { Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.moins)) }
                    IconButton(
                        onClick = { mainsMax += 1 },
                        enabled = mainsMax < MAINS_MAX_PERMIS
                    ) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.plus)) }
                }

                // --- Membres ---
                HorizontalDivider()
                Text(stringResource(R.string.membres), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.vous_inclus), style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = courriel,
                        onValueChange = { courriel = it },
                        label = { Text(stringResource(R.string.courriel_membre)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onAjouterMembre(courriel); courriel = "" },
                        enabled = !etat.rechercheEnCours && courriel.isNotBlank()
                    ) { Text(stringResource(R.string.ajouter)) }
                }

                etat.membres.forEach { membre ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(membre.nom, style = MaterialTheme.typography.bodyLarge)
                                Text(membre.courriel, style = MaterialTheme.typography.bodySmall)
                                Text(stringResource(R.string.mains_membre, membre.mains), style = MaterialTheme.typography.labelMedium)
                            }
                            IconButton(onClick = { onChangerMains(membre.id, membre.mains - 1) }, enabled = membre.mains > 1) {
                                Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.moins))
                            }
                            IconButton(onClick = { onChangerMains(membre.id, membre.mains + 1) }, enabled = membre.mains < mainsMax) {
                                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.plus))
                            }
                            IconButton(onClick = { onRetirerMembre(membre.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.retirer))
                            }
                        }
                    }
                }

                AfficherMessage(etat.message)
                BoutonAction(stringResource(R.string.bouton_creer), etat.enregistrement) {
                    onCreer(FormulaireTontine(nom, montant, devise, frequence, unite, dateDebut, mode, mainsMax))
                }
            }
        }
    }

    // Calendrier pour choisir la date de debut
    if (afficherCalendrier) {
        val etatCalendrier = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { afficherCalendrier = false },
            confirmButton = {
                TextButton(onClick = {
                    etatCalendrier.selectedDateMillis?.let { dateDebut = formaterDateIso(it) }
                    afficherCalendrier = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { afficherCalendrier = false }) { Text(stringResource(R.string.annuler)) }
            }
        ) {
            DatePicker(state = etatCalendrier)
        }
    }
}