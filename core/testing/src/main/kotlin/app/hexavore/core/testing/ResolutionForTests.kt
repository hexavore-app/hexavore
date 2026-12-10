package app.hexavore.core.testing

import app.hexavore.domain.ai.EstimationOutcome
import app.hexavore.domain.ai.NutritionEstimator
import app.hexavore.domain.food.FoodSearch
import app.hexavore.domain.usecase.CreateDraft
import app.hexavore.domain.usecase.ResolveFoodLabel
import app.hexavore.domain.usecase.ResolveRecognition
import java.time.LocalDate

/**
 * La résolution pour les écrans qui analysent, sans estimateur par défaut et sur un
 * catalogue vide : toute ligne part à l'étape 4 et garde son nom et sa quantité.
 */
fun resolutionForTests(
    catalogue: FoodSearch = InMemoryFoodCatalog(),
    estimate: NutritionEstimator = NutritionEstimator { EstimationOutcome.Estimated(emptyList()) },
): ResolveRecognition {
    val clock = FixedClock.atNoon(LocalDate.of(2026, 10, 25))
    return ResolveRecognition(
        resolve = ResolveFoodLabel(catalogue, FixedLanguage()),
        create = CreateDraft(clock, SequentialIdGenerator(), InMemorySelectedDay(clock.today())),
        estimate = estimate,
        languages = FixedLanguage(),
    )
}
