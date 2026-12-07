package app.hexavore.domain.food

import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.NutrientValues
import java.time.Instant

/** Identifiant d'une fiche d'aliment. UUIDv4 généré côté application. */
@JvmInline
value class FoodId(val value: String)

/**
 * D'où vient une fiche. Un aliment CIQUAL ne se modifie pas, un produit Open Food Facts se
 * rafraîchit, un aliment personnel se supprime.
 */
enum class FoodSource {
    /** Table de l'ANSES, embarquée. Copiée dans le catalogue au premier usage. */
    CIQUAL,

    /** Produit récupéré par code-barres, mis en cache définitivement. */
    OFF,

    /** Créé par l'utilisateur. */
    CUSTOM,
}

/** Une portion nommée de la fiche : « 1 pomme moyenne », « 1 tranche ». */
data class FoodServing(val label: String, val grams: Double, val isDefault: Boolean = false)

/**
 * Une fiche d'aliment. Elle ne décide de rien dans le journal, qui fige ses valeurs : la
 * modifier ou la supprimer ne réécrit pas le passé. L'énergie de [per100g] peut manquer.
 */
data class Food(
    val id: FoodId,
    val source: FoodSource,
    /** Code CIQUAL ou code-barres. `null` pour un aliment personnel sans origine. */
    val sourceRef: String? = null,
    val name: String,
    /**
     * Le libellé raccourci, pour l'affichage seulement : la recherche compare sur [name].
     * Relu par code dans la base de référence, jamais copié. `null` quand le libellé se lit
     * bien.
     */
    val shortName: String? = null,
    /**
     * Les noms courants sous lesquels on demande cette fiche, normalisés (« riz » pour le
     * riz cuit, « café » pour le café prêt à boire). `FoodRanking` les pèse comme le
     * libellé. Relus par code, jamais affichés.
     */
    val commonNames: Set<String> = emptySet(),
    val brand: String? = null,
    /**
     * Le rayon, `null` hors des huit cases du bandeau (huile, soupe, aliment personnel,
     * produit scanné).
     */
    val category: FoodCategory? = null,
    val per100g: NutrientValues,
    /**
     * Les teneurs complétées par un modèle et non mesurées (313 fiches CIQUAL sur 3 484 ont
     * un trou). Marquées valeur par valeur ; la valeur d'origine est rangée à part, pour
     * qu'un nouvel import ne les confonde pas.
     */
    val estimated: Set<Macro> = emptySet(),
    val servings: List<FoodServing> = emptyList(),
    /** Quantité proposée à l'ouverture. `null` vaut 100 g. */
    val defaultServingG: Double? = null,
    /**
     * Boisson, solide, ou `null` si on ne sait pas. Retenu à la récupération d'un produit,
     * seul moment où on peut le savoir ; aucun lecteur pour l'instant.
     */
    val isLiquid: Boolean? = null,
    /**
     * Quand un produit Open Food Facts a été récupéré ; `null` pour les autres provenances.
     * Aucun rafraîchissement ne le lit encore, mais une date non notée ne se retrouve pas.
     */
    val fetchedAt: Instant? = null,
    /** `null` tant que l'aliment n'a jamais servi. C'est ce que « Récents » filtre. */
    val lastUsedAt: Instant? = null,
    val useCount: Int = 0,
    val favorite: Boolean = false,
) {
    /** La portion proposée par défaut, s'il y en a une. */
    val defaultServing: FoodServing? get() = servings.firstOrNull { it.isDefault }

    /**
     * Le titre court s'il existe, sinon le libellé. Seul endroit qui décide ; c'est ce nom
     * que le journal fige.
     */
    val displayName: String get() = shortName ?: name

    /** Seul un aliment personnel se modifie et se supprime. */
    val editable: Boolean get() = source == FoodSource.CUSTOM
}
