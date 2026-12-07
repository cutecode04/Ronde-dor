package com.bernadine.rondedor.ui

import android.content.Intent
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.MembreInfo
import com.bernadine.rondedor.data.NotificationRonde
import com.bernadine.rondedor.ui.theme.Alerte
import com.bernadine.rondedor.ui.theme.Or
import com.bernadine.rondedor.ui.theme.OrFonce
import com.bernadine.rondedor.ui.theme.Succes
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.text.SimpleDateFormat
import java.util.Locale

/* ================================================================
 * ECRANS DU GROUPE (maquette) : Recu de paiement, Membres,
 * Inviter (QR code), Tirage au sort, Notifications.
 * ================================================================ */

private val LargeurGroupe = Modifier.widthIn(max = 640.dp).fillMaxWidth()

/** Liste centree a largeur limitee (tablette et paysage). */
@Composable
private fun ListeGroupe(contenu: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = contenu
    )
}

/** Ligne "libelle ........ valeur" du recu. */
@Composable
private fun LigneRecu(libelle: String, valeur: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(libelle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(valeur, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.End)
    }
}

/* ---------------- RECU DE PAIEMENT ---------------- */
@Composable
fun RecuEcran(etat: RecuEtat, onRetour: () -> Unit) {
    val contexte = LocalContext.current
    val recu = etat.recu
    ListeGroupe {
        item { Box(LargeurGroupe) { BarreHaut(stringResource(R.string.recu_titre), onRetour) } }
        if (recu == null) {
            item { if (etat.chargement) CircularProgressIndicator() else AfficherMessage(etat.message) }
            return@ListeGroupe
        }
        item {
            Box(LargeurGroupe) {
                BandeauPhoto(
                    R.drawable.photo_billets,
                    formaterMontant(recu.montantCents, recu.devise),
                    stringResource(R.string.recu_sous, recu.tontineNom, recu.tourNumero)
                )
            }
        }
        item {
            Row(LargeurGroupe, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                val confirme = recu.statut == "confirmee"
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = if (confirme) Succes else OrFonce)
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(if (confirme) R.string.paiement_confirme else R.string.statut_signalee),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (confirme) Succes else OrFonce
                )
            }
        }
        item {
            CarteBlanche(LargeurGroupe) {
                LigneRecu(stringResource(R.string.recu_de), recu.deNom)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LigneRecu(stringResource(R.string.recu_pour), recu.pourNom)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LigneRecu(stringResource(R.string.recu_mode), nomModePaiement(recu.modePaiement) ?: "—")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LigneRecu(stringResource(R.string.recu_date), formaterDate(recu.dateConfirmation ?: recu.dateSignalement ?: ""))
                recu.confirmeParNom?.let {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    LigneRecu(stringResource(R.string.recu_confirme_par), it)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LigneRecu(stringResource(R.string.reference), recu.reference)
            }
        }
        item {
            // Partager le recu en texte (courriel, SMS, WhatsApp...)
            val texte = stringResource(
                R.string.recu_partage,
                recu.deNom, formaterMontant(recu.montantCents, recu.devise), recu.pourNom,
                recu.tontineNom, recu.tourNumero, recu.reference
            )
            val titre = stringResource(R.string.partager_recu)
            Button(
                onClick = {
                    val envoi = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, texte)
                    }
                    contexte.startActivity(Intent.createChooser(envoi, titre))
                },
                shape = RoundedCornerShape(16.dp),
                modifier = LargeurGroupe.height(52.dp)
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(titre)
            }
        }
    }
}

/* ---------------- MEMBRES ---------------- */
@Composable
fun MembresEcran(etat: GroupeEtat, onRetour: () -> Unit, onInviter: () -> Unit) {
    val tableau = etat.tableau
    val estOrganisateur = tableau?.monRole == "organisateur"
    ListeGroupe {
        item {
            Box(LargeurGroupe) {
                BarreHaut(
                    stringResource(R.string.membres), onRetour,
                    sousTitre = tableau?.let { "${it.tontine.nom} · ${stringResource(R.string.n_membres, etat.membres.size)}" }
                )
            }
        }
        item {
            Box(LargeurGroupe) {
                BandeauPhoto(
                    R.drawable.photo_membres,
                    stringResource(R.string.bandeau_membres_titre),
                    stringResource(R.string.bandeau_membres_sous)
                )
            }
        }
        if (etat.membres.isEmpty()) {
            item { if (etat.chargement) CircularProgressIndicator() else AfficherMessage(etat.message) }
        } else {
            item {
                CarteBlanche(LargeurGroupe) {
                    etat.membres.forEachIndexed { index, membre ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        LigneMembre(membre, tableau?.cotisations?.firstOrNull { it.nom == membre.nom }?.statut)
                    }
                }
            }
        }
        if (estOrganisateur) {
            item {
                OutlinedButton(onClick = onInviter, shape = RoundedCornerShape(16.dp), modifier = LargeurGroupe.height(52.dp)) {
                    Text(stringResource(R.string.inviter_membre))
                }
            }
        }
    }
}

@Composable
private fun LigneMembre(membre: MembreInfo, statut: String?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(membre.nom, taille = 42.dp, contour = MaterialTheme.colorScheme.primaryContainer, utilisateurId = membre.id)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(membre.nom, style = MaterialTheme.typography.titleSmall)
            Text(
                listOfNotNull(
                    stringResource(if (membre.role == "organisateur") R.string.role_organisatrice else R.string.role_membre),
                    stringResource(R.string.n_mains, membre.mains),
                    if (membre.invite) stringResource(R.string.en_attente_court) else null
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (statut != null) PastilleStatut(statut)
    }
}

/* ---------------- INVITER (QR code) ---------------- */

/** Dessine un QR code (bibliotheque ZXing) avec des carres Compose. */
@Composable
fun CodeQR(texte: String, modifier: Modifier = Modifier) {
    val matrice = remember(texte) { QRCodeWriter().encode(texte, BarcodeFormat.QR_CODE, 0, 0) }
    val couleur = MaterialTheme.colorScheme.onSurface
    Canvas(modifier) {
        val cote = size.minDimension / matrice.width
        for (x in 0 until matrice.width) {
            for (y in 0 until matrice.height) {
                if (matrice[x, y]) drawRect(couleur, Offset(x * cote, y * cote), Size(cote, cote))
            }
        }
    }
}

@Composable
fun InviterEcran(etat: GroupeEtat, onRetour: () -> Unit, onCreerCode: () -> Unit) {
    val contexte = LocalContext.current
    val pressePapier = LocalClipboardManager.current
    val invitation = etat.invitation
    val nomTontine = etat.tableau?.tontine?.nom.orEmpty()
    var copie by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (invitation == null) onCreerCode() }

    ListeGroupe {
        item { Box(LargeurGroupe) { BarreHaut(stringResource(R.string.inviter), onRetour, sousTitre = nomTontine) } }
        item {
            Box(LargeurGroupe) {
                BandeauPhoto(R.drawable.photo_inviter, stringResource(R.string.bandeau_inviter_titre), stringResource(R.string.bandeau_inviter_sous))
            }
        }
        item {
            CarteBlanche(LargeurGroupe) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (invitation == null) {
                        CircularProgressIndicator()
                        AfficherMessage(etat.message)
                    } else {
                        Surface(shape = RoundedCornerShape(16.dp), color = Color.White) {
                            CodeQR(invitation.code, Modifier.padding(12.dp).size(180.dp))
                        }
                        Text(invitation.code, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace)
                        Text(
                            stringResource(R.string.code_expire, formaterDate(invitation.expireLe)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (invitation != null) {
            item {
                val texte = stringResource(R.string.invitation_partage, nomTontine, invitation.code)
                val titre = stringResource(R.string.partager_lien)
                Button(
                    onClick = {
                        val envoi = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, texte)
                        }
                        contexte.startActivity(Intent.createChooser(envoi, titre))
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = LargeurGroupe.height(52.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(titre)
                }
            }
            item {
                OutlinedButton(
                    onClick = { pressePapier.setText(AnnotatedString(invitation.code)); copie = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = LargeurGroupe.height(52.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (copie) R.string.copie else R.string.copier_code))
                }
            }
            if (invitation.enAttente.isNotEmpty()) {
                item {
                    Text(
                        stringResource(R.string.en_attente_titre).uppercase(Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = LargeurGroupe
                    )
                }
                item {
                    CarteBlanche(LargeurGroupe) {
                        invitation.enAttente.forEachIndexed { index, personne ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Avatar(personne.nom, taille = 38.dp, contour = MaterialTheme.colorScheme.primaryContainer)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(personne.nom, style = MaterialTheme.typography.titleSmall)
                                    Text(personne.courriel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { envoyerInvitation(contexte, personne.courriel, nomTontine) }) {
                                    Text(stringResource(R.string.relancer))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ---------------- TIRAGE AU SORT ---------------- */
@Composable
fun TirageEcran(etat: GroupeEtat, onRetour: () -> Unit, onTirer: () -> Unit) {
    val tableau = etat.tableau
    // Le tirage n'est possible qu'avant le premier paiement confirme (regle de l'API)
    val possible = tableau != null && tableau.cotisations.none { it.statut == "confirmee" } && (tableau.tourEnCours?.numero ?: 0) <= 1
    var confirmer by remember { mutableStateOf(false) }

    ListeGroupe {
        item { Box(LargeurGroupe) { BarreHaut(stringResource(R.string.tirage_au_sort), onRetour, sousTitre = tableau?.tontine?.nom) } }
        item {
            Box(LargeurGroupe) {
                BandeauPhoto(R.drawable.photo_tirage, stringResource(R.string.bandeau_tirage_titre), stringResource(R.string.bandeau_tirage_sous))
            }
        }
        item { Box(LargeurGroupe) { AfficherMessage(etat.message) } }
        if (etat.ordre.isNotEmpty()) {
            item { Box(LargeurGroupe) { Text(stringResource(R.string.nouvel_ordre), style = MaterialTheme.typography.titleLarge) } }
            item {
                CarteBlanche(LargeurGroupe) {
                    etat.ordre.forEachIndexed { index, o ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(34.dp).background(if (index == 0) Or else MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Text(o.numero.toString(), style = MaterialTheme.typography.titleSmall) }
                            Spacer(Modifier.width(12.dp))
                            Text(o.nom, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(dateCourte(o.dateLimite), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            Column(LargeurGroupe, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = { confirmer = true },
                    enabled = possible && !etat.tirageEnCours,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    if (etat.tirageEnCours) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else {
                        Icon(Icons.Filled.Casino, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(if (etat.ordre.isEmpty()) R.string.lancer_tirage else R.string.relancer_tirage))
                    }
                }
                Text(
                    stringResource(if (possible) R.string.tirage_explication else R.string.tirage_impossible),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (confirmer) {
        AlertDialog(
            onDismissRequest = { confirmer = false },
            title = { Text(stringResource(R.string.tirage_au_sort)) },
            text = { Text(stringResource(R.string.tirage_confirmation)) },
            confirmButton = { TextButton(onClick = { confirmer = false; onTirer() }) { Text(stringResource(R.string.lancer_tirage)) } },
            dismissButton = { TextButton(onClick = { confirmer = false }) { Text(stringResource(R.string.annuler)) } }
        )
    }
}

/* ---------------- NOTIFICATIONS ---------------- */

/** Titre d'une notification, compose dans la langue de l'application. */
@Composable
fun titreNotification(n: NotificationRonde): String {
    val d = n.donnees
    val montant = if (d.montantCents != null && d.devise != null) formaterMontant(d.montantCents, d.devise) else ""
    val nom = d.nom.orEmpty()
    return when (n.type) {
        "cotisation_a_payer" -> stringResource(R.string.notif_a_payer, montant)
        "paiement_signale" -> stringResource(R.string.notif_signale, nom, montant)
        "paiement_confirme" -> stringResource(R.string.notif_confirme, nom, montant)
        "tour_cloture" -> stringResource(R.string.notif_cloture, nom, montant)
        "nouveau_message" -> stringResource(R.string.notif_message, nom)
        "ajout_tontine" -> stringResource(R.string.notif_ajout, nom)
        "invitation_acceptee" -> stringResource(R.string.notif_invitation, nom)
        else -> d.tontine.orEmpty()
    }
}

/** Detail d'une notification (tontine, date limite ou extrait du message). */
@Composable
private fun detailNotification(n: NotificationRonde): String {
    val d = n.donnees
    return when {
        n.type == "nouveau_message" && d.texte != null -> "${d.tontine.orEmpty()} · « ${d.texte} »"
        n.type == "cotisation_a_payer" && d.dateLimite != null -> "${d.tontine.orEmpty()} · ${stringResource(R.string.avant_le, dateCourte(d.dateLimite))}"
        d.tour != null -> "${d.tontine.orEmpty()} · ${stringResource(R.string.tour_numero, d.tour)}"
        else -> d.tontine.orEmpty()
    }
}

/** Il y a combien de temps : "a l'instant", "il y a 5 min", "hier"... */
@Composable
private fun depuis(iso: String): String {
    val date = try {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).parse(iso.take(19))
    } catch (e: Exception) {
        null
    } ?: return ""
    val minutes = ((System.currentTimeMillis() - date.time) / 60_000).coerceAtLeast(0)
    return when {
        minutes < 1 -> stringResource(R.string.a_l_instant)
        minutes < 60 -> stringResource(R.string.il_y_a_min, minutes.toInt())
        minutes < 24 * 60 -> stringResource(R.string.il_y_a_h, (minutes / 60).toInt())
        else -> dateCourte(iso)
    }
}

@Composable
fun NotificationsEcran(etat: NotificationsEtat, onRetour: () -> Unit, onToutLire: () -> Unit, onOuvrir: (Int) -> Unit) {
    // Groupes de la maquette : A FAIRE (cotisations a payer) puis RECENT
    val aFaire = etat.notifications.filter { it.type == "cotisation_a_payer" }
    val recentes = etat.notifications.filter { it.type != "cotisation_a_payer" }
    ListeGroupe {
        item {
            Box(LargeurGroupe) {
                Column {
                    BarreHaut(stringResource(R.string.notifications), onRetour)
                    if (recentes.any { !it.lue }) {
                        TextButton(onClick = onToutLire) { Text(stringResource(R.string.tout_lire)) }
                    }
                }
            }
        }
        if (etat.notifications.isEmpty()) {
            item {
                Box(LargeurGroupe.padding(24.dp), contentAlignment = Alignment.Center) {
                    if (etat.chargement) CircularProgressIndicator()
                    else if (etat.message != null) AfficherMessage(etat.message)
                    else Text(stringResource(R.string.aucune_notification), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (aFaire.isNotEmpty()) {
            item { TitreGroupeNotif(stringResource(R.string.a_faire)) }
            items(aFaire, key = { it.id }) { n -> Box(LargeurGroupe) { CarteNotification(n, Alerte, onOuvrir) } }
        }
        if (recentes.isNotEmpty()) {
            item { TitreGroupeNotif(stringResource(R.string.recent)) }
            itemsIndexed(recentes, key = { _, n -> n.id }) { _, n ->
                val couleur = when (n.type) {
                    "paiement_confirme", "tour_cloture" -> Succes
                    "paiement_signale" -> OrFonce
                    else -> MaterialTheme.colorScheme.primary
                }
                Box(LargeurGroupe) { CarteNotification(n, couleur, onOuvrir) }
            }
        }
    }
}

@Composable
private fun TitreGroupeNotif(texte: String) {
    Text(
        texte.uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = LargeurGroupe.padding(top = 6.dp)
    )
}

@Composable
private fun CarteNotification(n: NotificationRonde, couleur: Color, onOuvrir: (Int) -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (n.lue) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth().clickable(enabled = n.tontineId != null) { n.tontineId?.let(onOuvrir) }
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (n.donnees.nom != null) {
                Avatar(n.donnees.nom, taille = 40.dp, contour = couleur)
            } else {
                Box(Modifier.size(40.dp).background(couleur.copy(alpha = 0.15f), CircleShape), contentAlignment = Alignment.Center) {
                    PieceOr(taille = 24.dp, tourner = false)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(titreNotification(n), style = MaterialTheme.typography.titleSmall)
                Text(detailNotification(n), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Spacer(Modifier.width(8.dp))
            Text(depuis(n.dateCreation), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/* ---------------- REJOINDRE AVEC UN CODE ---------------- */
@Composable
fun DialogueRejoindre(etat: RejoindreEtat, onRejoindre: (String) -> Unit, onFermer: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("RD-") }
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text(stringResource(R.string.rejoindre_avec_code)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.rejoindre_explication), style = MaterialTheme.typography.bodyMedium)
                ChampRonde(code, { code = it.uppercase(Locale.ROOT) }, stringResource(R.string.code_invitation), Icons.Filled.Key, exemple = "RD-7K2QX")
                AfficherMessage(etat.message)
            }
        },
        confirmButton = {
            TextButton(onClick = { onRejoindre(code) }, enabled = !etat.enCours && code.length > 3) { Text(stringResource(R.string.rejoindre_court)) }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text(stringResource(R.string.annuler)) } }
    )
}
