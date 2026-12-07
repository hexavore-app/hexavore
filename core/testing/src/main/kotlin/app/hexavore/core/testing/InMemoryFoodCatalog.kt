package app.hexavore.core.testing

import app.hexavore.domain.food.FavoriteFoods
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodFilter
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodLookup
import app.hexavore.domain.food.FoodSearch
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.food.FoodStore
import app.hexavore.domain.food.FoodUsage
import app.hexavore.domain.food.RecentFoods
import app.hexavore.domain.food.SearchText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant

/**
 * Le catalogue d'aliments en mémoire : une classe pour six ports, comme l'adaptateur Room.
 *
 * Deux réserves comme le vrai : [initial], le catalogue écrit, et [reference], la table de
 * l'ANSES que la recherche propose sans l'avoir copiée (avec un identifiant provisoire).
 * [failure] reproduit une base illisible. Les citations sont dans [FoodCitations].
 */
class InMemoryFoodCatalog(
    initial: List<Food> = emptyList(),
    private val reference: List<Food> = emptyList(),
    var failure: Boolean = false,
) : FoodSearch,
    FoodLookup,
    RecentFoods,
    FavoriteFoods,
    FoodStore,
    FoodUsage {
    private val foods = MutableStateFlow(initial.associateBy { it.id })

    /** Ce que le catalogue contient, pour qu'un test l'affirme sans passer par un flux. */
    val all: List<Food> get() = foods.value.values.toList()

    /** Combien d'identifiants provisoires ont été distribués, pour qu'ils diffèrent. */
    private var provisional = 0

    /** Un flux, comme le vrai. */
    override fun search(query: String, filter: FoodFilter, limit: Int): Flow<List<Food>> = foods.map { catalogue ->
        failIf(failure)
        val normalised = SearchText.normalise(query)
        if (normalised.isEmpty() && filter.isEmpty) return@map emptyList()

        val stored = catalogue.values.filter { it.matches(normalised) && filter.matches(it) }
        // Une qualite demandee ecarte la table de reference.
        val proposed = if (filter.traits.isEmpty()) {
            reference.notYetCopied(stored, normalised, filter) { FoodId("provisoire-${++provisional}") }
        } else {
            emptyList()
        }
        (stored + proposed)
            // Le classement que le port promet : usage, puis nom court.
            .sortedWith(compareByDescending<Food> { it.useCount }.thenBy { it.name.length })
            .take(limit)
    }

    override suspend fun byId(id: FoodId): Food? = foods.value[id]

    override fun observeRecent(limit: Int): Flow<List<Food>> = foods.map { catalogue ->
        catalogue.values
            .filter { it.lastUsedAt != null }
            .sortedByDescending { it.lastUsedAt }
            .take(limit)
    }

    override fun observeFavorites(): Flow<List<Food>> = foods.map { catalogue ->
        catalogue.values.filter { it.favorite }.sortedBy { it.name }
    }

    override suspend fun setFavorite(id: FoodId, favorite: Boolean) {
        failIf(failure)
        foods.replace(id) { it.copy(favorite = favorite) }
    }

    override suspend fun place(food: Food): Food {
        failIf(failure)
        // Par la reference, comme le vrai : la fiche deja connue gagne.
        foods.value.matching(food)?.let { return it }
        foods.value = foods.value + (food.id to food)
        return food
    }

    override suspend fun save(food: Food): FoodId {
        failIf(failure)
        foods.value = foods.value + (food.id to food)
        return food.id
    }

    override suspend fun delete(id: FoodId) {
        failIf(failure)
        foods.value = foods.value - id
    }

    override suspend fun remember(foods: Collection<Food>, at: Instant): Map<FoodId, FoodId> {
        failIf(failure)
        return foods.associate { food ->
            // Une fiche deja connue n'est pas reecrite.
            val stored = place(food)
            this.foods.replace(stored.id) { it.copy(lastUsedAt = at, useCount = it.useCount + 1) }
            food.id to stored.id
        }
    }
}

/**
 * Les fiches de référence non copiées, avec un identifiant provisoire **différent à chaque
 * recherche**, comme l'adaptateur Room.
 */
private fun List<Food>.notYetCopied(
    stored: List<Food>,
    normalisedQuery: String,
    filter: FoodFilter,
    provisionalId: () -> FoodId,
): List<Food> {
    val copied = stored.mapNotNullTo(mutableSetOf()) { it.reference }
    return filter { it.matches(normalisedQuery) && it.reference !in copied && filter.matches(it) }
        .map { it.copy(id = provisionalId()) }
}

/** La fiche écrite qui désigne la même chose, par `(source, source_ref)`. */
private fun Map<FoodId, Food>.matching(food: Food): Food? {
    val reference = food.reference ?: return this[food.id]
    return values.firstOrNull { it.reference == reference }
}

/** Remplace une fiche en place, ou ne fait rien si elle n'est pas là. */
private fun MutableStateFlow<Map<FoodId, Food>>.replace(id: FoodId, transform: (Food) -> Food) {
    val food = value[id] ?: return
    value = value + (id to transform(food))
}

private fun Food.matches(normalisedQuery: String) = SearchText.normalise(name).contains(normalisedQuery)

/** Le couple qui désigne une fiche pour toujours, quand elle en a un. */
private val Food.reference: Pair<FoodSource, String>? get() = sourceRef?.let { source to it }

/** Reproduit une base illisible, pour que ce cas s'éprouve sans en corrompre une vraie. */
private fun failIf(failure: Boolean) {
    if (failure) error("Catalogue illisible")
}
