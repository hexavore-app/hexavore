package app.hexavore.data.diary

import app.hexavore.core.testing.firstAfter
import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntryId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FoodEntry
import app.hexavore.domain.diary.MealMoment
import app.hexavore.domain.food.FoodCitations
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.nutrition.Macros
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * Ce que les deux journaux doivent tenir, joué sur `InMemoryDiaryRepository` et
 * `RoomDiaryRepository`. La règle du plat vidé est dans `DeleteEntry`, éprouvée dans
 * `:domain`.
 */
abstract class DiaryContract {
    /**
     * Le journal sous test, vide, et ce qui s'y adosse ([FoodCitations]) : un seul
     * stockage, pour éprouver le lien.
     */
    protected abstract fun open(): OpenJournal

    /** Le journal seul, pour les cas qui ne regardent pas les citations. */
    protected fun journal(): DiaryRepository = open().diary

    /**
     * Un journal ouvert : le port, son compteur, et de quoi faire exister une fiche.
     */
    protected class OpenJournal(
        val diary: DiaryRepository,
        val citations: FoodCitations,
        /**
         * Fait exister la fiche citée : Room l'exige (clé étrangère), le faux n'a rien à
         * faire.
         */
        val givenFood: suspend (FoodId) -> Unit,
    )

    // --- Lire une journée -------------------------------------------------------

    @Test
    fun `une journee sans saisie rend une liste vide`() = runBlocking {
        // Un jour vide n'a pas de plat.
        assertEquals(emptyList<Dish>(), journal().observeDay(LUNDI).first())
    }

    @Test
    fun `une journee ne rend que ses propres plats`() = runBlocking {
        val diary = journal()
        diary.save(petitDejeuner(LUNDI))
        diary.save(petitDejeuner(MARDI, plat = AUTRE_PLAT))

        assertEquals(listOf(PLAT), diary.observeDay(LUNDI).first().map { it.id })
    }

    @Test
    fun `les plats sortent du plus ancien au plus recent`() = runBlocking {
        // L'ordre d'affichage n'est pas celui d'ecriture.
        val diary = journal()
        diary.save(petitDejeuner(LUNDI, plat = AUTRE_PLAT, loggedAt = SOIR))
        diary.save(petitDejeuner(LUNDI))

        assertEquals(listOf(PLAT, AUTRE_PLAT), diary.observeDay(LUNDI).first().map { it.id })
    }

    @Test
    fun `un plat se relit avec ses lignes`() = runBlocking {
        val diary = journal()
        val plat = petitDejeuner(LUNDI)

        diary.save(plat)

        assertEquals(plat, diary.dish(PLAT))
    }

    @Test
    fun `un plat inconnu ne se relit pas`() = runBlocking {
        assertNull(journal().dish(DishId("jamais-ecrit")))
    }

    // --- Ce que les valeurs deviennent ------------------------------------------

    @Test
    fun `une valeur inconnue le reste, elle ne devient jamais zero`() = runBlocking {
        // Inconnu reste inconnu.
        val diary = journal()

        diary.save(petitDejeuner(LUNDI))

        val ligne = diary.dish(PLAT)!!.entries.first { it.id == SANS_FIBRES }
        assertNull("les fibres inconnues sont devenues un chiffre", ligne.macros.fiber)
        assertEquals(0.0, ligne.macros.sugars!!, 0.0)
    }

    @Test
    fun `les six valeurs d une ligne survivent a l aller-retour`() = runBlocking {
        val diary = journal()
        val attendu = petitDejeuner(LUNDI).entries.first { it.id == LIGNE }

        diary.save(petitDejeuner(LUNDI))

        assertEquals(attendu, diary.dish(PLAT)!!.entries.first { it.id == LIGNE })
    }

    // --- Écrire -----------------------------------------------------------------

    @Test
    fun `reecrire un plat remplace entierement ses lignes`() = runBlocking {
        // Une ligne retiree disparait.
        val diary = journal()
        diary.save(petitDejeuner(LUNDI))

        diary.save(petitDejeuner(LUNDI).let { it.copy(entries = it.entries.take(1)) })

        assertEquals(listOf(LIGNE), diary.dish(PLAT)!!.entries.map { it.id })
    }

    @Test
    fun `reecrire un plat ne touche pas les autres`() = runBlocking {
        val diary = journal()
        diary.save(petitDejeuner(LUNDI))
        diary.save(petitDejeuner(LUNDI, plat = AUTRE_PLAT, loggedAt = SOIR))

        diary.save(petitDejeuner(LUNDI).let { it.copy(entries = it.entries.take(1)) })

        assertEquals(DEUX_LIGNES, diary.dish(AUTRE_PLAT)!!.entries.size)
    }

    @Test
    fun `le titre et le moment d un plat se relisent tels quels`() = runBlocking {
        val diary = journal()

        diary.save(petitDejeuner(LUNDI, title = "Poke bowl", moment = MealMoment.DINNER))

        val relu = diary.dish(PLAT)!!
        assertEquals("Poke bowl", relu.title)
        assertEquals(MealMoment.DINNER, relu.moment)
    }

    @Test
    fun `un plat sans titre ni moment les relit nuls`() = runBlocking {
        // Pas de moment par defaut.
        val diary = journal()

        diary.save(petitDejeuner(LUNDI))

        val relu = diary.dish(PLAT)!!
        assertNull(relu.title)
        assertNull(relu.moment)
    }

    @Test
    fun `la source et la date d un plat se relisent telles quelles`() = runBlocking {
        // La source ne change jamais.
        val diary = journal()

        diary.save(petitDejeuner(LUNDI, source = EntrySource.PHOTO_AI))

        val relu = diary.dish(PLAT)!!
        assertEquals(EntrySource.PHOTO_AI, relu.source)
        assertEquals(LUNDI, relu.date)
    }

    @Test
    fun `les lignes relues sont rattachees a leur plat`() = runBlocking {
        // `dishId` doit correspondre au plat porteur : seule une ligne coherente se relit
        // pareil des deux cotes.
        val diary = journal()
        diary.save(petitDejeuner(LUNDI))
        diary.save(petitDejeuner(LUNDI, plat = AUTRE_PLAT, loggedAt = SOIR))

        val plats = diary.observeDay(LUNDI).first()

        assertTrue(
            "une ligne a change de plat en passant par le port",
            plats.all { plat -> plat.entries.all { it.dishId == plat.id } },
        )
    }

    // --- Supprimer --------------------------------------------------------------

    @Test
    fun `supprimer un plat emporte ses lignes`() = runBlocking {
        // Les lignes partent avec leur plat.
        val diary = journal()
        diary.save(petitDejeuner(LUNDI))

        diary.deleteDish(PLAT)

        assertNull(diary.dish(PLAT))
        assertTrue(diary.observeDay(LUNDI).first().isEmpty())
    }

    @Test
    fun `supprimer un plat inconnu ne fait rien`() = runBlocking {
        val diary = journal()
        diary.save(petitDejeuner(LUNDI))

        diary.deleteDish(DishId("jamais-ecrit"))

        assertEquals(DEUX_LIGNES, diary.dish(PLAT)!!.entries.size)
    }

    // --- Les flux se démentent --------------------------------------------------

    @Test
    fun `la journee se dement apres une ecriture`() = runBlocking {
        val diary = journal()

        val apres = diary.observeDay(LUNDI).firstAfter(
            write = { diary.save(petitDejeuner(LUNDI)) },
            matching = { it.isNotEmpty() },
        )

        assertEquals(listOf(PLAT), apres.map { it.id })
    }

    @Test
    fun `la journee se dement apres une suppression`() = runBlocking {
        val diary = journal()
        diary.save(petitDejeuner(LUNDI))

        val apres = diary.observeDay(LUNDI).firstAfter(
            write = { diary.deleteDish(PLAT) },
            matching = { it.isEmpty() },
        )

        assertTrue(apres.isEmpty())
    }

    @Test
    fun `la journee se dement quand un plat perd une ligne`() = runBlocking {
        // Retirer une ligne change le contenu, et le flux le dit.
        val diary = journal()
        val plat = petitDejeuner(LUNDI)
        diary.save(plat)

        val apres = diary.observeDay(LUNDI).firstAfter(
            write = { diary.save(plat.copy(entries = plat.entries.filterNot { it.id == SANS_FIBRES })) },
            matching = { jour -> jour.firstOrNull()?.entries?.size == 1 },
        )

        assertEquals(listOf(LIGNE), apres.single().entries.map { it.id })
    }

    // --- Outillage --------------------------------------------------------------

    /**
     * Deux lignes, dont une sans fibres. Le plat se construit entier : un `copy(id = …)`
     * laisserait `FoodEntry.dishId` incohérent, accepté par le faux et refusé par Room.
     */
    // --- Combien d'entrées citent une fiche -------------------------------------

    @Test
    fun `noter un plat fait monter le compte`() = runBlocking {
        // Le compte suit le journal.
        val ouvert = open()
        ouvert.givenFood(PAIN_COMPLET)

        ouvert.diary.save(repasCitant(LUNDI, listOf(PAIN_COMPLET)))

        assertEquals(1, ouvert.citations.count(PAIN_COMPLET))
    }

    @Test
    fun `deux lignes du meme repas comptent deux`() = runBlocking {
        // Des entrees, pas des plats.
        val ouvert = open()
        ouvert.givenFood(PAIN_COMPLET)

        ouvert.diary.save(repasCitant(LUNDI, listOf(PAIN_COMPLET, PAIN_COMPLET)))

        assertEquals(DEUX_LIGNES, ouvert.citations.count(PAIN_COMPLET))
    }

    @Test
    fun `une ligne qui cite une autre fiche ne compte pas`() = runBlocking {
        val ouvert = open()
        ouvert.givenFood(PAIN_COMPLET)
        ouvert.givenFood(SAUCE_TOMATE)

        ouvert.diary.save(repasCitant(LUNDI, listOf(SAUCE_TOMATE)))

        assertEquals(0, ouvert.citations.count(PAIN_COMPLET))
    }

    @Test
    fun `supprimer le plat fait redescendre le compte`() = runBlocking {
        // Le compte se relit a chaque fois.
        val ouvert = open()
        ouvert.givenFood(PAIN_COMPLET)
        ouvert.diary.save(repasCitant(LUNDI, listOf(PAIN_COMPLET)))
        assertEquals(1, ouvert.citations.count(PAIN_COMPLET))

        ouvert.diary.deleteDish(PLAT)

        assertEquals(0, ouvert.citations.count(PAIN_COMPLET))
    }

    /**
     * Un repas dont chaque ligne cite la fiche donnée. Une liste : une `value class` ne
     * peut pas être variadique.
     */
    private fun repasCitant(date: LocalDate, cites: List<FoodId>) = Dish(
        id = PLAT,
        date = date,
        source = EntrySource.MANUAL,
        loggedAt = MATIN,
        entries = cites.mapIndexed { rang, fiche ->
            FoodEntry(
                id = EntryId("${PLAT.value}-ligne$rang"),
                dishId = PLAT,
                foodId = fiche,
                displayName = "Ligne $rang",
                quantity = 100.0,
                unit = "g",
                grams = 100.0,
                macros = Macros(kcal = 100.0, protein = 1.0, carbs = 1.0, sugars = 1.0, fat = 1.0, fiber = 1.0),
            )
        },
    )

    private fun petitDejeuner(
        date: LocalDate,
        plat: DishId = PLAT,
        loggedAt: Instant = MATIN,
        source: EntrySource = EntrySource.MANUAL,
        title: String? = null,
        moment: MealMoment? = null,
    ) = Dish(
        id = plat,
        date = date,
        source = source,
        loggedAt = loggedAt,
        title = title,
        moment = moment,
        entries = listOf(
            FoodEntry(
                id = EntryId("${plat.value}$PAIN"),
                dishId = plat,
                displayName = "Pain complet",
                quantity = 80.0,
                unit = "g",
                grams = 80.0,
                macros = Macros(kcal = 198.0, protein = 7.8, carbs = 36.0, sugars = 2.1, fat = 1.6, fiber = 5.4),
            ),
            FoodEntry(
                id = EntryId("${plat.value}$SAUCE"),
                dishId = plat,
                displayName = "Sauce tomate cuisinee",
                quantity = 60.0,
                unit = "g",
                grams = 60.0,
                // Sucres a zero, fibres inconnues.
                macros = Macros(kcal = 41.0, protein = 1.0, carbs = 5.4, sugars = 0.0, fat = 1.6, fiber = null),
            ),
        ),
    )

    protected companion object {
        val LUNDI: LocalDate = LocalDate.of(2026, 8, 10)
        val MARDI: LocalDate = LocalDate.of(2026, 8, 11)

        val MATIN: Instant = Instant.parse("2026-08-10T08:00:00Z")
        val SOIR: Instant = Instant.parse("2026-08-10T20:00:00Z")

        val PLAT = DishId("plat-matin")
        val AUTRE_PLAT = DishId("plat-soir")

        // Les identifiants de ligne derivent de celui du plat.
        const val PAIN = "-pain"
        const val SAUCE = "-sauce"
        val LIGNE = EntryId("${PLAT.value}$PAIN")
        val SANS_FIBRES = EntryId("${PLAT.value}$SAUCE")

        val PAIN_COMPLET = FoodId("fiche-pain-complet")
        val SAUCE_TOMATE = FoodId("fiche-sauce-tomate")

        const val DEUX_LIGNES = 2
    }
}
