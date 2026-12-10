package app.hexavore.domain.resolution

import app.hexavore.domain.food.SearchText
import app.hexavore.domain.language.ContentLanguage

/**
 * Le libellé du modèle, sous la forme qui interroge l'index : [SearchText.normalise], plus
 * le retrait des articles de tête. Les deux recherches sont conjonctives, donc « du pain »
 * ne trouve rien là où « pain » trouve tout. Un libellé fait d'articles devient vide.
 *
 * @param language la langue du catalogue interrogé.
 */
fun normaliseLabel(raw: String, language: ContentLanguage): String {
    val articles = language.leadingArticles
    return SearchText
        .normalise(raw)
        .split(' ')
        .filter { it.isNotEmpty() }
        .dropWhile { it in articles }
        .joinToString(" ")
}

/**
 * Le libellé au singulier naïf, pour un **second** essai seulement : l'index garde ses
 * pluriels (« haricots verts »), donc on ne retente au singulier qu'après une recherche
 * vide. La règle peut être approximative (« pois » → « poi ») : elle ne s'applique qu'à ce
 * qui ne rendait rien. Les mots de trois lettres ou moins ne sont pas touchés.
 */
fun depluralise(normalisedLabel: String, language: ContentLanguage): String = normalisedLabel
    .split(' ')
    .joinToString(" ") { it.singular(language) }

/**
 * Les articles retirés en tête, sous forme normalisée (« d'orange » → « d orange »).
 * Seulement en tête : « pain de mie » garde son « de ». Pas de `else`.
 */
private val ContentLanguage.leadingArticles: Set<String>
    get() = when (this) {
        ContentLanguage.FRENCH -> FRENCH_ARTICLES
        ContentLanguage.ENGLISH -> ENGLISH_ARTICLES
    }

/** Le singulier naïf d'un mot, selon les règles de sa langue. */
private fun String.singular(language: ContentLanguage): String = when {
    length <= SHORTEST_STEM -> this
    else -> when (language) {
        ContentLanguage.FRENCH -> frenchSingular()
        ContentLanguage.ENGLISH -> englishSingular()
    }
}

/** `-aux` avant `-x`, sans quoi « chevaux » deviendrait « chevau ». */
private fun String.frenchSingular(): String = when {
    endsWith(PLURAL_AUX) -> dropLast(PLURAL_AUX.length) + SINGULAR_AL
    last() in FRENCH_PLURAL_ENDINGS -> dropLast(1)
    else -> this
}

/**
 * `-ss` d'abord (« glass », « bass » ne sont pas des pluriels), puis `-ies` avant `-es`,
 * puis les sifflantes avant le `-s` simple.
 */
private fun String.englishSingular(): String = when {
    endsWith(PLURAL_SS) -> this
    endsWith(PLURAL_IES) -> dropLast(PLURAL_IES.length) + SINGULAR_Y
    ENGLISH_SIBILANT_PLURALS.any { endsWith(it) } -> dropLast(PLURAL_ES.length)
    endsWith(PLURAL_S) -> dropLast(PLURAL_S.length)
    else -> this
}

private val FRENCH_ARTICLES = setOf("de", "du", "des", "d", "le", "la", "les", "un", "une", "l")

/** « some » et « of » vident la requête comme des articles (« a glass of milk »). */
private val ENGLISH_ARTICLES = setOf("the", "a", "an", "of", "some")

private val FRENCH_PLURAL_ENDINGS = setOf('s', 'x')

private const val PLURAL_AUX = "aux"
private const val SINGULAR_AL = "al"

private const val PLURAL_S = "s"
private const val PLURAL_SS = "ss"
private const val PLURAL_ES = "es"
private const val PLURAL_IES = "ies"
private const val SINGULAR_Y = "y"

/** Les finales où le pluriel anglais ajoute `-es` et non `-s`. */
private val ENGLISH_SIBILANT_PLURALS = setOf("ses", "xes", "zes", "ches", "shes", "oes")

/** En deçà, la troncature laisse un préfixe qui ne désigne plus rien. En caractères. */
private const val SHORTEST_STEM = 3
