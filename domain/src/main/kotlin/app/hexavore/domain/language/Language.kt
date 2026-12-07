package app.hexavore.domain.language

import kotlinx.coroutines.flow.Flow

/**
 * La langue des **données** : colonne de libellés CIQUAL, articles, prompts, champ Open
 * Food Facts. Pas celle de l'interface, qui relève des ressources Android.
 *
 * Des `when` sans `else` : une nouvelle langue ne compile pas tant qu'elle n'a pas tout.
 * Repli sur l'anglais, comme `values/`.
 *
 * @property tag l'étiquette BCP 47, sans région.
 */
enum class ContentLanguage(val tag: String) {
    ENGLISH("en"),
    FRENCH("fr"),
    ;

    companion object {
        /** Le repli quand le système ne demande aucune langue connue : l'anglais. */
        val FALLBACK: ContentLanguage = ENGLISH

        /** La langue d'une étiquette (`fr-CA`, `fr_FR`, `FR` → français), ou `null`. */
        fun ofTag(tag: String?): ContentLanguage? {
            val language = tag?.takeWhile { it != '-' && it != '_' }?.lowercase() ?: return null
            return entries.firstOrNull { it.tag == language }
        }

        /**
         * La première langue du système que l'application sait écrire, en parcourant toute
         * la liste, comme Android pour ses ressources.
         */
        fun detect(systemLanguages: List<String>): ContentLanguage =
            systemLanguages.firstNotNullOfOrNull(::ofTag) ?: FALLBACK
    }
}

/**
 * Le réglage de langue. [Chosen] porte une langue, donc les choix se déduisent de
 * [ContentLanguage]. [System] est un choix durable.
 *
 * @property code ce qui est écrit dans les préférences, stable.
 */
sealed interface LanguageMode {
    val code: String

    /** Ce que l'application faisait avant qu'on puisse choisir, et le défaut. */
    data object System : LanguageMode {
        override val code: String = "system"
    }

    /** Une langue imposée, quel que soit le réglage du téléphone. */
    data class Chosen(val language: ContentLanguage) : LanguageMode {
        override val code: String get() = language.tag
    }

    companion object {
        /** Les choix de l'écran, construits depuis [ContentLanguage]. */
        val ALL: List<LanguageMode> = listOf(System) + ContentLanguage.entries.map(::Chosen)

        /** Le réglage d'un code, ou [System] pour un code inconnu. */
        fun ofCode(code: String?): LanguageMode = ALL.firstOrNull { it.code == code } ?: System
    }
}

/**
 * Quelle langue lire. Fonction pure : le système arrive en paramètre.
 *
 * @param systemLanguages les langues du système, par ordre de préférence (BCP 47).
 */
fun LanguageMode.resolve(systemLanguages: List<String>): ContentLanguage = when (this) {
    is LanguageMode.Chosen -> language
    LanguageMode.System -> ContentLanguage.detect(systemLanguages)
}

/**
 * Les langues du **système**, pas de l'application : sur Android 13, celle-ci place la
 * langue imposée en tête.
 */
fun interface SystemLanguages {
    fun tags(): List<String>
}

/**
 * La langue de contenu en vigueur, lue sans suspendre. Relue à chaque appel : les
 * `ViewModel` survivent à un changement de langue.
 */
fun interface ContentLanguages {
    fun current(): ContentLanguage
}

/**
 * Le réglage de langue, et son application. À part d'`AppearanceSettings` : c'est la
 * plateforme qui l'applique, et depuis Android 13 elle le retient elle-même.
 */
interface LanguageSettings {
    /**
     * Le réglage en vigueur, relu à chaque abonnement : Android 13 permet de le changer
     * depuis ses propres réglages.
     */
    fun observe(): Flow<LanguageMode>

    /** Applique la langue, et la note pour le prochain démarrage. */
    suspend fun choose(mode: LanguageMode)

    /**
     * Réapplique la langue notée au démarrage, avant la première activité, sous Android 13
     * seulement. Au-delà, la plateforme l'a déjà fait.
     */
    fun restore()
}
