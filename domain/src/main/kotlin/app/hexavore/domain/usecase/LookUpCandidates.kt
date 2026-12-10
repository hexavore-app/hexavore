package app.hexavore.domain.usecase

import app.hexavore.domain.ai.CatalogueTool
import app.hexavore.domain.ai.FoodCandidate
import app.hexavore.domain.ai.LabelCandidates
import app.hexavore.domain.ai.TOOL_CANDIDATES
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodSearch
import app.hexavore.domain.language.ContentLanguages
import app.hexavore.domain.resolution.depluralise
import app.hexavore.domain.resolution.normaliseLabel
import kotlinx.coroutines.flow.first

/**
 * Ce que le catalogue propose au modèle, libellé par libellé : la recherche de
 * [ResolveFoodLabel] (normaliser, puis singulier si rien), sans score ni verdict, car
 * **choisir est le travail du modèle**. Une fiche sans référence est écartée : il ne
 * pourrait pas la désigner. Rien n'est écrit.
 */
class LookUpCandidates(private val foods: FoodSearch, private val languages: ContentLanguages) : CatalogueTool {
    override suspend fun candidatesFor(labels: List<String>): List<LabelCandidates> =
        labels.map { label -> LabelCandidates(label = label, candidates = search(label)) }

    private suspend fun search(label: String): List<FoodCandidate> {
        val language = languages.current()
        val normalised = normaliseLabel(label, language)
        val direct = candidates(normalised)
        if (direct.isNotEmpty()) return direct

        val singular = depluralise(normalised, language)
        // Un second essai identique rendrait la meme chose.
        return if (singular == normalised) emptyList() else candidates(singular)
    }

    private suspend fun candidates(query: String): List<FoodCandidate> = foods
        .search(query, limit = TOOL_CANDIDATES)
        .first()
        .mapNotNull { it.asCandidate() }
}

/**
 * Une fiche réduite à ce qui aide à choisir, avec le nom **long** (« cru », « égoutté »),
 * ou `null` sans référence.
 */
private fun Food.asCandidate(): FoodCandidate? = sourceRef?.let { FoodCandidate(reference = it, food = this) }
