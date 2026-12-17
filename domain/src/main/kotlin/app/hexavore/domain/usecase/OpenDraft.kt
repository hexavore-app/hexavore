package app.hexavore.domain.usecase

import app.hexavore.domain.ai.PendingProposal
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.DraftLine
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodLookup

/**
 * Ce que l'écran de validation ouvre : un plat, un favori, une fiche, un produit scanné,
 * une proposition, ou rien. Le seul endroit qui sait d'où vient un brouillon.
 */
sealed interface DraftOrigin {
    /** Un plat déjà enregistré, qu'on rouvre pour le corriger. */
    data class Dish(val id: DishId) : DraftOrigin

    /** Un plat favori, qu'on rejoue. */
    data class Favorite(val id: FavoriteDishId) : DraftOrigin

    /** Un plat passé, à noter de nouveau aujourd'hui (le bouton « Comme hier » d'un rappel). */
    data class Again(val id: DishId) : DraftOrigin

    /** Une saisie neuve, éventuellement préremplie d'une fiche choisie ailleurs. */
    data class New(val food: FoodId? = null) : DraftOrigin

    /**
     * Un produit scanné, déjà au catalogue. Distinct de [New] : la source du plat est
     * `BARCODE`.
     */
    data class Scanned(val food: FoodId) : DraftOrigin

    /**
     * Ce qu'un modèle vient de proposer, déjà résolu. Sans charge : la proposition attend
     * dans [PendingProposal].
     */
    data object Proposed : DraftOrigin
}

/**
 * Ouvre le brouillon d'une origine, ou `null` si ce qu'elle désigne n'existe plus (plat ou
 * favori supprimé). Une saisie neuve ne rend jamais `null` : sans fiche, le brouillon est
 * vierge. Aucune origine n'appelle un modèle : ouvrir est une lecture.
 */
class OpenDraft(
    private val dishes: GetDishDraft,
    private val favorites: GetFavoriteDraft,
    private val create: CreateDraft,
    private val foods: FoodLookup,
    private val pending: PendingProposal,
) {
    suspend operator fun invoke(origin: DraftOrigin): EntryDraft? = when (origin) {
        is DraftOrigin.Dish -> dishes(origin.id)
        is DraftOrigin.Favorite -> favorites(origin.id)
        is DraftOrigin.Again -> dishes.again(origin.id)
        is DraftOrigin.New -> newDraft(origin.food)
        is DraftOrigin.Scanned -> scannedDraft(origin.food)
        DraftOrigin.Proposed -> proposedDraft()
    }

    /**
     * Le brouillon tel que l'analyse l'a résolu, ou `null` si le dépôt est vide (seconde
     * ouverture, processus redémarré).
     */
    private fun proposedDraft(): EntryDraft? = pending.take()

    /**
     * `null` si la fiche a disparu : un brouillon de scan sans son produit n'a rien à
     * valider.
     */
    private suspend fun scannedDraft(food: FoodId): EntryDraft? = runCatching { foods.byId(food) }
        .getOrNull()
        ?.let { fiche -> create(EntrySource.BARCODE, fiche) }

    /** Chercher un aliment ou taper ses valeurs, c'est composer soi-même : source `MANUAL`. */
    private suspend fun newDraft(food: FoodId?): EntryDraft = food
        ?.let { id -> runCatching { foods.byId(id) }.getOrNull() }
        ?.let { fiche -> create(EntrySource.MANUAL, fiche) }
        ?: create(EntrySource.MANUAL)
}

/**
 * Ajoute au plat en cours une ligne depuis une fiche choisie dans la recherche. `null` si
 * la fiche a disparu entre-temps.
 */
class AddFoodLine(private val foods: FoodLookup, private val create: CreateDraft) {
    suspend operator fun invoke(id: FoodId): DraftLine? =
        runCatching { foods.byId(id) }.getOrNull()?.let { create.line(it) }
}
