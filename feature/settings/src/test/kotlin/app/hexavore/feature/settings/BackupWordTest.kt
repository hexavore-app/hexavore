package app.hexavore.feature.settings

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Le verrou de l'effacement (un mot à écrire) et sa tolérance, et le nom du fichier
 * exporté.
 */
class BackupWordTest {
    @Test
    fun `le mot exact ouvre le bouton`() {
        assertTrue("SUPPRIMER".matches(MOT))
    }

    @Test
    fun `la casse ne compte pas`() {
        // La casse ne compte pas.
        assertTrue("supprimer".matches(MOT))
        assertTrue("Supprimer".matches(MOT))
    }

    @Test
    fun `les espaces de bord ne comptent pas`() {
        // La correction automatique d'Android ajoute volontiers une espace finale.
        assertTrue(" SUPPRIMER ".matches(MOT))
    }

    @Test
    fun `un autre mot n ouvre rien`() {
        assertFalse("EFFACER".matches(MOT))
        assertFalse("SUPPRIME".matches(MOT))
    }

    @Test
    fun `un mot vide n ouvre rien`() {
        // Le champ vide a l'ouverture ne deverrouille pas.
        assertFalse("".matches(MOT))
        assertFalse("   ".matches(MOT))
    }

    @Test
    fun `un mot qui contient le mot n ouvre rien`() {
        // Une egalite, pas une inclusion.
        assertFalse("JE VEUX SUPPRIMER".matches(MOT))
    }

    @Test
    fun `le nom propose porte le jour`() {
        // La date du jour.
        assertTrue(backupFileName(LocalDate.of(2026, 8, 24)).contains("2026-08-24"))
    }

    @Test
    fun `le nom propose dit ce que le fichier est`() {
        // L'extension `.zip`, sans quoi on renomme le fichier.
        assertTrue(backupFileName(LocalDate.of(2026, 8, 24)).endsWith(".zip"))
    }

    private companion object {
        const val MOT = "SUPPRIMER"
    }
}
