package app.hexavore.domain.usecase

import app.hexavore.domain.ai.EstimatedFood
import app.hexavore.domain.ai.EstimationOutcome
import app.hexavore.domain.ai.NutritionEstimator
import app.hexavore.domain.ai.Recognition
import app.hexavore.domain.ai.RecognizedItem
import app.hexavore.domain.diary.DraftLine
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.QuantityUnit
import app.hexavore.domain.diary.Suggestion
import app.hexavore.domain.food.Food
import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.language.ContentLanguages
import app.hexavore.domain.nutrition.NutrientValues
import app.hexavore.domain.resolution.MatchVerdict
import app.hexavore.domain.resolution.PlausibleLine
import app.hexavore.domain.resolution.convertToGrams
import app.hexavore.domain.resolution.normaliseLabel

/**
 * Ce qu'une reconnaissance devient : un brouillon, ligne par ligne.
 *
 * Identifier l'aliment d'abord, convertir la quantité ensuite (la portion de la fiche
 * l'emporte sur le forfait). Puis l'étape 4, en un appel groupé, pour ce que le catalogue
 * n'a pas rejoint. Rien n'est écrit, et une estimation n'entre jamais au catalogue. Appelé
 * par l'analyse, pour que l'estimation attende sous le même indicateur.
 */
class ResolveRecognition(
    private val resolve: ResolveFoodLabel,
    private val create: CreateDraft,
    private val estimate: NutritionEstimator,
    private val languages: ContentLanguages,
) {
    /** @param onEstimating appelé juste avant l'étape 4, seulement si elle part. */
    suspend operator fun invoke(
        recognition: Recognition,
        source: EntrySource,
        onEstimating: suspend () -> Unit = {},
    ): EntryDraft {
        // Une langue pour toute la reconnaissance, sinon un plat pourrait etre moitie
        // francais.
        val language = languages.current()
        val resolved = recognition.items.map { resolveLine(it, language) }
        return create(source, resolved.completedByEstimate(language, onEstimating))
    }

    /**
     * Une ligne résolue. Un libellé non résolu donne quand même une ligne, avec son nom et
     * sa quantité.
     */
    private suspend fun resolveLine(item: RecognizedItem, language: ContentLanguage): DraftLine {
        // Le choix du modele l'emporte, sans recherche pour le contredire.
        item.chosen?.let { return chosenLine(item, it, language) }

        val match = resolve(item.label)
        val converted = convertToGrams(item.quantity, item.unit, language, match.food, estimated = item.grams)
        val line = match.food?.let(create::line) ?: create.line().copy(name = item.label)

        val measured = line.measured(converted.grams, QuantityUnit.Gram)

        return measured.copy(
            suggestion = Suggestion(
                confidence = item.confidence,
                verdict = match.verdict,
                alternatives = match.alternatives,
                estimated = converted.guessed || measured.implausible(converted.grams),
            ),
        )
    }

    /**
     * Un poids qui ne décrit aucune portion, ou six zéros : la ligne prend le marqueur de
     * l'estimé.
     */
    private fun DraftLine.implausible(grams: Double): Boolean =
        PlausibleLine.suspiciousWeight(grams) || PlausibleLine.emptyValues(values)

    /**
     * La ligne d'une fiche désignée par le modèle : verdict `AUTOMATIC`, sans alternatives,
     * valeurs de la table. La confiance reste celle du modèle sur son identification.
     */
    private fun chosenLine(item: RecognizedItem, food: Food, language: ContentLanguage): DraftLine {
        val converted = convertToGrams(item.quantity, item.unit, language, food, estimated = item.grams)
        val measured = create.line(food).measured(converted.grams, QuantityUnit.Gram)
        return measured
            .copy(
                suggestion = Suggestion(
                    confidence = item.confidence,
                    verdict = MatchVerdict.AUTOMATIC,
                    alternatives = emptyList(),
                    // Meme sur une fiche choisie par le modele.
                    estimated = converted.guessed || measured.implausible(converted.grams),
                ),
            )
    }

    /**
     * Complète par le modèle les lignes sans énergie, en un seul appel, et aucun si tout
     * est résolu. Un échec laisse les lignes vides (inconnu, jamais zéro), que l'écran
     * signale.
     */
    private suspend fun List<DraftLine>.completedByEstimate(
        language: ContentLanguage,
        onEstimating: suspend () -> Unit,
    ): List<DraftLine> {
        // Toute ligne sans energie, quelle que soit la raison (fiche choisie vide, verdict
        // `REVIEW` sur une fiche sans valeurs).
        val unresolved = filter { it.values.kcal == null }
        // Une liste vide ne part jamais sur le reseau : c'est le cas courant.
        val foods = if (unresolved.isEmpty()) emptyList() else estimated(unresolved, onEstimating)
        if (foods.isEmpty()) return this

        val byLabel = foods.associateBy { normaliseLabel(it.label, language) }
        // Le rang en filet quand les libelles ne se rejoignent pas.
        val byRank = foods.takeIf { it.size == unresolved.size }
        val rank = unresolved.withIndex().associate { (index, line) -> line to index }

        return map { line ->
            val found = byLabel[normaliseLabel(line.name, language)]
                ?: rank[line]?.let { byRank?.get(it) }
            found?.let { line.estimatedFrom(it.per100g) } ?: line
        }
    }

    /** L'appel de l'étape 4, annoncé avant de partir. */
    private suspend fun estimated(unresolved: List<DraftLine>, onEstimating: suspend () -> Unit): List<EstimatedFood> {
        onEstimating()
        val outcome = estimate.estimate(unresolved.map { it.name })
        return (outcome as? EstimationOutcome.Estimated)?.foods.orEmpty()
    }

    /**
     * La ligne remplie depuis une estimation. [DraftLine.reference] est posée d'abord, pour
     * que la quantité recalcule. Ni `foodId` ni fiche : l'estimation reste hors du
     * catalogue.
     */
    private fun DraftLine.estimatedFrom(per100g: NutrientValues): DraftLine = copy(reference = per100g)
        .measured(quantity, unit)
        .copy(suggestion = suggestion?.copy(estimatedMacros = true))
}
