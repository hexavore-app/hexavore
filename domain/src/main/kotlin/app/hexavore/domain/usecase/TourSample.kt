package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntryId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FoodEntry
import app.hexavore.domain.nutrition.Macros
import app.hexavore.domain.time.Clock

/**
 * La journée d'exemple du tour guidé : trois plats écrits dans le **vrai** journal, pour
 * que l'accueil montre une journée notée sans doubler ses chemins de lecture.
 * [HideTourSample] les reprend ; leurs identifiants fixes permettent de les retrouver après
 * une fermeture en plein tour.
 */
class ShowTourSample(private val diary: DiaryRepository, private val clock: Clock) {
    suspend operator fun invoke() {
        val today = clock.today()
        val now = clock.now()

        TOUR_DISHES.forEach { modele ->
            val id = DishId(modele.id)
            diary.save(
                Dish(
                    id = id,
                    date = today,
                    source = modele.source,
                    // Une minute entre les plats, pour un ordre stable.
                    loggedAt = now.plusSeconds(modele.rank * SECONDS_APART),
                    title = modele.title,
                    entries = modele.lines.mapIndexed { index, ligne ->
                        FoodEntry(
                            id = EntryId("${modele.id}-$index"),
                            dishId = id,
                            displayName = ligne.name,
                            quantity = ligne.grams,
                            unit = "g",
                            grams = ligne.grams,
                            macros = ligne.macros,
                        )
                    },
                ),
            )
        }
    }
}

/**
 * Reprend ce que [ShowTourSample] a posé, à la fin du tour et au lancement suivant. Sûr à
 * répéter.
 */
class HideTourSample(private val diary: DiaryRepository) {
    suspend operator fun invoke() {
        TOUR_DISHES.forEach { diary.deleteDish(DishId(it.id)) }
    }
}

/**
 * Un plat du tour ? La progression les ignore, sans quoi elle figerait des paliers que
 * personne n'a gagnés.
 */
internal fun Dish.isTourSample(): Boolean = id.value in TOUR_DISH_IDS

/** Un plat du tour, et ce qu'il montre. */
private class TourDish(
    val id: String,
    val rank: Long,
    val title: String,
    val source: EntrySource,
    val lines: List<TourLine>,
)

private class TourLine(val name: String, val grams: Double, val macros: Macros)

/**
 * Trois plats, une source chacun (photo, description, recherche) : les trois pastilles de
 * provenance s'affichent. Chiffres plausibles, libellés non traduits.
 */
private val TOUR_DISHES = listOf(
    TourDish(
        id = "tour-1",
        rank = 0,
        title = "Porridge",
        source = EntrySource.TEXT_AI,
        lines = listOf(
            TourLine(
                "Flocons d'avoine",
                60.0,
                Macros(kcal = 225.0, protein = 8.0, carbs = 36.0, sugars = 1.0, fat = 4.0, fiber = 6.0),
            ),
            TourLine(
                "Lait demi-écrémé",
                200.0,
                Macros(kcal = 94.0, protein = 7.0, carbs = 10.0, sugars = 10.0, fat = 3.0, fiber = 0.0),
            ),
        ),
    ),
    TourDish(
        id = "tour-2",
        rank = 1,
        title = "Poke bowl",
        source = EntrySource.PHOTO_AI,
        lines = listOf(
            TourLine(
                "Riz blanc cuit",
                180.0,
                Macros(kcal = 234.0, protein = 4.0, carbs = 52.0, sugars = 0.0, fat = 1.0, fiber = 1.0),
            ),
            TourLine(
                "Saumon cru",
                90.0,
                Macros(kcal = 185.0, protein = 18.0, carbs = 0.0, sugars = 0.0, fat = 12.0, fiber = 0.0),
            ),
            TourLine(
                "Avocat",
                70.0,
                Macros(kcal = 120.0, protein = 1.0, carbs = 2.0, sugars = 0.0, fat = 11.0, fiber = 5.0),
            ),
        ),
    ),
    TourDish(
        id = "tour-3",
        rank = 2,
        title = "Pomme",
        source = EntrySource.MANUAL,
        lines = listOf(
            TourLine(
                "Pomme",
                150.0,
                Macros(kcal = 78.0, protein = 0.0, carbs = 19.0, sugars = 15.0, fat = 0.0, fiber = 3.0),
            ),
        ),
    ),
)

/** Une minute entre deux plats : assez pour les ordonner, trop peu pour se remarquer. */
private const val SECONDS_APART = 60L

private val TOUR_DISH_IDS: Set<String> = TOUR_DISHES.map { it.id }.toSet()
