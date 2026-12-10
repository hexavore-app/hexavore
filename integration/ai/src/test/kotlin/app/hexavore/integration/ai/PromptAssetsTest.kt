package app.hexavore.integration.ai

import app.hexavore.domain.language.ContentLanguage
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Chaque version de prompt déclarée a son fichier : aucun compilateur ne relie les deux, et
 * un fichier absent échoue en silence (l'estimation n'a ainsi jamais eu lieu pendant cinq
 * semaines). Le test lit le dépôt : pas d'`AssetManager` en JVM.
 */
class PromptAssetsTest {
    @Test
    fun `chaque prompt declare existe`() {
        val manquants = ContentLanguage.entries.flatMap { langue ->
            listOf(
                extractPromptAsset(langue),
                estimatePromptAsset(langue),
                deepPromptAsset(langue),
            )
        }.filterNot { File(ASSETS, it).exists() }

        assertTrue(
            manquants.isEmpty(),
            "des prompts sont declares sans fichier : $manquants",
        )
    }

    /** Aucun fichier de prompt sans version qui le déclare. */
    @Test
    fun `aucun prompt ne dort sans etre declare`() {
        val declares = ContentLanguage.entries.flatMap { langue ->
            listOf(extractPromptAsset(langue), estimatePromptAsset(langue), deepPromptAsset(langue))
        }.map { it.substringAfterLast('/') }.toSet()

        val orphelins = File(ASSETS, DOSSIER).listFiles().orEmpty()
            .map { it.name }
            .filterNot { it in declares }

        assertTrue(orphelins.isEmpty(), "des prompts ne servent a personne : $orphelins")
    }

    private companion object {
        val ASSETS = File("src/main/assets")
        const val DOSSIER = "prompts"
    }
}
