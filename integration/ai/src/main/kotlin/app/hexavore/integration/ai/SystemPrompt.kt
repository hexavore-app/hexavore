package app.hexavore.integration.ai

import android.content.Context
import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.language.ContentLanguages
import java.util.concurrent.ConcurrentHashMap

/**
 * Le prompt système. Un port : le texte vit dans un asset (un `Context`), et tous les
 * fournisseurs partagent le même. La langue n'en est pas un paramètre : c'est celle en
 * vigueur.
 */
fun interface SystemPrompt {
    fun text(): String
}

/** Le prompt lu dans les assets, versionné dans le nom du fichier. */
internal class AssetSystemPrompt(
    private val context: Context,
    private val languages: ContentLanguages,
    private val asset: (ContentLanguage) -> String,
) : SystemPrompt {
    /**
     * Un texte par langue, lu une fois. `ConcurrentHashMap` : deux analyses lisent
     * ensemble.
     */
    private val cached = ConcurrentHashMap<ContentLanguage, String>()

    override fun text(): String = cached.computeIfAbsent(languages.current()) { language ->
        context.assets.open(asset(language)).use { it.readBytes().decodeToString() }
    }
}

/**
 * La version du prompt d'extraction, son nom de fichier (la langue comprise), notée avec
 * chaque analyse. Une version par prompt. La quatrième dit que `quantity` compte des
 * grammes en G et des pièces en PIECE.
 */
val ContentLanguage.extractPromptVersion: String
    get() = when (this) {
        ContentLanguage.FRENCH -> "fr_v4"
        ContentLanguage.ENGLISH -> "en_v3"
    }

/**
 * La version du prompt d'estimation. La troisième : tout ce qui se mange s'estime,
 * l'omission est réservée à ce qui ne nomme rien de mangeable.
 */
val ContentLanguage.estimatePromptVersion: String
    get() = when (this) {
        ContentLanguage.FRENCH -> "fr_v3"
        ContentLanguage.ENGLISH -> "en_v2"
    }

/** Le prompt d'extraction : identifier des aliments et estimer des quantités. */
internal fun extractPromptAsset(language: ContentLanguage) = "prompts/extract_${language.extractPromptVersion}.txt"

/** Le prompt d'estimation, à part : chaque reconnaissance ne paie pas ses consignes. */
internal fun estimatePromptAsset(language: ContentLanguage) = "prompts/estimate_${language.estimatePromptVersion}.txt"

/**
 * Le prompt de l'analyse approfondie, à part : un outil décrit sans être déclaré se fait
 * annoncer. Son début est celui de l'extraction : quand l'un bouge, relire l'autre.
 */
internal val ContentLanguage.deepPromptVersion: String
    get() = when (this) {
        ContentLanguage.FRENCH -> "fr_v3"
        ContentLanguage.ENGLISH -> "en_v2"
    }

internal fun deepPromptAsset(language: ContentLanguage) = "prompts/deep_${language.deepPromptVersion}.txt"

/** Les trois textes communs : extraction, estimation, analyse approfondie. */
internal data class AiPrompts(val extract: SystemPrompt, val estimate: SystemPrompt, val deep: SystemPrompt)
