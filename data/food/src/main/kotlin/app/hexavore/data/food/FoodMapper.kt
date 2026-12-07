package app.hexavore.data.food

import app.hexavore.core.database.ciqual.CiqualAnnotations
import app.hexavore.core.database.ciqual.CiqualFoodRow
import app.hexavore.core.database.ciqual.CiqualServingRow
import app.hexavore.core.database.entity.FoodEntity
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodCategory
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodServing
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.food.SearchText
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.NutrientValues
import java.time.Instant

/**
 * Les deux bases vers le domaine, en un seul type : l'écran de recherche n'a aucune branche
 * sur la provenance. Les huit valeurs traversent telles quelles.
 */
fun FoodEntity.toDomain(
    servings: List<FoodServing> = emptyList(),
    /**
     * Ce que la table de l'ANSES sait de la fiche (libellé, rayon, titre court, noms
     * courants), ou `null`. Relus, jamais copiés : ils suivent la langue et les
     * corrections.
     */
    annotations: CiqualAnnotations? = null,
) = Food(
    id = FoodId(id),
    source = source.toFoodSource(),
    sourceRef = sourceRef,
    // Le libelle de la reference s'il y en a une ; une fiche personnelle ou scannee garde
    // le sien.
    name = annotations?.name ?: name,
    shortName = annotations?.shortName,
    commonNames = annotations?.commonNames.orEmpty(),
    brand = brand,
    category = annotations?.category.toFoodCategory(),
    per100g = NutrientValues(
        kcal = kcal100,
        protein = protein100,
        carbs = carb100,
        sugars = sugar100,
        fat = fat100,
        fiber = fiber100,
    ),
    servings = servings,
    defaultServingG = defaultServingG,
    isLiquid = isLiquid,
    fetchedAt = fetchedAt?.let(Instant::ofEpochMilli),
    lastUsedAt = lastUsedAt?.let(Instant::ofEpochMilli),
    useCount = useCount,
    favorite = isFavorite,
)

/** Une provenance inconnue devient [FoodSource.CUSTOM], qui ne prête aucune autorité. */
private fun String.toFoodSource(): FoodSource = FoodSource.entries.firstOrNull { it.name == this } ?: FoodSource.CUSTOM

/** Un rayon inconnu vaut aucun rayon : l'aliment reste trouvable par son nom. */
internal fun String?.toFoodCategory(): FoodCategory? = FoodCategory.entries.firstOrNull { it.name == this }

fun Food.toEntity(now: Long) = FoodEntity(
    id = id.value,
    source = source.name,
    sourceRef = sourceRef,
    name = name,
    // Stockee pour ne pas normaliser a chaque frappe.
    nameSearch = SearchText.normalise(name),
    brand = brand,
    kcal100 = per100g.kcal,
    protein100 = per100g.protein,
    carb100 = per100g.carbs,
    sugar100 = per100g.sugars,
    fat100 = per100g.fat,
    fiber100 = per100g.fiber,
    saturatedFat100 = null,
    salt100 = null,
    defaultServingG = defaultServingG,
    isLiquid = isLiquid,
    fetchedAt = fetchedAt?.toEpochMilli(),
    lastUsedAt = lastUsedAt?.toEpochMilli(),
    useCount = useCount,
    isFavorite = favorite,
    createdAt = now,
    updatedAt = now,
)

/**
 * Un aliment de l'ANSES avant copie, avec un identifiant provisoire : il n'entre au
 * catalogue qu'une fois mangé.
 */
internal fun CiqualFoodRow.toDomain(id: FoodId, servings: List<CiqualServingRow>) = Food(
    id = id,
    source = FoodSource.CIQUAL,
    sourceRef = code,
    name = name,
    shortName = shortName,
    commonNames = commonNames,
    brand = null,
    category = category.toFoodCategory(),
    // La mesure l'emporte ; la completion ne comble que les trous.
    per100g = NutrientValues(
        kcal = kcal100 ?: estimated.kcal100,
        protein = protein100 ?: estimated.protein100,
        carbs = carb100 ?: estimated.carb100,
        sugars = sugar100 ?: estimated.sugar100,
        fat = fat100 ?: estimated.fat100,
        fiber = fiber100 ?: estimated.fiber100,
    ),
    estimated = estimatedMacros(),
    servings = servings.map { FoodServing(label = it.label, grams = it.grams, isDefault = it.isDefault) },
)

/**
 * Les compteurs dont la valeur affichée vient d'un modèle : une complétion supplantée par
 * une mesure n'est pas signalée. `when` exhaustif sur [Macro].
 */
private fun CiqualFoodRow.estimatedMacros(): Set<Macro> = Macro.entries
    .filterTo(mutableSetOf()) { macro ->
        val measured = when (macro) {
            Macro.CALORIES -> kcal100
            Macro.PROTEIN -> protein100
            Macro.CARBS -> carb100
            Macro.SUGARS -> sugar100
            Macro.FAT -> fat100
            Macro.FIBER -> fiber100
        }
        val completed = when (macro) {
            Macro.CALORIES -> estimated.kcal100
            Macro.PROTEIN -> estimated.protein100
            Macro.CARBS -> estimated.carb100
            Macro.SUGARS -> estimated.sugar100
            Macro.FAT -> estimated.fat100
            Macro.FIBER -> estimated.fiber100
        }
        measured == null && completed != null
    }

internal fun CiqualServingRow.toDomain() = FoodServing(label = label, grams = grams, isDefault = isDefault)
