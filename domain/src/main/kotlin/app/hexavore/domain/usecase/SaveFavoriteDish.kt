package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.FavoriteComponent
import app.hexavore.domain.diary.FavoriteDish
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.diary.FavoriteDishes
import app.hexavore.domain.identity.IdGenerator

/** Ce qu'a donné une mise en favori. Un nom déjà pris est une réponse, pas une exception. */
sealed interface FavoriteOutcome {
    data class Saved(val id: FavoriteDishId) : FavoriteOutcome

    /** Un autre favori porte déjà ce nom, aux accents et à la casse près. */
    data object NameTaken : FavoriteOutcome
}

/**
 * Enregistre un brouillon comme plat favori.
 *
 * Chaque ligne garde sa fiche pour être rejouée depuis la fiche courante, et ses valeurs en
 * repli. Une ligne corrigée à la main entre déliée : sa correction l'emporte. Le nom est
 * unique, vérifié ici et doublé d'un index.
 */
class SaveFavoriteDish(private val favorites: FavoriteDishes, private val ids: IdGenerator) {
    /**
     * @param existing le favori qu'on renomme, ou `null`.
     * @throws IllegalArgumentException sans aucune ligne complète.
     */
    suspend operator fun invoke(draft: EntryDraft, name: String, existing: FavoriteDishId? = null): FavoriteOutcome {
        require(draft.lines.isNotEmpty() && draft.lines.all { it.complete }) {
            "Brouillon incomplet : un favori sans ligne enregistrable ne rejouerait rien."
        }

        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Un favori sans nom serait introuvable." }

        return if (favorites.nameTaken(trimmed, excluding = existing)) {
            FavoriteOutcome.NameTaken
        } else {
            val id = existing ?: FavoriteDishId(ids.next())
            favorites.save(FavoriteDish(id = id, name = trimmed, components = draft.toComponents()))
            FavoriteOutcome.Saved(id)
        }
    }
}

/**
 * Les lignes, sans identifiants de ligne ni d'entrée : rejouer deux fois doit donner deux
 * plats.
 */
private fun EntryDraft.toComponents(): List<FavoriteComponent> = lines.map { line ->
    FavoriteComponent(
        // Une ligne corrigee a la main se delie de sa fiche, comme `edited` la protege deja
        // du recalcul.
        foodId = line.foodId.takeIf { line.edited.isEmpty() },
        name = line.name.trim(),
        quantity = checkNotNull(line.quantity) { "Ligne sans quantite : ${line.name}" },
        unit = line.unit,
        grams = checkNotNull(line.grams) { "Ligne sans quantite : ${line.name}" },
        values = line.values,
    )
}

/**
 * Réécrit un favori sans enregistrer de repas : l'écran de validation sert d'éditeur. Les
 * plats qui le citaient perdent leur lien, leurs lignes restent.
 */
class UpdateFavoriteDish(private val favorites: FavoriteDishes, private val diary: DiaryRepository) {
    /**
     * @return `null` si le favori a disparu entre-temps.
     * @throws IllegalArgumentException sans ligne enregistrable.
     */
    suspend operator fun invoke(draft: EntryDraft, id: FavoriteDishId): FavoriteDish? {
        require(draft.lines.isNotEmpty() && draft.lines.all { it.complete }) {
            "Brouillon incomplet : un favori sans ligne enregistrable ne rejouerait rien."
        }

        val existing = favorites.byId(id) ?: return null
        favorites.save(existing.copy(components = draft.toComponents()))
        diary.unlinkFavorite(id)

        return existing
    }
}

/**
 * Le nom à proposer pour un favori : le titre du plat (« Déjeuner », « Poke bowl »), avec
 * le premier rang libre si le nom est pris.
 *
 * @param numbered comment l'écran écrit le n-ième plat d'un même nom.
 */
class ProposeFavoriteName(private val favorites: FavoriteDishes) {
    /** @return un nom libre, ou [base] tel quel si la lecture des favoris échoue. */
    suspend operator fun invoke(base: String, numbered: (base: String, rank: Int) -> String): String {
        val trimmed = base.trim()
        if (trimmed.isEmpty() || !favorites.nameTaken(trimmed)) return trimmed

        var rank = SECOND
        // Borne contre une boucle sans fin.
        while (rank < MAX_ATTEMPTS && favorites.nameTaken(numbered(trimmed, rank))) {
            rank++
        }
        return numbered(trimmed, rank)
    }
}

/** Le premier rang qui s'écrit : le plat sans numéro est le premier. */
private const val SECOND = 2

/** Cent noms déjà pris d'affilée : au-delà, le nom proposé n'est plus le sujet. */
private const val MAX_ATTEMPTS = 100
