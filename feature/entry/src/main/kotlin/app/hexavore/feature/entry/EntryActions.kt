package app.hexavore.feature.entry

import androidx.compose.runtime.Immutable
import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.diary.MealMoment
import java.time.LocalDate

/**
 * Ce que l'écran de validation peut déclencher, en un objet plutôt qu'en lambdas passées
 * sur trois niveaux. [Immutable] : Compose peut sauter les sous-arbres.
 */
@Immutable
internal data class EntryActions(
    val onLineEdit: (DraftLineId, LineEdit) -> Unit,
    /** Ouvre la recherche : la meme que celle de l'accueil, et le choix revient ici. */
    val onAddFood: () -> Unit,
    val onRemoveLine: (DraftLineId) -> Unit,
    val onSave: () -> Unit,
    /** Le titre du plat vient d'être écrit. */
    val onTitle: (String) -> Unit,
    /** Une pastille de moment a été touchée : elle remplace le titre. */
    val onMoment: (MealMoment) -> Unit,
    /** La boîte de nom s'ouvre : l'écran donne le titre, le modèle cherche un nom libre. */
    val onNaming: (String, (String, Int) -> String) -> Unit,
    /** Signale une proposition d'IA incorrecte. Seulement sur un plat proposé par un modèle. */
    val onReport: (subject: String, body: String) -> Unit,
    /** Recopier ce plat sur un autre jour. L'original reste, et l'écran aussi. */
    val onCopyTo: (LocalDate) -> Unit,
    /** Le jour de la copie a été annoncé : il n'y a plus de nouvelle à donner. */
    val onCopyShown: () -> Unit,
    /** L'échec du signalement a été annoncé. */
    val onReportFailureShown: () -> Unit,
    /** Supprimer ce plat, une fois la confirmation donnee. */
    val onDelete: () -> Unit,
    /** La boîte de nom se referme sans rien enregistrer. */
    val onDismissNaming: () -> Unit,
    /** Met le plat en favori sous ce nom. Un nom pris revient dans l'etat. */
    val onFavorite: (String) -> Unit,
    /** Éteindre l'étoile **supprime** le favori : c'est le seul chemin pour l'ôter. */
    val onUnfavorite: () -> Unit,
    /** Retire l'image. Le fichier ne part qu'a l'enregistrement. */
    val onRemovePhoto: () -> Unit,
    /** Ouvre l'appareil photo du systeme. Ce qu'il rend part directement au modele. */
    val onShootPhoto: () -> Unit,
    /** Ouvre le selecteur d'images du systeme, pour un repas photographie plus tot. */
    val onPickPhoto: () -> Unit,
    /** Ouvre la question de la reprise par l'IA. */
    val onAskRevision: () -> Unit,
    /** Renvoie la proposition au modèle avec ce que l'utilisateur a écrit. */
    val onRevise: (String) -> Unit,
    /** Ferme la question, ou coupe la reprise en vol. */
    val onDismissRevision: () -> Unit,
    /** Rend les lignes d'avant la reprise. */
    val onUndoRevision: () -> Unit,
    val onRetry: () -> Unit,
    val onClose: () -> Unit,
)
