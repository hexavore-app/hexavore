package app.hexavore.domain.usecase

import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodSearch
import app.hexavore.domain.language.ContentLanguages
import app.hexavore.domain.resolution.LabelMatch
import app.hexavore.domain.resolution.depluralise
import app.hexavore.domain.resolution.matchFor
import app.hexavore.domain.resolution.normaliseLabel
import kotlinx.coroutines.flow.first

/**
 * Ce qu'un libellé reconnu désigne dans le catalogue (étapes 1 à 3 : normaliser, chercher,
 * décider) : le brut d'abord, le singulier ensuite, car l'index garde ses pluriels. Une
 * fiche de l'ANSES rendue ici peut porter un identifiant provisoire. Rien n'est écrit.
 */
class ResolveFoodLabel(private val foods: FoodSearch, private val languages: ContentLanguages) {
    suspend operator fun invoke(label: String): LabelMatch {
        // Relue a chaque appel : les `ViewModel` survivent a un changement de langue.
        val language = languages.current()
        val normalised = normaliseLabel(label, language)
        val direct = candidates(normalised)
        if (direct.isNotEmpty()) return matchFor(direct, normalised)

        val singular = depluralise(normalised, language)
        // Un second essai identique rendrait la meme chose.
        val retried = if (singular == normalised) emptyList() else candidates(singular)
        return matchFor(retried, singular)
    }

    /**
     * Un instantané de la recherche. Limite large, pour que la troncature du port ne décide
     * de rien.
     */
    private suspend fun candidates(query: String): List<Food> = foods.search(query, limit = CANDIDATE_LIMIT).first()
}

private const val CANDIDATE_LIMIT = 20
