package app.hexavore.feature.home

import androidx.compose.runtime.Immutable
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import java.time.LocalDate

/** Ce que l'accueil peut déclencher, regroupé pour descendre trois niveaux. */
@Immutable
data class HomeActions(
    val onAddDish: () -> Unit,
    /** Ouvre le scan. */
    val onScan: () -> Unit,
    val onEditDish: (DishId) -> Unit,
    /**
     * Supprime le plat entier, après confirmation ; la barre d'annulation reste offerte
     * ensuite.
     */
    val onDeleteDish: (Dish) -> Unit,
    /** Met le plat en favori sous ce nom, ou l'en retire quand [name] est `null`. */
    val onToggleFavorite: (Dish, name: String?) -> Unit,
    /** Recopie le plat sur le jour choisi. L'original reste. */
    val onCopyDish: (DishId, LocalDate) -> Unit,
    /**
     * Ouvre l'écran d'IA. Appelée seulement s'il y a une clé ; sinon le bouton, grisé mais
     * visible, ouvre l'explication.
     */
    val onAnalyse: () -> Unit,
    /**
     * Ouvre l'écran d'IA avec l'appareil photo déjà déclenché : l'appui était déjà la
     * demande.
     */
    val onShoot: () -> Unit,
    /** Ouvre la liste des plats favoris, pour en rejouer un. */
    val onOpenFavorites: () -> Unit,
    val onUndo: () -> Unit,
    val onUndoExpired: () -> Unit,
    val onRetry: () -> Unit,
    /** Vers les cinq questions, tant qu'aucun objectif n'a été posé. */
    val onSetUpGoal: () -> Unit,
    /** Vers « Profil et objectifs », directement. */
    val onOpenSettings: () -> Unit,
    /**
     * Ouvre le guide de la clé gratuite, posé sur les réglages d'IA : on cherche où mettre
     * une clé.
     */
    val onConfigureAi: () -> Unit,
    /** Vers le journal de poids, depuis la barre de l'accueil. */
    val onOpenWeight: () -> Unit,
)

/** Les actions de l'accueil, écrites une seule fois. */
internal fun HomeRoutes.toActions(viewModel: HomeViewModel) = HomeActions(
    onAddDish = onAddDish,
    onScan = onScan,
    onAnalyse = onAnalyse,
    onShoot = onShoot,
    onEditDish = onEditDish,
    onDeleteDish = viewModel::onDeleteDish,
    onUndo = viewModel::onUndo,
    onUndoExpired = viewModel::onUndoExpired,
    onRetry = viewModel::retry,
    onSetUpGoal = onSetUpGoal,
    onOpenSettings = onOpenSettings,
    onConfigureAi = onConfigureAi,
    onToggleFavorite = viewModel::onToggleFavorite,
    onCopyDish = viewModel::onCopyDish,
    onOpenFavorites = onOpenFavorites,
    onOpenWeight = onOpenWeight,
)
