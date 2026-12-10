package app.hexavore.domain.food

import app.hexavore.domain.diary.DraftLine
import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.nutrition.NutrientValues
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Le nom sous lequel une fiche se montre ([Food.displayName]), et celui qu'elle garde. */
class FoodDisplayNameTest {
    @Test
    fun `le titre court l emporte quand la fiche en a un`() {
        assertEquals("Cuisse de poulet rotie", POULET.displayName)
    }

    @Test
    fun `sans titre court, c est le libelle qui s affiche`() {
        // Le cas normal pour une grande part de la table.
        assertEquals(POULET.name, POULET.copy(shortName = null).displayName)
    }

    @Test
    fun `le libelle d origine ne bouge jamais`() {
        // Le libelle relie la fiche a sa source et sert a la recherche.
        assertEquals("Poulet, cuisse, viande rotie/cuite au four", POULET.name)
    }

    @Test
    fun `une ligne neuve prend le titre court`() {
        // C'est ce nom que le journal fige.
        val ligne = DraftLine.of(DraftLineId("l1"), POULET)

        assertEquals("Cuisse de poulet rotie", ligne.name)
    }

    @Test
    fun `une ligne neuve garde la fiche, donc le libelle reste atteignable`() {
        // Le libelle distingue deux preparations du meme aliment.
        val ligne = DraftLine.of(DraftLineId("l1"), POULET)

        assertEquals(POULET.name, ligne.food?.name)
    }

    private companion object {
        val POULET = Food(
            id = FoodId("f-poulet"),
            source = FoodSource.CIQUAL,
            sourceRef = "36006",
            name = "Poulet, cuisse, viande rotie/cuite au four",
            shortName = "Cuisse de poulet rotie",
            per100g = NutrientValues(kcal = 185.0, protein = 27.0),
        )
    }
}
