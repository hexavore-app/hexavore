package app.hexavore.domain.diary

import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.NutrientValues
import app.hexavore.domain.profile.UnitSystem
import java.time.LocalDate

/**
 * Identifiant d'une ligne de brouillon. Distinct de [EntryId] : une ligne existe à l'écran
 * avant d'exister au journal.
 */
@JvmInline
value class DraftLineId(val value: String)

/**
 * Une ligne de l'écran de validation.
 *
 * Ses champs sont facultatifs : une ligne en cours de saisie est incomplète, et « pas
 * encore renseigné » n'est pas zéro. [complete] dit quand elle est enregistrable. Chaque
 * valeur de [values] peut manquer seule (la feta CIQUAL n'a pas d'énergie). La source
 * appartient au plat, pas à la ligne.
 */
data class DraftLine(
    val id: DraftLineId,
    /**
     * L'entrée d'origine, pour qu'une modification réécrive la même ligne (et garde sa date
     * de création). `null` pour une ligne ajoutée à l'écran.
     */
    val entryId: EntryId? = null,
    /** La fiche d'où vient cette ligne. Provenance seulement — voir [FoodEntry.foodId]. */
    val foodId: FoodId? = null,
    /**
     * La fiche choisie, peut-être pas encore au catalogue. `null` sur une ligne tapée à la
     * main ou rouverte ([foodId] suffit alors).
     */
    val food: Food? = null,
    val name: String = "",
    val quantity: Double? = null,
    val unit: QuantityUnit = QuantityUnit.Gram,
    val values: NutrientValues = NutrientValues(),
    /**
     * Les portions de la fiche d'origine, en plus des grammes et millilitres. Vide sans
     * fiche.
     */
    val servings: List<QuantityUnit.Serving> = emptyList(),
    /**
     * Les valeurs pour 100 g dont la ligne dérive, figées à sa naissance (ou reconstruites
     * des valeurs enregistrées à la réouverture) : une fiche reformulée ne réécrit pas un
     * plat déjà noté. `null` s'il n'y a rien à recalculer.
     */
    val reference: NutrientValues? = null,
    /**
     * Les valeurs écrites à la main. Elles ne sont plus jamais recalculées : une correction
     * ne doit pas disparaître en changeant d'unité.
     */
    val edited: Set<Macro> = emptySet(),
    /**
     * Les valeurs issues d'une fiche complétée par un modèle. Héritée de [Food.estimated]
     * et recalculée avec le reste ; une correction à la main efface la marque (voir
     * [corrected]).
     *
     * À ne pas confondre avec `Suggestion.estimatedMacros`, qui dit que la ligne entière a
     * été devinée.
     */
    val estimated: Set<Macro> = emptySet(),
    /**
     * Ce qu'un modèle a proposé pour cette ligne, `null` sinon : une ligne sans suggestion
     * ne porte aucune marque. Ne survit pas à l'enregistrement ; seule la source du plat
     * ([EntrySource.TEXT_AI], [EntrySource.PHOTO_AI]) en garde la trace.
     */
    val suggestion: Suggestion? = null,
) {
    val grams: Double? get() = quantity?.times(unit.gramsPerUnit)

    /**
     * Un nom, une quantité > 0 et une énergie. Les cinq autres valeurs restent
     * facultatives : mieux vaut un plat avec des trous visibles qu'un plat absent.
     */
    val complete: Boolean
        get() = name.isNotBlank() && (quantity ?: 0.0) > 0.0 && values.kcal != null

    val blank: Boolean
        get() = name.isBlank() && quantity == null && values.empty

    /**
     * Les unités proposées : celles du système choisi, les portions de la fiche, **et celle
     * que la ligne porte déjà**. Une ligne rouverte n'a plus les portions de sa fiche, et
     * un plat noté en grammes garde les siens en impérial. Comparées par code : une portion
     * d'un gramme de plus apparaîtrait sinon deux fois.
     */
    fun units(system: UnitSystem): List<QuantityUnit> = (QuantityUnit.universal(system) + servings)
        .let { proposees -> if (proposees.any { it.code == unit.code }) proposees else proposees + unit }

    /**
     * La même ligne pour une autre quantité. Les valeurs suivent, sauf celles corrigées à
     * la main ; sans [reference], rien ne bouge.
     */
    fun measured(quantity: Double?, unit: QuantityUnit = this.unit): DraftLine {
        val moved = copy(quantity = quantity, unit = unit)
        val scaled = moved.grams?.let { grams -> reference?.per(grams) }
        return when (scaled) {
            null -> moved
            else -> moved.copy(values = scaled.keeping(edited, values))
        }
    }

    private fun NutrientValues.keeping(edited: Set<Macro>, corrections: NutrientValues): NutrientValues =
        edited.fold(this) { values, macro -> values.with(macro, corrections[macro]) }

    /**
     * La même ligne, une valeur corrigée à la main. La marque est posée même quand on vide
     * le champ : « je ne sais pas » est une réponse.
     */
    fun corrected(macro: Macro, value: Double?): DraftLine =
        copy(values = values.with(macro, value), edited = edited + macro, estimated = estimated - macro)

    companion object {
        fun blank(id: DraftLineId): DraftLine = DraftLine(id = id)

        /**
         * Une ligne préremplie depuis une fiche. La quantité proposée est la portion par
         * défaut, sinon le poids de service, sinon 100 g.
         */
        fun of(id: DraftLineId, food: Food): DraftLine {
            val servings = food.servings.map { QuantityUnit.Serving(it.label, it.grams) }
            val unit = food.defaultServing?.let { QuantityUnit.Serving(it.label, it.grams) }
            val quantity = if (unit != null) 1.0 else food.defaultServingG ?: NutrientValues.REFERENCE_GRAMS

            return DraftLine(
                id = id,
                foodId = food.id,
                food = food,
                // Le titre court s'il existe : c'est lui que le journal fige.
                name = food.displayName,
                quantity = quantity,
                unit = unit ?: QuantityUnit.Gram,
                values = food.per100g.per(quantity * (unit?.gramsPerUnit ?: 1.0)),
                servings = servings,
                reference = food.per100g,
                estimated = food.estimated,
            )
        }

        /**
         * La référence pour 100 g reconstruite depuis les valeurs figées, sans relire la
         * fiche (qui a pu changer ou disparaître).
         */
        fun referenceOf(values: NutrientValues, grams: Double): NutrientValues? {
            if (grams <= 0.0) return null
            val hundredGrams = NutrientValues.REFERENCE_GRAMS
            return values.per(hundredGrams * hundredGrams / grams)
        }
    }
}

/**
 * Ce que l'écran de validation manipule : *n* lignes et le plat qu'elles formeront.
 *
 * Les quatre modes de saisie (recherche, scan, photo, texte) produisent tous ce type :
 * l'écran n'en connaît pas d'autre. [source] est celle du plat ; elle est ignorée lors
 * d'une modification.
 */
data class EntryDraft(
    val dishId: DishId? = null,
    val date: LocalDate,
    val source: EntrySource,
    val lines: List<DraftLine>,
    /** Le favori rejoué, ou celui du plat rouvert. Tombe dès qu'une ligne est touchée. */
    val favoriteId: FavoriteDishId? = null,
    /**
     * Le titre écrit à la main, `null` tant que personne n'y a touché : le libellé que le
     * champ propose n'est pas une saisie.
     */
    val title: String? = null,
    /**
     * Le moment du plat : déduit de l'heure à la création, relu à la réouverture,
     * modifiable pour rattraper un repas noté plus tard.
     */
    val moment: MealMoment,
    /**
     * Ce que l'utilisateur avait écrit au modèle (la phrase, ou la précision de la photo),
     * pour qu'une reprise lui renvoie le même repas. `null` hors d'une proposition.
     */
    val request: String? = null,
) {
    /** Le même brouillon, détaché de son favori. Tout geste sur les lignes y passe. */
    fun unlinked(): EntryDraft = if (favoriteId == null) this else copy(favoriteId = null)

    val editing: Boolean get() = dishId != null

    /**
     * `true` quand l'enregistrer **supprimerait** le plat modifié : vider ses lignes une à
     * une dit « ce plat n'a pas eu lieu », comme le balayage à l'accueil. Une saisie neuve
     * vidée ne supprime rien.
     */
    val emptying: Boolean get() = editing && lines.isEmpty()

    /**
     * `true` quand toutes les lignes sont complètes. Un brouillon vide est enregistrable
     * s'il modifie un plat ([emptying]).
     */
    val saveable: Boolean get() = if (lines.isEmpty()) editing else lines.all { it.complete }

    val kcal: Double get() = lines.sumOf { it.values.kcal ?: 0.0 }

    /**
     * Les fiches à verser au catalogue à l'enregistrement. Vide pour un plat tapé à la main
     * ou rouvert.
     */
    val foods: List<Food> get() = lines.mapNotNull { it.food }.distinctBy { it.id }
}

/**
 * Les lignes du brouillon, telles qu'elles entreront au journal. Les identifiants viennent
 * de [ids] pour que `LogDish` se vérifie sans relire la base.
 *
 * @param placed les identifiants sous lesquels `FoodUsage.remember` a rangé les fiches.
 *   Vide pour un plat rouvert.
 * @throws IllegalStateException si une ligne est incomplète : vérifier
 *   [EntryDraft.saveable] avant.
 */
fun EntryDraft.toEntries(dishId: DishId, ids: IdGenerator, placed: Map<FoodId, FoodId> = emptyMap()): List<FoodEntry> =
    lines.map { line ->
        FoodEntry(
            id = line.entryId ?: EntryId(ids.next()),
            dishId = dishId,
            // L'identifiant rangé, pas le provisoire d'un résultat de recherche : la base
            // refuserait une fiche absente.
            foodId = line.foodId?.let { placed[it] ?: it },
            displayName = line.name.trim(),
            quantity = checkNotNull(line.quantity) { "Ligne sans quantite : ${line.name}" },
            unit = line.unit.code,
            grams = checkNotNull(line.grams) { "Ligne sans quantite : ${line.name}" },
            macros = checkNotNull(line.values.toMacros()) { "Ligne sans energie : ${line.name}" },
        )
    }
