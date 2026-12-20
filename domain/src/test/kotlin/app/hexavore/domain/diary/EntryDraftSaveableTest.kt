package app.hexavore.domain.diary

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Une saisie ne s'enregistre que si chacune de ses lignes l'est. */
class EntryDraftSaveableTest {
    @Test
    fun `un plat neuf dont toutes les lignes sont completes s'enregistre`() {
        assertTrue(brouillon(ligne("riz")).saveable)
    }

    @Test
    fun `un plat qu'on modifie dont toutes les lignes sont completes s'enregistre`() {
        assertTrue(brouillon(ligne("riz"), dishId = DishId("plat-1")).saveable)
    }

    @Test
    fun `une ligne sans quantite bloque l'enregistrement d'un plat neuf`() {
        assertFalse(brouillon(ligne("riz"), ligne("pain", quantite = null)).saveable)
    }

    @Test
    fun `une ligne sans calories bloque l'enregistrement d'un plat qu'on modifie`() {
        assertFalse(brouillon(ligne("riz", kcal = null), dishId = DishId("plat-1")).saveable)
    }

    @Test
    fun `une quantite a zero ne compte pas comme complete`() {
        assertFalse(brouillon(ligne("riz", quantite = 0.0)).saveable)
    }
}
