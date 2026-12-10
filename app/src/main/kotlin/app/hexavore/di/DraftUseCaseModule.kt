package app.hexavore.di

import app.hexavore.domain.ai.NutritionEstimator
import app.hexavore.domain.ai.PendingProposal
import app.hexavore.domain.food.FoodLookup
import app.hexavore.domain.food.FoodSearch
import app.hexavore.domain.language.ContentLanguages
import app.hexavore.domain.usecase.AddFoodLine
import app.hexavore.domain.usecase.CreateDraft
import app.hexavore.domain.usecase.GetDishDraft
import app.hexavore.domain.usecase.GetFavoriteDraft
import app.hexavore.domain.usecase.OpenDraft
import app.hexavore.domain.usecase.ResolveFoodLabel
import app.hexavore.domain.usecase.ResolveRecognition
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** L'ouverture d'un brouillon : ce que l'écran de validation reçoit, d'où qu'il vienne. */
@Module
@InstallIn(SingletonComponent::class)
object DraftUseCaseModule {
    /** Les entrées de l'écran de validation, en un objet. */
    @Provides
    fun openDraft(
        dishes: GetDishDraft,
        favorites: GetFavoriteDraft,
        create: CreateDraft,
        foods: FoodLookup,
        pending: PendingProposal,
    ): OpenDraft = OpenDraft(dishes, favorites, create, foods, pending)

    /**
     * La résolution d'une proposition et le résolveur de libellés : ils fabriquent un
     * brouillon.
     */
    @Provides
    fun resolveRecognition(
        resolve: ResolveFoodLabel,
        create: CreateDraft,
        estimate: NutritionEstimator,
        languages: ContentLanguages,
    ): ResolveRecognition = ResolveRecognition(resolve, create, estimate, languages)

    @Provides
    fun resolveFoodLabel(foods: FoodSearch, languages: ContentLanguages): ResolveFoodLabel =
        ResolveFoodLabel(foods, languages)

    @Provides
    fun addFoodLine(foods: FoodLookup, create: CreateDraft): AddFoodLine = AddFoodLine(foods, create)
}
