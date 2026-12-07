package app.hexavore.di

import app.hexavore.domain.ai.CatalogueTool
import app.hexavore.domain.food.FoodSearch
import app.hexavore.domain.language.ContentLanguages
import app.hexavore.domain.usecase.LookUpCandidates
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Le catalogue tel qu'un modèle l'interroge, assemblé par `:app`. */
@Module
@InstallIn(SingletonComponent::class)
object ToolingModule {
    @Provides
    fun catalogueTool(foods: FoodSearch, languages: ContentLanguages): CatalogueTool =
        LookUpCandidates(foods, languages)
}
