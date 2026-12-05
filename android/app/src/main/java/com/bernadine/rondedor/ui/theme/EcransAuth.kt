package com.bernadine.rondedor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.bernadine.rondedor.R

/*
 * Ecrans de connexion et d'inscription.
 * Tous les textes viennent de strings.xml (francais / anglais).
 */

/**
 * Conteneur commun : contenu centre, largeur limitee sur les grands
 * ecrans et defilement vertical (utile en paysage) - critere 3.3.
 */
@Composable
fun FormulaireCentre(contenu: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = contenu
        )
    }
}

/** En-tete : nom de l'application et slogan. */
@Composable
fun EnTeteApplication() {
    Spacer(Modifier.height(24.dp))
    Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.primary
    )
    Text(
        text = stringResource(R.string.slogan),
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(16.dp))
}

/** Champ de mot de passe avec bouton pour afficher ou masquer le texte. */
@Composable
fun ChampMotDePasse(valeur: String, onChange: (String) -> Unit, libelle: String) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = valeur,
        onValueChange = onChange,
        label = { Text(libelle) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = stringResource(
                        if (visible) R.string.masquer_mot_de_passe else R.string.afficher_mot_de_passe
                    )
                )
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}

/** Affiche le message d'erreur de l'etat, s'il y en a un. */
@Composable
fun MessageErreur(etat: AuthEtat) {
    val message = etat.erreurRes?.let { stringResource(it) } ?: etat.erreurTexte
    if (message != null) {
        Text(text = message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Bouton principal qui affiche une roue de chargement pendant l'appel reseau. */
@Composable
fun BoutonAction(texte: String, chargement: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !chargement, modifier = Modifier.fillMaxWidth()) {
        if (chargement) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Text(texte)
        }
    }
}

@Composable
fun ConnexionEcran(
    etat: AuthEtat,
    onConnexion: (String, String) -> Unit,
    onAllerInscription: () -> Unit
) {
    // rememberSaveable : le courriel survit a la rotation.
    // Le mot de passe utilise remember : il n'est pas sauvegarde (securite).
    var courriel by rememberSaveable { mutableStateOf("") }
    var motDePasse by remember { mutableStateOf("") }

    FormulaireCentre {
        EnTeteApplication()
        Text(stringResource(R.string.connexion_titre), style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(
            value = courriel,
            onValueChange = { courriel = it },
            label = { Text(stringResource(R.string.courriel)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )
        ChampMotDePasse(motDePasse, { motDePasse = it }, stringResource(R.string.mot_de_passe))

        MessageErreur(etat)
        BoutonAction(stringResource(R.string.bouton_connexion), etat.chargement) {
            onConnexion(courriel, motDePasse)
        }
        TextButton(onClick = onAllerInscription) {
            Text(stringResource(R.string.lien_inscription))
        }
    }
}

@Composable
fun InscriptionEcran(
    etat: AuthEtat,
    onInscription: (String, String, String, String) -> Unit,
    onAllerConnexion: () -> Unit
) {
    var nom by rememberSaveable { mutableStateOf("") }
    var courriel by rememberSaveable { mutableStateOf("") }
    var motDePasse by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }

    FormulaireCentre {
        EnTeteApplication()
        Text(stringResource(R.string.inscription_titre), style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(
            value = nom,
            onValueChange = { nom = it },
            label = { Text(stringResource(R.string.nom)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = courriel,
            onValueChange = { courriel = it },
            label = { Text(stringResource(R.string.courriel)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )
        ChampMotDePasse(motDePasse, { motDePasse = it }, stringResource(R.string.mot_de_passe))
        ChampMotDePasse(confirmation, { confirmation = it }, stringResource(R.string.confirmer_mot_de_passe))

        MessageErreur(etat)
        BoutonAction(stringResource(R.string.bouton_inscription), etat.chargement) {
            onInscription(nom, courriel, motDePasse, confirmation)
        }
        TextButton(onClick = onAllerConnexion) {
            Text(stringResource(R.string.lien_connexion))
        }
    }
}