@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.bernadine.rondedor.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bernadine.rondedor.data.paysParCode
import com.bernadine.rondedor.data.LISTE_PAYS
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.border
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.nomDevise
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

/** Convertit la date du calendrier (millisecondes UTC) en AAAA-MM-JJ. */
fun formaterDateIso(millis: Long): String {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(Date(millis))
}

/*
 * Ecran de creation d'une tontine (design Ronde d'Or).
 * Elements graphiques choisis selon la saisie (critere 3.1) :
 * champs avec icones, puces de choix (devise, unite), boutons radio
 * (ordre), compteurs (mains) et calendrier (date de debut).
 */
@Composable
fun CreationTontineEcran(
    etat: CreationEtat,
    onRetour: () -> Unit,
    onAjouterMembre: (String) -> Unit,
    onRetirerMembre: (Int) -> Unit,
    onChangerMains: (Int, Int) -> Unit,
    onMainsMaxChange: (Int) -> Unit,
    onCreer: (FormulaireTontine) -> Unit,
    deviseParDefaut: String = "CAD",
    paysParDefaut: String? = null
) {
    var nom by rememberSaveable { mutableStateOf("") }
    var montant by rememberSaveable { mutableStateOf("") }
    var devise by rememberSaveable { mutableStateOf(deviseParDefaut) }
    var choisirDevise by remember { mutableStateOf(false) }
    var menuDevise by remember { mutableStateOf(false) }
    var codePays by rememberSaveable { mutableStateOf(paysParCode(paysParDefaut).code) }
    val contexte = LocalContext.current
    var frequence by rememberSaveable { mutableStateOf("1") }
    var unite by rememberSaveable { mutableStateOf("semaines") }
    var dateDebut by rememberSaveable { mutableStateOf(aujourdhui()) }
    var mode by rememberSaveable { mutableStateOf("fixe") }
    var mainsMax by rememberSaveable { mutableIntStateOf(1) }
    var courriel by rememberSaveable { mutableStateOf("") }
    var afficherCalendrier by remember { mutableStateOf(false) }

    if (choisirDevise) {
        // Choisir le pays : la devise suit le pays
        SelecteurPays(codePays, onChoisir = { codePays = it.code; devise = it.devise; choisirDevise = false }, onFermer = { choisirDevise = false })
    }

    val couleursPuce = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BarreHaut(
                titre = stringResource(R.string.nouvelle_tontine),
                onRetour = onRetour,
                sousTitre = stringResource(R.string.creation_sous)
            )

            // --- Informations ---
            SectionCarte(stringResource(R.string.section_informations)) {
                ChampRonde(nom, { nom = it }, stringResource(R.string.nom_tontine), Icons.Filled.Groups, exemple = "Famille Brazza")
            }

            // --- Pays et devise (maquette) ---
            SectionCarte(stringResource(R.string.pays_et_devise)) {
                val pays = paysParCode(codePays)
                Surface(
                    onClick = { choisirDevise = true },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CodePaysPastille(pays.code)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pays.nom(), style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${pays.indicatif} · ${stringResource(nomContinent(pays.continent))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }
                // Liste deroulante des devises (la devise suit le pays, mais peut changer)
                Box {
                    Surface(
                        onClick = { menuDevise = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(devise, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(nomDevise(devise), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Icon(Icons.Filled.ExpandMore, contentDescription = stringResource(R.string.devise))
                        }
                    }
                    DropdownMenu(expanded = menuDevise, onDismissRequest = { menuDevise = false }) {
                        LISTE_PAYS.map { it.devise }.distinct().sorted().forEach { code ->
                            DropdownMenuItem(
                                text = { Text("$code · ${nomDevise(code)}") },
                                onClick = { devise = code; menuDevise = false }
                            )
                        }
                    }
                }
            }

            // --- Cotisation (regle 1) : montant avec la devise a droite ---
            SectionCarte(stringResource(R.string.section_cotisation)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            value = montant,
                            onValueChange = { texte -> montant = texte.filter { it.isDigit() || it == ',' || it == '.' || it == ' ' } },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.headlineSmall.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            decorationBox = { champ ->
                                Box {
                                    if (montant.isEmpty()) {
                                        Text("0", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                    }
                                    champ()
                                }
                            }
                        )
                        Text(devise, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    stringResource(R.string.montant_cotisation),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // --- Rythme et date de debut ---
            SectionCarte(stringResource(R.string.section_rythme)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.tous_les), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    // Compteur - 2 +
                    val valeur = frequence.toIntOrNull() ?: 1
                    OutlinedIconButton(onClick = { frequence = (valeur - 1).coerceAtLeast(1).toString() }, enabled = valeur > 1, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.moins), modifier = Modifier.size(18.dp))
                    }
                    Text(valeur.toString(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 16.dp))
                    OutlinedIconButton(
                        onClick = { frequence = (valeur + 1).coerceAtMost(52).toString() },
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.plus), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
                // Jours / Semaines
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)).padding(4.dp)
                ) {
                    listOf("jours" to R.string.jours_maj, "semaines" to R.string.semaines_maj).forEach { (code, libelle) ->
                        val actif = unite == code
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (actif) MaterialTheme.colorScheme.surface else Color.Transparent)
                                .then(if (actif) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)) else Modifier)
                                .selectable(selected = actif, onClick = { unite = code }, role = Role.RadioButton)
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                stringResource(libelle),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (actif) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                // Date du premier tour
                Surface(
                    onClick = { afficherCalendrier = true },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(formaterDate(dateDebut), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.date_premier_tour), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.choisir_date))
                    }
                }
            }

            // --- Ordre des beneficiaires (regle 5) ---
            SectionCarte(stringResource(R.string.mode_ordre)) {
                listOf(
                    "fixe" to R.string.mode_fixe,
                    "inscription" to R.string.mode_inscription,
                    "tirage" to R.string.mode_tirage
                ).forEach { (code, libelle) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = mode == code, onClick = { mode = code }, role = Role.RadioButton)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = mode == code, onClick = null)
                        Text(stringResource(libelle), modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }

            // --- Membres et mains (regles 2 et 3) ---
            SectionCarte(stringResource(R.string.membres)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.mains_max, mainsMax), modifier = Modifier.weight(1f))
                    IconButton(onClick = { mainsMax -= 1; onMainsMaxChange(mainsMax) }, enabled = mainsMax > 1) {
                        Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.moins))
                    }
                    IconButton(onClick = { mainsMax += 1 }, enabled = mainsMax < MAINS_MAX_PERMIS) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.plus))
                    }
                }
                Text(
                    stringResource(R.string.vous_inclus),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = courriel,
                        onValueChange = { courriel = it },
                        label = { Text(stringResource(R.string.courriel_membre)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onAjouterMembre(courriel); courriel = "" },
                        enabled = !etat.rechercheEnCours && courriel.isNotBlank(),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(stringResource(R.string.ajouter)) }
                }

                Text(
                    stringResource(R.string.invitation_aide),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                etat.membres.forEach { membre ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(membre.nom, taille = 38.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(membre.nom, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (membre.invite) stringResource(R.string.mains_invite, membre.mains)
                                    else stringResource(R.string.mains_membre, membre.mains),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            // Pas encore de compte : envoyer l'invitation par courriel
                            if (membre.invite) {
                                IconButton(onClick = { envoyerInvitation(contexte, membre.courriel, nom) }) {
                                    Icon(
                                        Icons.Filled.Email,
                                        contentDescription = stringResource(R.string.envoyer_invitation),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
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
            }

            AfficherMessage(etat.message)
            BoutonAction(stringResource(R.string.bouton_creer), etat.enregistrement) {
                onCreer(FormulaireTontine(nom, montant, devise, frequence, unite, dateDebut, mode, mainsMax))
            }
            Spacer(Modifier.height(24.dp))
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

/**
 * Ouvre l'application de courriel avec l'invitation deja redigee
 * (Intent Android : fonction de la plateforme, critere 4.2).
 * S'il n'y a pas d'application de courriel, on propose le partage
 * (Messages, WhatsApp...).
 */
fun envoyerInvitation(contexte: Context, courriel: String, nomTontine: String) {
    val sujet = contexte.getString(R.string.invitation_sujet)
    val texte = contexte.getString(
        R.string.invitation_texte,
        nomTontine.ifBlank { contexte.getString(R.string.app_name) },
        courriel
    )
    val courrielIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(courriel))
        putExtra(Intent.EXTRA_SUBJECT, sujet)
        putExtra(Intent.EXTRA_TEXT, texte)
    }
    try {
        contexte.startActivity(courrielIntent)
    } catch (e: ActivityNotFoundException) {
        val partage = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(courriel))
            putExtra(Intent.EXTRA_SUBJECT, sujet)
            putExtra(Intent.EXTRA_TEXT, texte)
        }
        try {
            contexte.startActivity(Intent.createChooser(partage, contexte.getString(R.string.envoyer_invitation)))
        } catch (e2: ActivityNotFoundException) {
            Toast.makeText(contexte, R.string.aucune_app_courriel, Toast.LENGTH_LONG).show()
        }
    }
}
