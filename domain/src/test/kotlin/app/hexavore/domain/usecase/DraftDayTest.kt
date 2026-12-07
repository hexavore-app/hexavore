package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryFavoriteDishes
import app.hexavore.core.testing.InMemoryFoodCatalog
import app.hexavore.core.testing.InMemorySelectedDay
import app.hexavore.core.testing.SequentialIdGenerator
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FavoriteComponent
import app.hexavore.domain.diary.FavoriteDish
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.diary.QuantityUnit
import app.hexavore.domain.nutrition.NutrientValues
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Le jour sur lequel un brouillon s'écrit : celui de l'accueil, par un port. Éprouvé sur
 * chaque origine, pas seulement sur [CreateDraft].
 */
class DraftDayTest {
    private val selected = InMemorySelectedDay(today = AUJOURD_HUI)

    @Test
    fun `sans jour choisi, un brouillon est date d aujourd hui`() {
        assertEquals(AUJOURD_HUI, create()(EntrySource.MANUAL).date)
    }

    @Test
    fun `un jour passe choisi date le brouillon de ce jour-la`() {
        selected.select(MARDI)

        assertEquals(MARDI, create()(EntrySource.MANUAL).date)
    }

    @Test
    fun `revenir a aujourd hui redate les brouillons suivants`() {
        selected.select(MARDI)
        selected.select(null)

        assertEquals(AUJOURD_HUI, create()(EntrySource.MANUAL).date)
    }

    @Test
    fun `choisir aujourd hui range null, et non la date du jour`() {
        selected.select(AUJOURD_HUI)

        assertEquals(null, selected.current())
    }

    @Test
    fun `un brouillon de plusieurs lignes suit le meme jour`() {
        // Une photo pour rattraper hier va sur hier.
        selected.select(MARDI)

        assertEquals(MARDI, create()(EntrySource.PHOTO_AI, emptyList()).date)
    }

    @Test
    fun `un favori rejoue s ecrit sur le jour regarde`() = runTest {
        // Un favori rejoue depuis la veille va sur la veille.
        selected.select(MARDI)

        assertEquals(MARDI, favori().date)
    }

    @Test
    fun `sans jour choisi, un favori rejoue est date d aujourd hui`() = runTest {
        assertEquals(AUJOURD_HUI, favori().date)
    }

    /** Un favori d'une ligne, rejoué par la porte même que l'écran ouvre. */
    private suspend fun favori(): EntryDraft {
        val favoris = InMemoryFavoriteDishes(
            initial = listOf(
                FavoriteDish(
                    id = SALADE,
                    name = "Salade",
                    components = listOf(
                        FavoriteComponent(
                            name = "Laitue",
                            quantity = 100.0,
                            unit = QuantityUnit.Gram,
                            grams = 100.0,
                            values = NutrientValues(kcal = 15.0),
                        ),
                    ),
                ),
            ),
        )
        val rejeu = GetFavoriteDraft(favoris, InMemoryFoodCatalog(), create(), SequentialIdGenerator("f"))
        return requireNotNull(rejeu(SALADE))
    }

    private fun create() = CreateDraft(FixedClock.atNoon(AUJOURD_HUI), SequentialIdGenerator("l"), selected)

    private companion object {
        val AUJOURD_HUI: LocalDate = LocalDate.of(2026, 8, 23)
        val MARDI: LocalDate = LocalDate.of(2026, 8, 18)
        val SALADE = FavoriteDishId("favori-salade")
    }
}
