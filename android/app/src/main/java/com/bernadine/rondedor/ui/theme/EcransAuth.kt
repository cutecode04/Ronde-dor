@file:OptIn(ExperimentalMaterial3Api::class)

package com.bernadine.rondedor.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.bernadine.rondedor.R

/*
 * Ecrans de connexion et d'inscription (design Ronde d'Or) :
 * en-tete en degrade avec la piece 3D, feuille arrondie,
 * selecteur Connexion / Inscription, champs avec icones.
 * Tous les textes viennent de strings.xml (francais / anglais).
 */

/** Affiche le message d'erreur de l'etat, s'il y en a un. */
@Composable
fun MessageErreur(etat: AuthEtat) {
    val message = etat.erreurRes?.let { stringResource(it) } ?: etat.erreurTexte
    if (message != null) {
        Text(text = message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Bouton principal rose, avec roue de chargement pendant l'appel reseau. */
@Composable
fun BoutonAction(texte: String, chargement: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !chargement,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(54.dp)
    ) {
        if (chargement) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Text(texte, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Champ de saisie arrondi avec une icone dans une pastille rose. */
@Composable
fun ChampRonde(
    valeur: String,
    onChange: (String) -> Unit,
    libelle: String,
    icone: ImageVector,
    modifier: Modifier = Modifier,
    typeClavier: KeyboardType = KeyboardType.Text,
    estMotDePasse: Boolean = false
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = valeur,
        onValueChange = onChange,
        label = { Text(libelle) },
        singleLine = true,
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
        },
        trailingIcon = if (estMotDePasse) {
            {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = stringResource(
                            if (visible) R.string.masquer_mot_de_passe else R.string.afficher_mot_de_passe
                        )
                    )
                }
            }
        } else null,
        visualTransformation = if (estMotDePasse && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (estMotDePasse) KeyboardType.Password else typeClavier,
            imeAction = ImeAction.Next
        ),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = modifier.fillMaxWidth()
    )
}

/** Selecteur Connexion / Inscription en forme de pilule. */
@Composable
private fun SelecteurOnglets(connexionActive: Boolean, onChanger: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp)
    ) {
        Onglet(stringResource(R.string.onglet_connexion), connexionActive, onChanger, Modifier.weight(1f))
        Onglet(stringResource(R.string.onglet_inscription), !connexionActive, onChanger, Modifier.weight(1f))
    }
}

@Composable
private fun Onglet(texte: String, actif: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val fond by animateColorAsState(
        if (actif) MaterialTheme.colorScheme.surface else Color.Transparent,
        label = "onglet"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(fond)
            .clickable(enabled = !actif, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            texte,
            style = MaterialTheme.typography.labelLarge,
            color = if (actif) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Mise en page commune : en-tete de marque + feuille arrondie. */
@Composable
private fun PageAuth(
    titre: String,
    sousTitre: String,
    connexionActive: Boolean,
    onChangerOnglet: () -> Unit,
    contenu: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EnTeteMarque(hauteur = 270.dp)
        Surface(
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().offset(y = (-28).dp),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(titre, style = MaterialTheme.typography.headlineMedium)
                Text(sousTitre, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SelecteurOnglets(connexionActive, onChangerOnglet)
                contenu()
            }
        }
    }
}

@Composable
fun ConnexionEcran(
    etat: AuthEtat,
    onConnexion: (String, String) -> Unit,
    onAllerInscription: () -> Unit
) {
    // Le courriel survit a la rotation ; le mot de passe n'est pas sauvegarde (securite).
    var courriel by rememberSaveable { mutableStateOf("") }
    var motDePasse by remember { mutableStateOf("") }
    val secousse = rememberSecousse(etat.erreurRes ?: etat.erreurTexte)

    PageAuth(
        titre = stringResource(R.string.bon_retour),
        sousTitre = stringResource(R.string.bon_retour_sous),
        connexionActive = true,
        onChangerOnglet = onAllerInscription
    ) {
        Column(
            modifier = Modifier.graphicsLayer { translationX = secousse.dp.toPx() },
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ChampRonde(courriel, { courriel = it }, stringResource(R.string.courriel), Icons.Filled.Email, typeClavier = KeyboardType.Email)
            ChampRonde(motDePasse, { motDePasse = it }, stringResource(R.string.mot_de_passe), Icons.Filled.Lock, estMotDePasse = true)
        }
        MessageErreur(etat)
        BoutonAction(stringResource(R.string.bouton_connexion), etat.chargement) {
            onConnexion(courriel, motDePasse)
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
    val secousse = rememberSecousse(etat.erreurRes ?: etat.erreurTexte)

    PageAuth(
        titre = stringResource(R.string.inscription_titre),
        sousTitre = stringResource(R.string.creer_compte_sous),
        connexionActive = false,
        onChangerOnglet = onAllerConnexion
    ) {
        Column(
            modifier = Modifier.graphicsLayer { translationX = secousse.dp.toPx() },
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ChampRonde(nom, { nom = it }, stringResource(R.string.nom), Icons.Filled.Person)
            ChampRonde(courriel, { courriel = it }, stringResource(R.string.courriel), Icons.Filled.Email, typeClavier = KeyboardType.Email)
            ChampRonde(motDePasse, { motDePasse = it }, stringResource(R.string.mot_de_passe), Icons.Filled.Lock, estMotDePasse = true)
            ChampRonde(confirmation, { confirmation = it }, stringResource(R.string.confirmer_mot_de_passe), Icons.Filled.Lock, estMotDePasse = true)
        }
        MessageErreur(etat)
        BoutonAction(stringResource(R.string.bouton_inscription), etat.chargement) {
            onInscription(nom, courriel, motDePasse, confirmation)
        }
    }
}