package app.hexavore.tooling.ciqual

import app.hexavore.domain.food.FoodCategory
import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.nutrition.Macro

/**
 * Les colonnes CIQUAL retenues et leur code ANSES. Le code fait foi, le libellé le
 * vérifie : l'import échoue s'ils divergent. Les deux dernières ne sont pas affichées, mais
 * collectées. Le nom de colonne vit ici : un seul ordre pour le schéma et la liaison.
 */
enum class Nutrient(val constCode: String, val column: String, val expectedLabel: String) {
    KCAL("328", "kcal_100", "Energie, Règlement UE N° 1169/2011 (kcal/100 g)"),
    PROTEIN("25000", "protein_100", "Protéines, N x facteur de Jones (g/100 g)"),
    CARB("31000", "carb_100", "Glucides (g/100 g)"),
    SUGAR("32000", "sugar_100", "Sucres (g/100 g)"),
    FAT("40000", "fat_100", "Lipides (g/100 g)"),
    FIBER("34100", "fiber_100", "Fibres alimentaires (g/100 g)"),
    SATURATED_FAT("40302", "saturated_fat_100", "AG saturés (g/100 g)"),
    SALT("10004", "salt_100", "Sel chlorure de sodium (g/100 g)"),
    ;

    companion object {
        private val BY_CODE = entries.associateBy { it.constCode }

        fun byCode(code: String): Nutrient? = BY_CODE[code]
    }
}

/** Le libellé et le rayon d'un aliment dans une langue, publiés ensemble par l'ANSES. */
data class CiqualLabel(val name: String, val groupName: String?)

/** Un aliment CIQUAL, une fois ses teneurs lues et interprétées. */
data class CiqualFood(
    val code: String,
    /**
     * Le libellé par langue ; une langue de plus n'est que de la donnée. L'import échoue si
     * l'une manque.
     */
    val labels: Map<ContentLanguage, CiqualLabel>,
    /** Le rayon du bandeau de recherche, ou `null` s'il n'entre dans aucun. */
    val category: FoodCategory?,
    val nutrients: Map<Nutrient, Double>,
) {
    /** Le libellé dans une langue. Absent, c'est un défaut d'import et non un cas. */
    fun label(language: ContentLanguage): CiqualLabel = labels.getValue(language)

    /** Une teneur, ou `null` : l'absence de clé est l'inconnu. */
    operator fun get(nutrient: Nutrient): Double? = nutrients[nutrient]
}

/** Une portion usuelle : un poids, et un libellé par langue. */
data class CiqualServing(
    val code: String,
    val labels: Map<ContentLanguage, String>,
    val grams: Double,
    val isDefault: Boolean,
) {
    fun label(language: ContentLanguage): String = labels.getValue(language)
}

/**
 * La colonne CIQUAL de chaque compteur. Exhaustif : un septième compteur ne compile pas
 * ici.
 */
internal val Macro.nutrient: Nutrient
    get() = when (this) {
        Macro.CALORIES -> Nutrient.KCAL
        Macro.PROTEIN -> Nutrient.PROTEIN
        Macro.CARBS -> Nutrient.CARB
        Macro.SUGARS -> Nutrient.SUGAR
        Macro.FAT -> Nutrient.FAT
        Macro.FIBER -> Nutrient.FIBER
    }
