@file:OptIn(ExperimentalMaterial3Api::class)

package com.bernadine.rondedor.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.InfosPaiement
import com.bernadine.rondedor.data.Message
import com.bernadine.rondedor.data.TypeIdentifiant
import com.bernadine.rondedor.data.moyenParCode
import com.bernadine.rondedor.ui.theme.Or
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* ================================================================
 * ECRAN TCHAT D'UNE TONTINE
 * ================================================================ */

/** Heure d'un message en 24 h ("9:12"), avec la date s'il n'est pas d'aujourd'hui. */
private fun formaterHeure(iso: String): String = try {
    val date = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).parse(iso) ?: Date()
    val heure = SimpleDateFormat("H:mm", Locale.getDefault()).format(date)
    val jour = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    if (jour.format(date) == jour.format(Date())) heure else "${dateCourte(iso)} · $heure"
} catch (e: Exception) {
    iso
}

@Composable
fun EcranTchat(etat: TchatEtat, onRetour: () -> Unit, onEnvoyer: (String) -> Unit) {
    var texte by rememberSaveable { mutableStateOf("") }
    val liste = rememberLazyListState()

    // Defile jusqu'au dernier message quand un message arrive
    LaunchedEffect(etat.messages.size) {
        if (etat.messages.isNotEmpty()) liste.animateScrollToItem(etat.messages.size - 1)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // En-tete
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            BoutonRond(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.retour), onRetour)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.discussion), style = MaterialTheme.typography.titleLarge)
                Text(
                    if (etat.nombreMembres > 0) "${etat.nomTontine} · ${stringResource(R.string.n_membres, etat.nombreMembres)}" else etat.nomTontine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Messages
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            when {
                etat.chargement -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                etat.messages.isEmpty() -> Text(
                    stringResource(R.string.tchat_vide),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp)
                )
                else -> LazyColumn(
                    state = liste,
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(etat.messages, key = { it.id }) { message -> Bulle(message) }
                }
            }
        }

        AfficherMessage(etat.message)

        // Zone de saisie
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = texte,
                onValueChange = { if (it.length <= 1000) texte = it },
                placeholder = { Text(stringResource(R.string.ecrire_message)) },
                shape = RoundedCornerShape(24.dp),
                maxLines = 4,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { onEnvoyer(texte); texte = "" },
                enabled = texte.isNotBlank() && !etat.envoiEnCours,
                modifier = Modifier.size(52.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.envoyer))
            }
        }
    }
}

/** Bulle d'un message : a droite et en rose pour mes messages. */
@Composable
private fun Bulle(message: Message) {
    val moi = message.estAMoi
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (moi) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!moi) {
            Avatar(message.nom, taille = 32.dp, contour = MaterialTheme.colorScheme.background, utilisateurId = message.utilisateurId)
            Spacer(Modifier.width(8.dp))
        }
        Column(horizontalAlignment = if (moi) Alignment.End else Alignment.Start) {
            // "Esther · 9:12" au-dessus de la bulle (maquette)
            Text(
                if (moi) formaterHeure(message.dateEnvoi) else "${message.nom} · ${formaterHeure(message.dateEnvoi)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 2.dp, start = 4.dp, end = 4.dp)
            )
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp, topEnd = 18.dp,
                    bottomStart = if (moi) 18.dp else 4.dp,
                    bottomEnd = if (moi) 4.dp else 18.dp
                ),
                color = if (moi) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                shadowElevation = if (moi) 0.dp else 1.dp,
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                Text(
                    message.texte,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (moi) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

/* ================================================================
 * FENETRE "PAYER MA COTISATION"
 * Le membre envoie sa cotisation avec le moyen choisi par le
 * beneficiaire selon son pays : Interac (Canada), Orange Money,
 * Wave, MTN MoMo, Airtel Money (Afrique), Wero (France)...
 * L'argent va directement au beneficiaire : il ne passe jamais
 * par l'application ni par le serveur.
 * ================================================================ */
@Composable
fun FenetrePaiement(etat: PaiementEtat, onFermer: () -> Unit, onConfirmerEnvoi: () -> Unit, onPayerMomo: (String, String) -> Unit = { _, _ -> }) {
    ModalBottomSheet(onDismissRequest = onFermer) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.payer_cotisation), style = MaterialTheme.typography.headlineSmall)
            val infos = etat.infos
            when {
                etat.chargement -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                infos == null -> AfficherMessage(etat.message)
                etat.momoEtape == EtapeMomo.REUSSI -> PaiementMomoReussi(infos, onFermer)
                else -> {
                    // Paiement MTN MoMo directement dans l'application (Congo)
                    if (!infos.jeSuisBeneficiaire) {
                        CartePaiementMomo(infos, etat, onPayerMomo)
                        Text(stringResource(R.string.ou_autrement), style = MaterialTheme.typography.titleSmall)
                    }
                    ContenuPaiement(infos, etat, onConfirmerEnvoi)
                }
            }
        }
    }
}

/**
 * Carte "Payer par Mobile Money" : choix de l'operateur (MTN MoMo ou
 * Airtel Money), numero, bouton Payer, puis attente de la validation
 * du membre sur son telephone (code secret Mobile Money).
 */
@Composable
private fun CartePaiementMomo(infos: InfosPaiement, etat: PaiementEtat, onPayerMomo: (String, String) -> Unit) {
    var operateur by rememberSaveable { mutableStateOf("mtn") }
    var numero by rememberSaveable { mutableStateOf("") }
    val occupe = etat.momoEtape == EtapeMomo.ENVOI || etat.momoEtape == EtapeMomo.ATTENTE
    val mtn = operateur == "mtn"
    val nomOperateur = stringResource(if (mtn) R.string.mtn_momo else R.string.airtel_money)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.payer_momo_titre), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.payer_momo_texte), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Choix de l'operateur
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TuileOperateur("MTN", JauneMtn, Color(0xFF1A1A1A), stringResource(R.string.mtn_momo), "06 …",
                    choisi = mtn, actif = !occupe, modifier = Modifier.weight(1f)) { operateur = "mtn" }
                TuileOperateur("airtel", RougeAirtel, Color.White, stringResource(R.string.airtel_money), "05 · 04 …",
                    choisi = !mtn, actif = !occupe, modifier = Modifier.weight(1f)) { operateur = "airtel" }
            }
            OutlinedTextField(
                value = numero,
                onValueChange = { texte -> numero = texte.filter { it.isDigit() || it == ' ' || it == '+' }.take(17) },
                label = { Text(stringResource(R.string.numero_operateur, nomOperateur)) },
                placeholder = { Text(if (mtn) "06 123 45 67" else "05 123 45 67") },
                prefix = { Text("+242 ") },
                singleLine = true,
                enabled = !occupe,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            when (etat.momoEtape) {
                EtapeMomo.ATTENTE -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.momo_attente, nomOperateur), style = MaterialTheme.typography.bodyMedium)
                }
                EtapeMomo.ECHEC -> Text(
                    stringResource(R.string.momo_echec, etat.momoRaison ?: "—"),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error
                )
                EtapeMomo.DELAI -> Text(stringResource(R.string.momo_delai), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                else -> {}
            }
            Button(
                onClick = { onPayerMomo(numero, operateur) },
                enabled = !occupe && numero.count { it.isDigit() } >= 9,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (etat.momoEtape == EtapeMomo.ENVOI) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(stringResource(R.string.payer_maintenant, formaterMontant(infos.montantCents, infos.devise)))
                }
            }
            // Mode test : aucun vrai argent ne bouge
            val mode = if (mtn) etat.momoMode else etat.airtelMode
            when (mode) {
                "simulation" -> Text(stringResource(R.string.momo_mode_simulation), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                "sandbox" -> Text(stringResource(R.string.momo_mode_sandbox), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Tuile d'un operateur (pastille de couleur + nom + debut des numeros). */
@Composable
private fun TuileOperateur(
    sigle: String, fond: Color, texte: Color, nom: String, numeros: String,
    choisi: Boolean, actif: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = actif,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (choisi) 2.dp else 1.dp, if (choisi) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(fond),
                contentAlignment = Alignment.Center
            ) { Text(sigle, style = MaterialTheme.typography.labelSmall, color = texte, maxLines = 1) }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(nom, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Text(numeros, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Ecran de reussite : son de piece, cotisation confirmee automatiquement. */
@Composable
private fun PaiementMomoReussi(infos: InfosPaiement, onFermer: () -> Unit) {
    val contexte = LocalContext.current
    LaunchedEffect(Unit) { jouerSonPiece(contexte) }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PieceOr(taille = 72.dp)
        Text(formaterMontant(infos.montantCents, infos.devise), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.momo_reussi), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            stringResource(R.string.paiement_resume, infos.tontineNom, infos.tourNumero, formaterDate(infos.dateLimite)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onFermer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(stringResource(R.string.ok))
        }
    }
}

/** Couleurs des operateurs. */
private val JauneMtn = Color(0xFFFFCC00)
private val RougeAirtel = Color(0xFFE3001B)

@Composable
private fun ContenuPaiement(infos: InfosPaiement, etat: PaiementEtat, onConfirmerEnvoi: () -> Unit) {
    val contexte = LocalContext.current
    val presse = LocalClipboardManager.current
    val texteCopie = stringResource(R.string.copie)
    val copier: (String) -> Unit = { valeur ->
        presse.setText(AnnotatedString(valeur))
        Toast.makeText(contexte, texteCopie, Toast.LENGTH_SHORT).show()
    }
    val montant = formaterMontant(infos.montantCents, infos.devise)
    // Montant sans symbole, pratique a coller dans l'application de la banque
    val montantBrut = String.format(Locale.US, "%.2f", infos.montantCents / 100.0).removeSuffix(".00")

    // Resume : montant, tontine, tour, date limite
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(DegradeNuit).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(montant, style = MaterialTheme.typography.headlineMedium, color = Color.White)
        Text(
            stringResource(R.string.paiement_resume, infos.tontineNom, infos.tourNumero, formaterDate(infos.dateLimite)),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.8f)
        )
        Text(
            stringResource(R.string.paiement_pour, infos.beneficiaireNom),
            style = MaterialTheme.typography.titleSmall,
            color = Or
        )
    }

    // Moyen choisi par le beneficiaire (MTN MoMo ou Airtel Money).
    val moyenChoisi = moyenParCode(infos.moyenPaiement)
    val identifiant = infos.identifiantPaiement
    val (moyen, cible) = when {
        moyenChoisi != null && !identifiant.isNullOrBlank() -> moyenChoisi to identifiant
        else -> null to null
    }

    if (infos.jeSuisBeneficiaire) {
        // La personne recoit elle-meme le pot de ce tour
        CarteInfo(stringResource(R.string.paiement_moi_beneficiaire))
    } else if (moyen == null || cible == null) {
        // Le beneficiaire n'a pas encore indique comment recevoir
        CarteInfo(stringResource(R.string.moyen_absent, infos.beneficiaireNom))
        LigneACopier(stringResource(R.string.montant), montantBrut, copier)
        LigneACopier(stringResource(R.string.message_virement), infos.reference, copier)
    } else {
        val icone = when (moyen.type) {
            TypeIdentifiant.TELEPHONE -> Icons.Filled.PhoneAndroid
            TypeIdentifiant.COURRIEL -> Icons.Filled.Email
            TypeIdentifiant.TEXTE -> Icons.Filled.AccountBalance
        }
        val libelle = when (moyen.type) {
            TypeIdentifiant.TELEPHONE -> R.string.identifiant_telephone
            TypeIdentifiant.COURRIEL -> R.string.identifiant_courriel
            TypeIdentifiant.TEXTE -> R.string.identifiant_texte
        }
        TitreMethode(icone, moyen.nom)
        Etape(1, stringResource(R.string.moyen_etape1, moyen.nom))
        LigneACopier(stringResource(libelle), cible, copier)
        LigneACopier(stringResource(R.string.montant), montantBrut, copier)
        LigneACopier(stringResource(R.string.message_virement), infos.reference, copier)
        if (moyen.type == TypeIdentifiant.TELEPHONE) {
            OutlinedButton(
                onClick = {
                    // Ouvre le clavier du telephone avec le numero (codes USSD, appel)
                    try {
                        contexte.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + cible.filter { it.isDigit() || it == '+' })))
                    } catch (e: ActivityNotFoundException) {
                        copier(cible)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.ouvrir_clavier))
            }
        }
        Etape(2, stringResource(R.string.moyen_etape2))
    }

    AfficherMessage(etat.message)
    Button(
        onClick = onConfirmerEnvoi,
        enabled = !etat.envoiEnCours,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(54.dp)
    ) {
        Text(stringResource(if (infos.jeSuisBeneficiaire) R.string.marquer_payee else R.string.jai_envoye))
    }
    Text(
        stringResource(R.string.paiement_explication),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun TitreMethode(icone: ImageVector, titre: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) { Icon(icone, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        Spacer(Modifier.width(12.dp))
        Text(titre, style = MaterialTheme.typography.titleMedium)
    }
}

/** Une etape numerotee. */
@Composable
private fun Etape(numero: Int, texte: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) { Text(numero.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary) }
        Spacer(Modifier.width(10.dp))
        Text(texte, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/** Une information a recopier dans l'application de la banque, avec bouton Copier. */
@Composable
private fun LigneACopier(libelle: String, valeur: String, onCopier: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(libelle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(valeur, style = MaterialTheme.typography.titleSmall)
            }
            IconButton(onClick = { onCopier(valeur) }, enabled = valeur.isNotBlank()) {
                Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copier, libelle))
            }
        }
    }
}

/** Petite carte d'information. */
@Composable
private fun CarteInfo(texte: String) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(10.dp))
            Text(texte, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}
