package app.hexavore.domain.food

/**
 * Ce qu'une fiche doit être en plus de son rayon. Combiné en ET (« Favori + Fruits » =
 * fruits épinglés).
 */
enum class FoodTrait {
    /** Créé par l'utilisateur. Lui seul se modifie et se supprime. */
    PERSONAL,

    /** Épinglé. */
    FAVORITE,
    ;

    internal fun holds(food: Food): Boolean = when (this) {
        PERSONAL -> food.source == FoodSource.CUSTOM
        FAVORITE -> food.favorite
    }
}

/**
 * Le filtre du bandeau : les rayons se cumulent en OU, les [FoodTrait] en ET par-dessus.
 * Recherche, récents et favoris passent tous par [matches].
 */
data class FoodFilter(val categories: Set<FoodCategory> = emptySet(), val traits: Set<FoodTrait> = emptySet()) {
    /** Aucune pastille : tout passe, et l'écran retrouve son comportement d'avant. */
    val isEmpty: Boolean get() = categories.isEmpty() && traits.isEmpty()

    /** Une fiche sans rayon est retenue tant qu'aucun rayon n'est demandé. */
    fun matches(food: Food): Boolean =
        (categories.isEmpty() || food.category in categories) && traits.all { it.holds(food) }

    fun toggle(category: FoodCategory): FoodFilter = copy(categories = categories.flip(category))

    fun toggle(trait: FoodTrait): FoodFilter = copy(traits = traits.flip(trait))

    companion object {
        val NONE = FoodFilter()
    }
}

private fun <T> Set<T>.flip(value: T): Set<T> = if (value in this) this - value else this + value
