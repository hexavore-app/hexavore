package app.hexavore.domain.usecase

import app.hexavore.core.testing.InMemoryFoodCatalog
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.nutrition.NutrientValues
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Ce que le catalogue propose au modèle. Aucun choix n'est vérifié, car choisir est son
 * travail : seulement la présentation.
 */
class LookUpCandidatesTest {
    @Test
    fun `chaque libelle recoit sa liste, dans l ordre`() = runTest {
        // Chaque groupe porte son libelle.
        val outil = outil(fiche("abricot", "Abricot, pulpe, cru"), fiche("semoule", "Semoule de blé dur, cuite"))

        val groupes = outil.candidatesFor(listOf("abricot", "semoule"))

        assertEquals(listOf("abricot", "semoule"), groupes.map { it.label })
    }

    @Test
    fun `un libelle sans candidat rend une liste vide`() = runTest {
        // Une liste vide est une reponse.
        val groupes = outil().candidatesFor(listOf("coriandre"))

        assertEquals(emptyList<Any>(), groupes.single().candidates)
    }

    @Test
    fun `une fiche sans reference n est pas proposee`() = runTest {
        // Sans reference, pas de choix possible.
        val outil = outil(fiche(reference = null, name = "Ma recette de grand-mere"))

        assertEquals(emptyList<Any>(), outil.candidatesFor(listOf("recette")).single().candidates)
    }

    @Test
    fun `le candidat porte sa fiche entiere`() = runTest {
        // La fiche est deja la quand le modele repond.
        val fiche = fiche("abricot", "Abricot, pulpe, cru")

        val candidat = outil(fiche).candidatesFor(listOf("abricot")).single().candidates.single()

        assertEquals(fiche.id, candidat.food.id)
        assertEquals("abricot", candidat.reference)
        assertEquals(fiche.name, candidat.name)
    }

    @Test
    fun `un pluriel se rattrape au singulier`() = runTest {
        // Le brut d'abord, comme la resolution interne.
        val candidats = outil(fiche("carotte", "Carotte, cuite"))
            .candidatesFor(listOf("carottes"))
            .single()
            .candidates

        assertTrue(candidats.isNotEmpty(), "« carottes » doit retrouver « carotte »")
    }

    @Test
    fun `la liste est bornee a six candidats`() = runTest {
        // Chaque candidat coute des jetons.
        val fiches = List(12) { fiche("pain-$it", "Pain numero $it") }

        val candidats = outil(*fiches.toTypedArray()).candidatesFor(listOf("pain")).single().candidates

        assertEquals(6, candidats.size, "or ${candidats.size} candidats")
    }

    private fun outil(vararg fiches: Food) = LookUpCandidates(InMemoryFoodCatalog(initial = fiches.toList()), FRANCAIS)

    private fun fiche(reference: String?, name: String) = Food(
        id = FoodId("id-${reference ?: name}"),
        source = FoodSource.CIQUAL,
        sourceRef = reference,
        name = name,
        per100g = NutrientValues(kcal = 48.0, protein = 0.9, carbs = 9.0, sugars = 8.6, fat = 0.3, fiber = 2.0),
    )
}
