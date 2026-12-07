@file:OptIn(ExperimentalMaterial3Api::class)

package com.bernadine.rondedor.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.paysParCode
import kotlinx.coroutines.launch
import java.util.Locale

/*
 * Ecrans de connexion et d'inscription (maquette Ronde d'Or) :
 * en-tete en degrade avec la piece 3D, feuille arrondie,
 * selecteur Connexion / Inscription, champs avec icones,
 * mot de passe oublie, Google et Apple.
 */

/** Affiche le message d'erreur de l'etat, s'il y en a un. */
@Composable
fun MessageErreur(etat: AuthEtat) {
    val message = etat.erreurRes?.let { stringResource(it) } ?: etat.erreurTexte
    if (message != null) {
        Text(text = message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Bouton principal, avec roue de chargement pendant l'appel reseau. */
@Composable
fun BoutonAction(texte: String, chargement: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !chargement,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(54.dp)
    ) {
        if (chargement) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        } else {
            Text(texte, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Champ de saisie de la maquette : carte blanche, icone dans une
 * pastille, petit titre en majuscules au-dessus de la valeur.
 */
@Composable
fun ChampRonde(
    valeur: String,
    onChange: (String) -> Unit,
    libelle: String,
    icone: ImageVector,
    modifier: Modifier = Modifier,
    typeClavier: KeyboardType = KeyboardType.Text,
    estMotDePasse: Boolean = false,
    exemple: String? = null
) {
    var visible by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val actif by interaction.collectIsFocusedAsState()
    val bordure by animateColorAsState(
        if (actif) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        label = "bordure"
    )
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (actif) 1.5.dp else 1.dp, bordure),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    libelle.uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BasicTextField(
                    value = valeur,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    visualTransformation = if (estMotDePasse && !visible) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (estMotDePasse) KeyboardType.Password else typeClavier,
                        imeAction = ImeAction.Next
                    ),
                    interactionSource = interaction,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    decorationBox = { champ ->
                        Box {
                            if (valeur.isEmpty() && exemple != null) {
                                Text(exemple, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                            }
                            champ()
                        }
                    }
                )
            }
            if (estMotDePasse) {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = stringResource(if (visible) R.string.masquer_mot_de_passe else R.string.afficher_mot_de_passe),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Selecteur Connexion / Inscription en forme de pilule. */
@Composable
private fun SelecteurOnglets(connexionActive: Boolean, onChanger: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(4.dp)
    ) {
        Onglet(stringResource(R.string.onglet_connexion), connexionActive, onChanger, Modifier.weight(1f))
        Onglet(stringResource(R.string.onglet_inscription), !connexionActive, onChanger, Modifier.weight(1f))
    }
}

@Composable
private fun Onglet(texte: String, actif: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val fond by animateColorAsState(if (actif) MaterialTheme.colorScheme.surface else Color.Transparent, label = "onglet")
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

/** Ligne "ou continuer avec" et boutons Google / Apple. */
@Composable
private fun BoutonsSociaux(onGoogle: () -> Unit, onApple: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            stringResource(R.string.ou_continuer_avec),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = onGoogle,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Color(0xFF231A2E)),
            modifier = Modifier.weight(1f).height(50.dp)
        ) {
            LogoGoogle(Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text("Google", style = MaterialTheme.typography.labelLarge)
        }
        Button(
            onClick = onApple,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
            modifier = Modifier.weight(1f).height(50.dp)
        ) {
            LogoApple(Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text("Apple", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** "G" de Google dessine en 4 couleurs (sans image externe). */
@Composable
private fun LogoGoogle(modifier: Modifier) {
    Canvas(modifier) {
        val epaisseur = size.minDimension * 0.22f
        val style = androidx.compose.ui.graphics.drawscope.Stroke(width = epaisseur)
        val marge = epaisseur / 2
        val taille = androidx.compose.ui.geometry.Size(size.width - epaisseur, size.height - epaisseur)
        val coin = Offset(marge, marge)
        drawArc(Color(0xFFEA4335), 200f, 115f, false, coin, taille, style = style)
        drawArc(Color(0xFFFBBC05), 135f, 65f, false, coin, taille, style = style)
        drawArc(Color(0xFF34A853), 45f, 90f, false, coin, taille, style = style)
        drawArc(Color(0xFF4285F4), -15f, 60f, false, coin, taille, style = style)
        drawRect(Color(0xFF4285F4), topLeft = Offset(size.width / 2, size.height / 2 - epaisseur / 2),
            size = androidx.compose.ui.geometry.Size(size.width / 2 - marge / 2, epaisseur))
    }
}

/** Pomme stylisee (forme simple, sans le logo officiel). */
@Composable
private fun LogoApple(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        drawCircle(Color.White, radius = w * 0.36f, center = Offset(w * 0.5f, w * 0.6f))
        drawCircle(Color.Black, radius = w * 0.13f, center = Offset(w * 0.9f, w * 0.52f))
        drawOval(Color.White, topLeft = Offset(w * 0.5f, 0f), size = androidx.compose.ui.geometry.Size(w * 0.18f, w * 0.26f))
    }
}

/** Mise en page commune : en-tete de marque + feuille arrondie + conditions. */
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
                // Conditions d'utilisation (maquette)
                Text(
                    buildAnnotatedString {
                        append(stringResource(R.string.conditions_debut))
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                            append(stringResource(R.string.conditions_utilisation))
                        }
                        append(stringResource(R.string.conditions_et))
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                            append(stringResource(R.string.politique_confidentialite))
                        }
                        append(".")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/** Lance la connexion Google et transmet le resultat. */
@Composable
private fun actionGoogle(etat: AuthEtat, onJetonGoogle: (String) -> Unit, onInfo: (Int) -> Unit): () -> Unit {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    return {
        if (!etat.chargement) {
            portee.launch {
                when (val resultat = demanderJetonGoogle(contexte)) {
                    is ResultatGoogle.Jeton -> onJetonGoogle(resultat.idToken)
                    ResultatGoogle.NonConfigure -> onInfo(R.string.google_non_configure)
                    ResultatGoogle.Annule -> Unit
                    is ResultatGoogle.Erreur -> onInfo(R.string.google_erreur)
                }
            }
        }
    }
}

@Composable
fun ConnexionEcran(
    etat: AuthEtat,
    onConnexion: (String, String) -> Unit,
    onAllerInscription: () -> Unit,
    onGoogle: (String) -> Unit,
    onInfo: (Int) -> Unit,
    onDemanderCode: (String) -> Unit,
    onReinitialiser: (String, String, String) -> Unit,
    onFermerOubli: () -> Unit
) {
    // Le courriel survit a la rotation ; le mot de passe n'est pas sauvegarde (securite).
    var courriel by rememberSaveable { mutableStateOf("") }
    var motDePasse by remember { mutableStateOf("") }
    var oubli by rememberSaveable { mutableStateOf(false) }
    val secousse = rememberSecousse(etat.erreurRes ?: etat.erreurTexte)
    val google = actionGoogle(etat, onGoogle, onInfo)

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
            ChampRonde(courriel, { courriel = it }, stringResource(R.string.courriel), Icons.Filled.Email,
                typeClavier = KeyboardType.Email, exemple = "nom@exemple.com")
            ChampRonde(motDePasse, { motDePasse = it }, stringResource(R.string.mot_de_passe), Icons.Filled.Key, estMotDePasse = true)
        }
        Text(
            stringResource(R.string.mot_de_passe_oublie),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth().clickable { oubli = true }.padding(vertical = 4.dp)
        )
        MessageErreur(etat)
        BoutonAction(stringResource(R.string.bouton_connexion), etat.chargement) { onConnexion(courriel, motDePasse) }
        BoutonsSociaux(onGoogle = google, onApple = { onInfo(R.string.apple_non_configure) })
    }

    if (oubli) {
        DialogueMotDePasseOublie(
            etat = etat,
            courrielInitial = courriel,
            onDemanderCode = onDemanderCode,
            onReinitialiser = onReinitialiser,
            onFermer = { oubli = false; onFermerOubli() }
        )
    }
}

@Composable
fun InscriptionEcran(
    etat: AuthEtat,
    onInscription: (nom: String, courriel: String, motDePasse: String, confirmation: String, pays: String, devise: String) -> Unit,
    onAllerConnexion: () -> Unit,
    onGoogle: (String) -> Unit,
    onInfo: (Int) -> Unit
) {
    var nom by rememberSaveable { mutableStateOf("") }
    var courriel by rememberSaveable { mutableStateOf("") }
    var motDePasse by remember { mutableStateOf("") }
    // Pays du telephone par defaut (s'il est dans la liste), sinon le Canada
    var codePays by rememberSaveable { mutableStateOf(paysParCode(Locale.getDefault().country).code) }
    var choisirPays by remember { mutableStateOf(false) }
    val secousse = rememberSecousse(etat.erreurRes ?: etat.erreurTexte)
    val google = actionGoogle(etat, onGoogle, onInfo)

    if (choisirPays) {
        SelecteurPays(codePays, onChoisir = { codePays = it.code; choisirPays = false }, onFermer = { choisirPays = false })
    }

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
            ChampRonde(nom, { nom = it }, stringResource(R.string.nom_complet), Icons.Filled.Person)
            ChampRonde(courriel, { courriel = it }, stringResource(R.string.courriel), Icons.Filled.Email,
                typeClavier = KeyboardType.Email, exemple = "nom@exemple.com")
            ChampRonde(motDePasse, { motDePasse = it }, stringResource(R.string.mot_de_passe), Icons.Filled.Key,
                estMotDePasse = true, exemple = stringResource(R.string.huit_caracteres))
            ChampPays(codePays) { choisirPays = true }
        }
        MessageErreur(etat)
        BoutonAction(stringResource(R.string.bouton_inscription), etat.chargement) {
            val pays = paysParCode(codePays)
            // La maquette n'a qu'un champ mot de passe : il sert aussi de confirmation
            onInscription(nom, courriel, motDePasse, motDePasse, pays.code, pays.devise)
        }
        BoutonsSociaux(onGoogle = google, onApple = { onInfo(R.string.apple_non_configure) })
    }
}

/** Mot de passe oublie : courriel -> code recu par courriel -> nouveau mot de passe. */
@Composable
private fun DialogueMotDePasseOublie(
    etat: AuthEtat,
    courrielInitial: String,
    onDemanderCode: (String) -> Unit,
    onReinitialiser: (String, String, String) -> Unit,
    onFermer: () -> Unit
) {
    var courriel by rememberSaveable { mutableStateOf(courrielInitial) }
    var code by rememberSaveable { mutableStateOf("") }
    var nouveau by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text(stringResource(R.string.mot_de_passe_oublie_titre)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (etat.etapeOubli) {
                    0 -> {
                        Text(stringResource(R.string.oubli_etape1), style = MaterialTheme.typography.bodyMedium)
                        ChampRonde(courriel, { courriel = it }, stringResource(R.string.courriel), Icons.Filled.Email, typeClavier = KeyboardType.Email)
                    }
                    1 -> {
                        Text(stringResource(R.string.oubli_etape2, courriel), style = MaterialTheme.typography.bodyMedium)
                        ChampRonde(code, { code = it.filter { c -> c.isDigit() }.take(6) }, stringResource(R.string.code_recu), Icons.Filled.Lock, typeClavier = KeyboardType.Number)
                        ChampRonde(nouveau, { nouveau = it }, stringResource(R.string.nouveau_mot_de_passe), Icons.Filled.Key, estMotDePasse = true)
                    }
                    else -> Text(stringResource(R.string.oubli_termine), style = MaterialTheme.typography.bodyMedium)
                }
                AfficherMessage(etat.oubliMessage)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !etat.oubliEnCours,
                onClick = {
                    when (etat.etapeOubli) {
                        0 -> onDemanderCode(courriel)
                        1 -> onReinitialiser(courriel, code, nouveau)
                        else -> onFermer()
                    }
                }
            ) {
                Text(stringResource(when (etat.etapeOubli) { 0 -> R.string.envoyer_code; 1 -> R.string.changer; else -> R.string.ok }))
            }
        },
        dismissButton = if (etat.etapeOubli < 2) {
            { TextButton(onClick = onFermer) { Text(stringResource(R.string.annuler)) } }
        } else null
    )
}

/** Champ "Pays" de l'inscription (ouvre la liste des pays). */
@Composable
fun ChampPays(codePays: String?, onClick: () -> Unit) {
    val pays = paysParCode(codePays)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Public, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.pays).uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("${pays.nom()} · ${pays.devise}", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
