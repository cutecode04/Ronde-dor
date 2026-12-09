package com.bernadine.rondedor

import com.bernadine.rondedor.data.DEVISE_UNIQUE
import com.bernadine.rondedor.data.LISTE_PAYS
import com.bernadine.rondedor.data.moyenParCode
import com.bernadine.rondedor.data.moyensDuPays
import com.bernadine.rondedor.data.paysParCode
import com.bernadine.rondedor.ui.dateCourte
import com.bernadine.rondedor.ui.formaterMontant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale

/*
 * Tests unitaires (JUnit) de la logique qui ne depend pas d'Android :
 * pays et devises, moyens de paiement, formatage des montants et des dates.
 * Lancer : clic droit sur ce fichier > Run 'RegleMetierTest'.
 */
class RegleMetierTest {

    private lateinit var localeAvant: Locale

    @Before
    fun preparer() {
        // Les resultats dependent de la langue : on fixe le francais canadien
        localeAvant = Locale.getDefault()
        Locale.setDefault(Locale.CANADA_FRENCH)
    }

    @After
    fun nettoyer() = Locale.setDefault(localeAvant)

    /** Garde seulement les chiffres (les espaces varient selon la version de Java). */
    private fun chiffres(texte: String) = texte.filter { it.isDigit() }

    // ---------- Pays ----------

    @Test
    fun paysInconnu_donneLeCongoParDefaut() {
        // Version Congo : le pays par defaut est le Congo-Brazzaville
        assertEquals("CG", paysParCode(null).code)
        assertEquals("CG", paysParCode("ZZ").code)
    }

    @Test
    fun versionCongo_unSeulPaysPropose() {
        assertEquals(listOf("CG"), LISTE_PAYS.map { it.code })
    }

    @Test
    fun versionCongo_deviseUniqueFcfa() {
        assertEquals("FCFA", DEVISE_UNIQUE)
    }

    @Test
    fun congoBrazzaville_utiliseLeFrancCfa() {
        val congo = paysParCode("CG")
        assertEquals("FCFA", congo.devise)
        assertEquals("+242", congo.indicatif)
    }

    @Test
    fun listeDesPays_sansDoublon() {
        val codes = LISTE_PAYS.map { it.code }
        assertEquals(codes.size, codes.toSet().size)
    }

    // ---------- Moyens de paiement ----------

    @Test
    fun congo_proposeLeMobileMoneyMaisPasInterac() {
        val codes = moyensDuPays("CG").map { it.code }
        assertTrue("mtn_momo" in codes)
        assertTrue("airtel_money" in codes)
        assertFalse("interac" in codes)
    }

    @Test
    fun congo_seulementMtnEtAirtel() {
        assertEquals(listOf("mtn_momo", "airtel_money"), moyensDuPays("CG").map { it.code })
    }

    @Test
    fun moyenInconnu_donneNull() {
        assertNull(moyenParCode("inconnu"))
        assertNull(moyenParCode(null))
    }

    // ---------- Formatage ----------

    @Test
    fun francCfa_sansDecimales() {
        // 100 000 FCFA, stocke en "cents" (x 100)
        assertEquals("100000", chiffres(formaterMontant(10_000_000L, "XAF")))
    }

    @Test
    fun dollarCanadien_deuxDecimales() {
        val texte = formaterMontant(23_483L, "CAD")
        assertEquals("23483", chiffres(texte))
        assertTrue(texte.contains("234,83"))
    }

    @Test
    fun deviseInconnue_neFaitPasPlanter() {
        assertTrue(formaterMontant(1_000L, "???").isNotBlank())
    }

    @Test
    fun dateCourte_enFrancais() {
        val texte = dateCourte("2026-12-07")
        assertTrue(texte.startsWith("7"))
        assertTrue(texte.contains("déc"))
    }

    @Test
    fun dateInvalide_estRendueTelleQuelle() {
        assertEquals("pas une date", dateCourte("pas une date"))
    }
}
