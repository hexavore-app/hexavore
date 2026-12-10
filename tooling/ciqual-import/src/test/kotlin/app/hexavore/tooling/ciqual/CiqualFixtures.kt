package app.hexavore.tooling.ciqual

import app.hexavore.domain.food.FoodCategory
import app.hexavore.domain.language.ContentLanguage

/**
 * Une fiche de l'ANSES nommée dans toutes les langues, du même libellé par défaut ; les cas
 * de langue passent [englishName].
 */
internal fun ciqualFood(
    code: String,
    name: String,
    englishName: String = name,
    groupName: String? = null,
    englishGroupName: String? = groupName,
    category: FoodCategory? = null,
    nutrients: Map<Nutrient, Double> = emptyMap(),
) = CiqualFood(
    code = code,
    labels = mapOf(
        ContentLanguage.FRENCH to CiqualLabel(name = name, groupName = groupName),
        ContentLanguage.ENGLISH to CiqualLabel(name = englishName, groupName = englishGroupName),
    ),
    category = category,
    nutrients = nutrients,
)

/** Une portion pour les cas, avec le même libellé dans les deux langues par défaut. */
internal fun ciqualServing(
    code: String,
    label: String,
    grams: Double,
    isDefault: Boolean,
    englishLabel: String = label,
) = CiqualServing(
    code = code,
    labels = mapOf(ContentLanguage.FRENCH to label, ContentLanguage.ENGLISH to englishLabel),
    grams = grams,
    isDefault = isDefault,
)
