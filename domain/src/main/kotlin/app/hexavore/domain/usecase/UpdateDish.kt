package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.toEntries
import app.hexavore.domain.identity.IdGenerator

/**
 * Réécrit un plat enregistré. Sa source et son heure restent celles du plat (`draft.source`
 * n'est jamais lu). Un brouillon vidé supprime le plat, comme le fait `DeleteEntry` sur la
 * dernière ligne.
 */
class UpdateDish(private val diary: DiaryRepository, private val ids: IdGenerator) {
    /**
     * @throws IllegalArgumentException si le brouillon est incomplet ou ne désigne aucun
     *   plat.
     * @throws IllegalStateException si le plat n'existe plus (hors brouillon vidé).
     */
    suspend operator fun invoke(draft: EntryDraft) {
        require(draft.saveable) { "Brouillon incomplet : chaque ligne demande un nom, une quantite et une energie." }
        val id = requireNotNull(draft.dishId) { "Brouillon sans plat d'origine : utiliser LogDish." }

        if (draft.lines.isEmpty()) {
            diary.deleteDish(id)
        } else {
            val existing = checkNotNull(diary.dish(id)) { "Plat introuvable : ${id.value}" }
            diary.save(
                existing.copy(
                    date = draft.date,
                    entries = draft.toEntries(id, ids),
                    // Titre et moment viennent du brouillon ; source et heure, du plat.
                    title = draft.title?.trim()?.takeIf { it.isNotEmpty() },
                    moment = draft.moment,
                    // Le lien au favori vient du brouillon, qui le perd des qu'une ligne
                    // est touchee.
                    favoriteId = draft.favoriteId,
                ),
            )
        }
    }
}
