package app.hexavore.feature.entry

import app.hexavore.domain.diary.DraftImpact
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.PhotoFile
import app.hexavore.domain.profile.UnitSystem
import java.time.LocalDate

/** L'état de l'écran de validation. */
internal sealed interface EntryUiState {
    /** Avant que le plat à modifier n'ait été relu. Immédiat pour une saisie neuve. */
    data object Loading : EntryUiState

    data class Content(
        val form: EntryForm,
        /** Le système d'unités, pour les unités proposées sur une ligne seulement. */
        val units: UnitSystem,
        /**
         * `null` quand la journée n'a pas pu être lue : on perd le « il te restera », pas
         * la saisie.
         */
        val impact: DraftImpact?,
        /** `true` pendant l'écriture : le bouton d'enregistrement devient inerte. */
        val saving: Boolean = false,
        /** `true` quand le dernier nom de favori était pris : la boîte reste ouverte. */
        val favoriteNameTaken: Boolean = false,
        /**
         * Le nom proposé, ou `null` boîte fermée. Il ouvre la boîte une fois lu (champ non
         * contrôlé).
         */
        val favoriteProposal: String? = null,
        /** `true` quand on modifie le favori lui-même : titre et bouton le disent. */
        val editingFavorite: Boolean = false,
        /** Aujourd'hui, venu du modèle. */
        val today: LocalDate? = null,
        /** Le jour de la dernière copie, jusqu'à ce que l'écran l'ait dit. */
        val copiedTo: LocalDate? = null,
        /**
         * `true` quand le signalement n'a trouvé aucune application de courriel. Une
         * nouvelle, comme [copiedTo].
         */
        val reportFailed: Boolean = false,
        /** La reprise par l'IA : la question, l'attente, l'échec. */
        val revision: RevisionPhase = RevisionPhase.Idle,
        /** `true` tant qu'une reprise peut être annulée. */
        val revisionUndoable: Boolean = false,
        /**
         * La photo du plat, ou celle apportée par le scan ou l'analyse. `null` : un cadre à
         * remplir.
         */
        val photo: PhotoFile? = null,
        /**
         * Combien de fois l'image a été choisie : le dépôt réécrit le même chemin, et
         * l'affichage mémorise par chemin.
         */
        val photoRevision: Int = 0,
        /** `true` quand quitter perdrait quelque chose : arme le retour du système. */
        val unsaved: Boolean = false,
    ) : EntryUiState {
        /** Le jour visé quand ce n'est pas aujourd'hui, `null` sinon. */
        val otherDay: LocalDate? get() = form.date.takeIf { today != null && it != today }

        /** `true` quand ce plat est dans la liste des favoris. */
        val favorite: Boolean get() = form.favoriteId != null

        /** L'étoile seulement sur un brouillon enregistrable. */
        val favoritable: Boolean get() = form.toDraft().let {
            it.lines.isNotEmpty() && it.lines.all { l -> l.complete }
        }
        val saveable: Boolean get() = !saving && form.toDraft().saveable

        /**
         * Seulement ce qu'un modèle vient de proposer, pas encore enregistré : un plat
         * écrit a été relu et corrigé.
         */
        val reportable: Boolean
            get() = form.dishId == null && (form.source == EntrySource.PHOTO_AI || form.source == EntrySource.TEXT_AI)

        /** `true` quand enregistrer supprimerait le plat : le bouton change de libellé. */
        val emptying: Boolean get() = form.toDraft().emptying
    }

    /** Le plat n'a pas pu être rouvert : supprimé ou illisible, un seul geste, quitter. */
    data object Unavailable : EntryUiState

    /** L'écriture a échoué. Le brouillon est conservé, il n'y a qu'à réessayer. */
    data class Error(val form: EntryForm) : EntryUiState

    /** Écrit. L'écran se referme. */
    data object Saved : EntryUiState
}
