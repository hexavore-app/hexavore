package app.hexavore.integration.ai.di

import android.content.Context
import app.hexavore.domain.ai.AiProbe
import app.hexavore.domain.ai.AiSettings
import app.hexavore.domain.ai.AiUsageLog
import app.hexavore.domain.ai.CatalogueTool
import app.hexavore.domain.ai.FoodRecognizer
import app.hexavore.domain.ai.NotingRecognizer
import app.hexavore.domain.ai.NutritionEstimator
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.language.ContentLanguages
import app.hexavore.domain.notice.KeyRejection
import app.hexavore.integration.ai.AiPrompts
import app.hexavore.integration.ai.AnthropicRecognizer
import app.hexavore.integration.ai.AssetSystemPrompt
import app.hexavore.integration.ai.ConfiguredRecognizer
import app.hexavore.integration.ai.GeminiRecognizer
import app.hexavore.integration.ai.OpenAiCompatibleRecognizer
import app.hexavore.integration.ai.ProviderRecognizers
import app.hexavore.integration.ai.SystemPrompt
import app.hexavore.integration.ai.deepPromptAsset
import app.hexavore.integration.ai.estimatePromptAsset
import app.hexavore.integration.ai.extractPromptAsset
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

/**
 * Lie les ports du domaine ; le client, les DTO et les fournisseurs restent internes.
 * [NetworkLog] vient de `:app`, qui sait s'il est en `debug`.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object AiModule {
    @Provides
    @Singleton
    @Named(EXTRACT_PROMPT)
    fun systemPrompt(@ApplicationContext context: Context, languages: ContentLanguages): SystemPrompt =
        AssetSystemPrompt(context, languages, ::extractPromptAsset)

    @Provides
    @Singleton
    @Named(ESTIMATE_PROMPT)
    fun estimatePrompt(@ApplicationContext context: Context, languages: ContentLanguages): SystemPrompt =
        AssetSystemPrompt(context, languages, ::estimatePromptAsset)

    @Provides
    @Singleton
    @Named(DEEP_PROMPT)
    fun deepPrompt(@ApplicationContext context: Context, languages: ContentLanguages): SystemPrompt =
        AssetSystemPrompt(context, languages, ::deepPromptAsset)

    /** Les trois prompts, en un objet. */
    @Provides
    @Singleton
    fun prompts(
        @Named(EXTRACT_PROMPT) extract: SystemPrompt,
        @Named(ESTIMATE_PROMPT) estimate: SystemPrompt,
        @Named(DEEP_PROMPT) deep: SystemPrompt,
    ) = AiPrompts(extract, estimate, deep)

    /** Une seule instance pour analyser et sonder : le même chemin. */
    @Provides
    @Singleton
    fun configured(
        settings: AiSettings,
        languages: ContentLanguages,
        usage: AiUsageLog,
        catalogue: CatalogueTool,
        apis: AiApis,
        prompts: AiPrompts,
        dispatchers: DispatcherProvider,
    ): ConfiguredRecognizer = ConfiguredRecognizer(
        settings = settings,
        languages = languages,
        usage = usage,
        catalogue = catalogue,
        providers = ProviderRecognizers(
            anthropic = AnthropicRecognizer(apis.anthropic, prompts, dispatchers),
            gemini = GeminiRecognizer(apis.gemini, prompts, dispatchers),
            // OpenAI prend un schema complet, les autres non.
            openAi = openAiLike(apis, prompts, dispatchers, strictSchema = true),
            compatible = openAiLike(apis, prompts, dispatchers, strictSchema = false),
        ),
    )

    /**
     * Le reconnaisseur, enveloppé de ce qui retient un refus de clé : la règle posée une
     * fois pour tous les écrans.
     */
    @Provides
    fun recognizer(configured: ConfiguredRecognizer, rejection: KeyRejection): FoodRecognizer =
        NotingRecognizer(configured, rejection)

    @Provides
    fun probe(configured: ConfiguredRecognizer): AiProbe = configured

    /** Le repli de l'étape 4, servi par le même objet et donc par le même fournisseur. */
    @Provides
    fun estimator(configured: ConfiguredRecognizer): NutritionEstimator = configured
}

/** Les qualificatifs des prompts, pour ne pas les intervertir. */
private const val EXTRACT_PROMPT = "extract"
private const val ESTIMATE_PROMPT = "estimate"

/** Le troisieme prompt : celui qui parle des deux outils. */
private const val DEEP_PROMPT = "deep"

/** Les fournisseurs qui parlent la langue d'OpenAI ; seul `strictSchema` change. */
private fun openAiLike(apis: AiApis, prompts: AiPrompts, dispatchers: DispatcherProvider, strictSchema: Boolean) =
    OpenAiCompatibleRecognizer(apis.openAi, prompts.extract, prompts.estimate, dispatchers, strictSchema)
