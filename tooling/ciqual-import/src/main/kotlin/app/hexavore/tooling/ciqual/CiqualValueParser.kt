package app.hexavore.tooling.ciqual

/**
 * Une teneur CIQUAL lue : [Known], [Unknown], ou [Unrecognised], une écriture inconnue qui
 * fait échouer l'import (rangée avec l'inconnu, une convention nouvelle effacerait des
 * milliers de valeurs en silence).
 */
sealed interface CiqualValue {
    /** Une teneur exploitable, dans l'unité de sa colonne. */
    data class Known(val amount: Double) : CiqualValue

    /** L'ANSES dit qu'elle ne sait pas. **Jamais zéro.** */
    data object Unknown : CiqualValue

    /** Une écriture que ce parseur ne connaît pas. Fait échouer l'import. */
    data class Unrecognised(val raw: String) : CiqualValue
}

/**
 * Le parseur des teneurs CIQUAL.
 *
 * | Écriture | Résultat | Pourquoi | |---|---|---| | `12,5` | `12.5` | Virgule décimale | |
 * `traces` | `0.0` | Mesurée, négligeable | | `< 0,5` | `0.25` | Milieu de l'intervalle | |
 * `-` | inconnu | Non déterminé, différent de zéro | | `NC` | inconnu | Non communiqué | |
 * vide | inconnu | Idem |
 *
 * Le seuil de `<` est quelconque (250 seuils distincts dans l'édition 2025). `NC` et le
 * vide viennent de l'export XLS, traités quand même.
 */
object CiqualValueParser {
    /** Ce que l'ANSES écrit quand la valeur n'a pas été déterminée. */
    private val UNKNOWN_MARKERS = setOf("", "-", "nc")

    /** Présence détectée mais trop faible pour être chiffrée. */
    private const val TRACES = "traces"

    /** Une majoration : `< 0,5` dit que la valeur est quelque part entre 0 et 0,5. */
    private const val BELOW = '<'

    /** Le milieu de l'intervalle : `< 0,5` est une mesure, pas une lacune. */
    private const val MIDPOINT = 0.5

    fun parse(raw: String?): CiqualValue {
        val text = raw.orEmpty().trim()
        val marker = text.lowercase()

        return when {
            marker in UNKNOWN_MARKERS -> CiqualValue.Unknown
            marker == TRACES -> CiqualValue.Known(0.0)
            text.startsWith(BELOW) -> midpoint(text)
            else -> number(text)?.let(CiqualValue::Known) ?: CiqualValue.Unrecognised(text)
        }
    }

    private fun midpoint(text: String): CiqualValue = number(text.drop(1).trim())
        ?.let { CiqualValue.Known(it * MIDPOINT) }
        ?: CiqualValue.Unrecognised(text)

    /**
     * Un nombre décimal, à virgule ou à point (`facteur_Jones` utilise le point). Le reste
     * est une écriture inconnue.
     */
    private fun number(text: String): Double? = text.replace(',', '.').toDoubleOrNull()
}
