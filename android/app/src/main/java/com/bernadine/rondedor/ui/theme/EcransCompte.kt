@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.bernadine.rondedor.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.bernadine.rondedor.R
import com.bernadine.rondedor.data.Continent
import com.bernadine.rondedor.data.LISTE_PAYS
import com.bernadine.rondedor.data.MoyenPaiement
import com.bernadine.rondedor.data.Pays
import com.bernadine.rondedor.data.Reglages
import com.bernadine.rondedor.data.TypeIdentifiant
import com.bernadine.rondedor.data.moyenParCode
import com.bernadine.rondedor.data.moyensDuPays
import com.bernadine.rondedor.data.paysParCode
import com.bernadine.rondedor.ui.theme.Or
import com.bernadine.rondedor.ui.theme.PALETTES
import java.text.Collator
import java.util.Locale

/* ================================================================
 * ECRANS DU COMPTE : Profil, Parametres, Langue, Apparence,
 * choix du pays (feuille du bas groupee par continent)
 * ================================================================ */

/** Grand titre des ecrans de la barre du bas. */
@Composable
fun TitreOnglet(titre: String, sousTitre: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
        Text(titre, style = MaterialTheme.typography.headlineMedium)
        if (sousTitre != null) {
            Text(sousTitre, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Marges standard du contenu des onglets. */
val MargesOnglet = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp)

/** Photo de profil si elle existe, sinon avatar avec les initiales. */
@Composable
fun PhotoOuAvatar(nom: String, photo: Bitmap?, taille: Dp, contour: Color = Or) {
    if (photo != null) {
        Image(
            bitmap = photo.asImageBitmap(),
            contentDescription = stringResource(R.string.photo_profil),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(taille).clip(CircleShape).border(3.dp, contour, CircleShape)
        )
    } else {
        Avatar(nom.ifBlank { "?" }, taille = taille, contour = contour)
    }
}

/** Petit carre rose avec le code du pays (ex. CM, CG), comme dans la maquette. */
@Composable
fun CodePaysPastille(code: String, taille: Dp = 34.dp) {
    Box(
        Modifier.size(taille).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) { Text(code, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
}

/** Nom traduit d'un continent. */
fun nomContinent(continent: Continent): Int = when (continent) {
    Continent.AFRIQUE -> R.string.continent_afrique
    Continent.AMERIQUE -> R.string.continent_amerique
    Continent.EUROPE -> R.string.continent_europe
    Continent.ASIE -> R.string.continent_asie
}

/**
 * "Choisir un pays" (maquette) : feuille du bas avec recherche,
 * pays groupes par continent, indicatif et devise, crochet sur le choix.
 * Les noms des pays sont traduits par Android.
 */
@Composable
fun SelecteurPays(codeActuel: String?, onChoisir: (Pays) -> Unit, onFermer: () -> Unit) {
    var recherche by rememberSaveable { mutableStateOf("") }
    val comparateur = remember { Collator.getInstance(Locale.getDefault()) }
    val filtre = recherche.trim()
    val visibles = LISTE_PAYS.filter { p ->
        filtre.isEmpty() || p.nom().contains(filtre, ignoreCase = true) ||
            p.devise.contains(filtre, ignoreCase = true) || p.indicatif.contains(filtre)
    }
    ModalBottomSheet(onDismissRequest = onFermer, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.9f).padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.choisir_pays), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onFermer) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.annuler)) }
            }
            OutlinedTextField(
                value = recherche,
                onValueChange = { recherche = it },
                placeholder = { Text(stringResource(R.string.rechercher_pays)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            )
            LazyColumn(Modifier.weight(1f)) {
                Continent.entries.forEach { continent ->
                    val pays = visibles.filter { it.continent == continent }.sortedWith { a, b -> comparateur.compare(a.nom(), b.nom()) }
                    if (pays.isNotEmpty()) {
                        item(key = "titre-$continent") {
                            Text(
                                stringResource(nomContinent(continent)).uppercase(Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
                            )
                        }
                        items(pays, key = { it.code }) { p ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChoisir(p) }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CodePaysPastille(p.code)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.nom(), style = MaterialTheme.typography.titleSmall)
                                    Text("${p.indicatif} · ${p.devise}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (p.code == codeActuel) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Ligne d'un menu (icone, titre, valeur a droite, fleche ou interrupteur). */
@Composable
private fun LigneMenu(
    icone: ImageVector,
    titre: String,
    valeur: String? = null,
    couleur: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
    fin: @Composable (() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(titre, style = MaterialTheme.typography.bodyLarge, color = couleur, modifier = Modifier.weight(1f))
        if (valeur != null) {
            Text(
                valeur,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 160.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        if (fin != null) fin() else if (onClick != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Separateur fin entre deux lignes d'une carte. */
@Composable
private fun Separateur() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

/** Petit titre de section en majuscules (NOTIFICATIONS, SECURITE...). */
@Composable
private fun TitreSection(texte: String) {
    Text(
        texte.uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp)
    )
}

/** Nom traduit d'une palette (Rose poudre, Bleu nuit et or...). */
fun nomPalette(code: String): Int = when (code) {
    "bleu" -> R.string.palette_bleu
    "emeraude" -> R.string.palette_emeraude
    "lilas" -> R.string.palette_lilas
    else -> R.string.palette_rose
}

/* ================================================================
 * ECRAN PROFIL (maquette)
 * ================================================================ */
@Composable
fun ProfilEcran(
    compte: CompteEtat,
    reglages: Reglages,
    nombreTontines: Int,
    onChangerPhoto: (android.net.Uri) -> Unit,
    onChangerNom: (String) -> Unit,
    onChangerPays: (Pays) -> Unit,
    onApparence: () -> Unit,
    onParametres: () -> Unit,
    onDeconnexion: () -> Unit
) {
    val profil = compte.profil
    val nom = profil?.nom.orEmpty()
    var choisirPays by remember { mutableStateOf(false) }
    var modifierNom by remember { mutableStateOf(false) }
    var statistiques by remember { mutableStateOf(false) }

    // Selecteur de photos d'Android : aucune permission necessaire
    val selecteurPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onChangerPhoto(uri)
    }
    val choisirPhoto = { selecteurPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(8.dp))
            // Grande photo avec la pastille rose
            Box {
                PhotoOuAvatar(nom, compte.photo, 112.dp, contour = MaterialTheme.colorScheme.background)
                Surface(
                    onClick = choisirPhoto,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(3.dp, MaterialTheme.colorScheme.background),
                    modifier = Modifier.size(36.dp).align(Alignment.BottomEnd)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.CameraAlt, stringResource(R.string.changer_photo), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(nom, style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = { modifierNom = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.modifier_nom), modifier = Modifier.size(16.dp))
                }
            }
            Text(profil?.courriel.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AfficherMessage(compte.message)

            CarteBlanche {
                LigneMenu(Icons.Filled.CameraAlt, stringResource(R.string.changer_photo), onClick = choisirPhoto)
                Separateur()
                LigneMenu(
                    Icons.Filled.BarChart, stringResource(R.string.mes_statistiques),
                    stringResource(R.string.n_rondes, nombreTontines), onClick = { statistiques = true }
                )
            }
            CarteBlanche {
                LigneMenu(Icons.Filled.Public, stringResource(R.string.pays), paysParCode(profil?.pays).nom(), onClick = { choisirPays = true })
                Separateur()
                LigneMenu(Icons.Filled.Palette, stringResource(R.string.apparence), stringResource(nomPalette(reglages.palette)), onClick = onApparence)
                Separateur()
                LigneMenu(Icons.Filled.Settings, stringResource(R.string.parametres), onClick = onParametres)
            }
            CarteBlanche {
                LigneMenu(
                    Icons.AutoMirrored.Filled.Logout, stringResource(R.string.deconnexion),
                    couleur = MaterialTheme.colorScheme.error, onClick = onDeconnexion, fin = {}
                )
            }
        }
    }

    if (choisirPays) {
        SelecteurPays(profil?.pays, onChoisir = { onChangerPays(it); choisirPays = false }, onFermer = { choisirPays = false })
    }
    if (modifierNom) {
        var texte by rememberSaveable { mutableStateOf(nom) }
        AlertDialog(
            onDismissRequest = { modifierNom = false },
            title = { Text(stringResource(R.string.modifier_nom)) },
            text = { ChampRonde(texte, { texte = it }, stringResource(R.string.nom), Icons.Filled.Edit) },
            confirmButton = { TextButton(onClick = { onChangerNom(texte); modifierNom = false }) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton(onClick = { modifierNom = false }) { Text(stringResource(R.string.annuler)) } }
        )
    }
    if (statistiques) {
        AlertDialog(
            onDismissRequest = { statistiques = false },
            title = { Text(stringResource(R.string.mes_statistiques)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.stat_rondes, nombreTontines))
                    Text(stringResource(R.string.stat_organisees_n, profil?.tontinesOrganisees ?: 0))
                    Text(stringResource(R.string.stat_confirmees_n, profil?.cotisationsConfirmees ?: 0))
                }
            },
            confirmButton = { TextButton(onClick = { statistiques = false }) { Text(stringResource(R.string.ok)) } }
        )
    }
}

/* ================================================================
 * ECRAN PARAMETRES (maquette)
 * ================================================================ */
@Composable
fun ParametresEcran(
    reglages: Reglages,
    compte: CompteEtat,
    empreinteDisponible: Boolean,
    onRetour: () -> Unit,
    onChangerPays: (Pays) -> Unit,
    onLangue: () -> Unit,
    onApparence: () -> Unit,
    onRappels: (Boolean) -> Unit,
    onMessages: (Boolean) -> Unit,
    onNouveautes: (Boolean) -> Unit,
    onVerrou: (Boolean) -> Unit,
    onChangerMotDePasse: (String, String) -> Unit,
    onChangerReception: (String, String) -> Unit,
    onTesterRappel: () -> Unit,
    onGuide: () -> Unit
) {
    val contexte = LocalContext.current
    val profil = compte.profil
    var choisirPays by remember { mutableStateOf(false) }
    var motDePasse by remember { mutableStateOf(false) }
    var reception by remember { mutableStateOf(false) }
    var aPropos by remember { mutableStateOf(false) }
    var actionApresPermission by remember { mutableStateOf<(() -> Unit)?>(null) }

    // Android 13 et plus : il faut demander la permission d'afficher des notifications
    val demandePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { accordee ->
        if (accordee) actionApresPermission?.invoke()
        actionApresPermission = null
    }
    fun avecPermission(action: () -> Unit) {
        val aDemander = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(contexte, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (aDemander) {
            actionApresPermission = action
            demandePermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BarreHaut(stringResource(R.string.parametres), onRetour)
            AfficherMessage(compte.message)

            CarteBlanche {
                val pays = paysParCode(profil?.pays)
                LigneMenu(Icons.Filled.Public, stringResource(R.string.pays), pays.nom(), onClick = { choisirPays = true })
                Separateur()
                LigneMenu(Icons.Filled.CurrencyExchange, stringResource(R.string.devise_par_defaut), profil?.devise ?: pays.devise, onClick = { choisirPays = true })
                Separateur()
                LigneMenu(Icons.Filled.Translate, stringResource(R.string.langue), if (reglages.langue == "en") "English" else "Français", onClick = onLangue)
                Separateur()
                LigneMenu(Icons.Filled.Palette, stringResource(R.string.apparence), stringResource(nomPalette(reglages.palette)), onClick = onApparence)
            }

            TitreSection(stringResource(R.string.notifications))
            CarteBlanche {
                LigneMenu(Icons.Filled.NotificationsActive, stringResource(R.string.rappels_cotisation)) {
                    Switch(checked = reglages.rappels, onCheckedChange = { actif -> if (actif) avecPermission { onRappels(true) } else onRappels(false) })
                }
                Separateur()
                LigneMenu(Icons.Filled.Mail, stringResource(R.string.messages_notif)) {
                    Switch(checked = reglages.messages, onCheckedChange = { actif -> if (actif) avecPermission { onMessages(true) } else onMessages(false) })
                }
                Separateur()
                LigneMenu(Icons.Filled.Star, stringResource(R.string.nouveautes)) {
                    Switch(checked = reglages.nouveautes, onCheckedChange = onNouveautes)
                }
                Separateur()
                LigneMenu(Icons.Filled.NotificationsActive, stringResource(R.string.tester_rappel), onClick = { avecPermission(onTesterRappel) })
            }

            TitreSection(stringResource(R.string.securite))
            CarteBlanche {
                LigneMenu(Icons.Filled.Fingerprint, stringResource(R.string.empreinte_visage)) {
                    Switch(checked = reglages.verrouEmpreinte && empreinteDisponible, onCheckedChange = onVerrou, enabled = empreinteDisponible)
                }
                Separateur()
                LigneMenu(Icons.Filled.Key, stringResource(R.string.changer_mot_de_passe), onClick = { motDePasse = true })
            }

            TitreSection(stringResource(R.string.recevoir_paiements))
            CarteBlanche {
                val moyen = moyenParCode(profil?.moyenPaiement)
                LigneMenu(
                    Icons.Filled.AccountBalanceWallet, stringResource(R.string.moyen_reception),
                    moyen?.nom ?: stringResource(R.string.non_renseigne), onClick = { reception = true }
                )
            }

            CarteBlanche {
                LigneMenu(Icons.Filled.Lightbulb, stringResource(R.string.comment_ca_marche), onClick = onGuide)
                Separateur()
                LigneMenu(Icons.Filled.Info, stringResource(R.string.a_propos), "v1.0", onClick = { aPropos = true })
            }
            if (!empreinteDisponible) {
                Text(stringResource(R.string.empreinte_indisponible), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (choisirPays) {
        SelecteurPays(profil?.pays, onChoisir = { onChangerPays(it); choisirPays = false }, onFermer = { choisirPays = false })
    }
    if (motDePasse) {
        var ancien by remember { mutableStateOf("") }
        var nouveau by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { motDePasse = false },
            title = { Text(stringResource(R.string.changer_mot_de_passe)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChampRonde(ancien, { ancien = it }, stringResource(R.string.mot_de_passe_actuel), Icons.Filled.Key, estMotDePasse = true)
                    ChampRonde(nouveau, { nouveau = it }, stringResource(R.string.nouveau_mot_de_passe), Icons.Filled.Key, estMotDePasse = true)
                }
            },
            confirmButton = { TextButton(onClick = { onChangerMotDePasse(ancien, nouveau); motDePasse = false }) { Text(stringResource(R.string.changer)) } },
            dismissButton = { TextButton(onClick = { motDePasse = false }) { Text(stringResource(R.string.annuler)) } }
        )
    }
    if (reception) {
        DialogueReception(
            codePays = profil?.pays,
            moyenActuel = profil?.moyenPaiement,
            identifiantActuel = profil?.identifiantPaiement.orEmpty(),
            courrielCompte = profil?.courriel.orEmpty(),
            onValider = { moyen, identifiant -> onChangerReception(moyen, identifiant); reception = false },
            onFermer = { reception = false }
        )
    }
    if (aPropos) {
        AlertDialog(
            onDismissRequest = { aPropos = false },
            title = { Text(stringResource(R.string.a_propos)) },
            text = { Text(stringResource(R.string.a_propos_texte)) },
            confirmButton = { TextButton(onClick = { aPropos = false }) { Text(stringResource(R.string.ok)) } }
        )
    }
}

/* ================================================================
 * ECRAN LANGUE (maquette) : francais et anglais
 * ================================================================ */
@Composable
fun LangueEcran(langue: String, onChoisir: (String) -> Unit, onRetour: () -> Unit) {
    val langues = listOf(
        Triple("fr", "Français", stringResource(R.string.langue_francais)),
        Triple("en", "English", stringResource(R.string.langue_anglais))
    )
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BarreHaut(stringResource(R.string.langue), onRetour, sousTitre = stringResource(R.string.langue_sous))
        CarteBlanche {
            langues.forEachIndexed { index, (code, nom, traduction) ->
                if (index > 0) Separateur()
                Row(
                    Modifier.fillMaxWidth().clickable { onChoisir(code) }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CodePaysPastille(code.uppercase(Locale.ROOT))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(nom, style = MaterialTheme.typography.titleSmall)
                        Text(traduction, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (code == langue) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/* ================================================================
 * ECRAN APPARENCE (maquette) : 4 palettes et le mode
 * ================================================================ */
@Composable
fun ApparenceEcran(reglages: Reglages, onPalette: (String) -> Unit, onMode: (String) -> Unit, onRetour: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BarreHaut(stringResource(R.string.apparence), onRetour, sousTitre = stringResource(R.string.apparence_sous))
        CarteBlanche {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.theme).uppercase(Locale.getDefault()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PALETTES.chunked(2).forEach { ligne ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ligne.forEach { palette ->
                            val actif = reglages.palette == palette.code
                            Surface(
                                onClick = { onPalette(palette.code) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (actif) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(if (actif) 1.5.dp else 1.dp, if (actif) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(28.dp).clip(CircleShape).background(palette.principale))
                                    Spacer(Modifier.width(10.dp))
                                    Text(stringResource(nomPalette(palette.code)), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
        CarteBlanche {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.mode).uppercase(Locale.getDefault()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)).padding(4.dp)
                ) {
                    listOf("clair" to R.string.mode_clair, "auto" to R.string.mode_auto, "sombre" to R.string.mode_sombre).forEach { (code, libelle) ->
                        val actif = reglages.mode == code
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (actif) MaterialTheme.colorScheme.surface else Color.Transparent)
                                .then(if (actif) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)) else Modifier)
                                .clickable { onMode(code) }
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
            }
        }
    }
}

/**
 * Fenetre "Recevoir mes paiements" : on choisit un moyen parmi ceux
 * du pays (ex. Orange Money, Wave, MTN MoMo, Interac, Wero), puis
 * l'identifiant demande (numero de telephone ou courriel).
 */
@Composable
private fun DialogueReception(
    codePays: String?,
    moyenActuel: String?,
    identifiantActuel: String,
    courrielCompte: String,
    onValider: (String, String) -> Unit,
    onFermer: () -> Unit
) {
    val moyens = moyensDuPays(codePays)
    fun identifiantPour(m: MoyenPaiement): String = when {
        m.code == moyenActuel -> identifiantActuel
        m.type == TypeIdentifiant.COURRIEL -> courrielCompte
        else -> ""
    }
    var choix by rememberSaveable { mutableStateOf(moyenActuel?.takeIf { code -> moyens.any { it.code == code } } ?: moyens.first().code) }
    val moyen = moyenParCode(choix) ?: moyens.first()
    var identifiant by rememberSaveable { mutableStateOf(identifiantPour(moyen)) }

    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text(stringResource(R.string.recevoir_paiements)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.recevoir_explication), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.moyens_du_pays, paysParCode(codePays).nom()), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    moyens.forEach { m ->
                        FilterChip(
                            selected = choix == m.code,
                            onClick = { choix = m.code; identifiant = identifiantPour(m) },
                            label = { Text(m.nom) }
                        )
                    }
                }
                val (libelle, clavier, icone) = when (moyen.type) {
                    TypeIdentifiant.COURRIEL -> Triple(R.string.identifiant_courriel, KeyboardType.Email, Icons.Filled.Email)
                    TypeIdentifiant.TELEPHONE -> Triple(R.string.identifiant_telephone, KeyboardType.Phone, Icons.Filled.PhoneAndroid)
                    TypeIdentifiant.TEXTE -> Triple(R.string.identifiant_texte, KeyboardType.Text, Icons.Filled.AccountBalance)
                }
                ChampRonde(identifiant, { identifiant = it }, stringResource(libelle), icone, typeClavier = clavier)
                Text(stringResource(R.string.changer_pays_moyens), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { onValider(moyen.code, identifiant) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onFermer) { Text(stringResource(R.string.annuler)) } }
    )
}
