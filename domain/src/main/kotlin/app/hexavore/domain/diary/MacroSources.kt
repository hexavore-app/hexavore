package app.hexavore.domain.diary

import app.hexavore.domain.nutrition.Macro

/**
 * Un aliment et ce qu'il a apporté d'une macro sur la journée entière (déjeuner et dîner
 * cumulés).
 */
data class MacroSource(val name: String, val value: Double)

/**
 * Ce que la liste ne détaille pas : sans cette ligne, on croirait que les lignes lues font
 * le total.
 */
data class OtherSources(val count: Int, val value: Double)

/**
 * Ce qui a donné une macro dans une journée : [top] ce qui a compté, [others] le reste,
 * [unknown] les aliments dont la valeur manque (donc à corriger).
 */
data class MacroSources(
    val macro: Macro,
    val top: List<MacroSource>,
    val others: OtherSources?,
    val unknown: List<String>,
) {
    val isEmpty: Boolean get() = top.isEmpty() && unknown.isEmpty()

    companion object {
        const val DETAILED: Int = 5
    }
}

/**
 * Ce qui a donné [macro] dans cette journée.
 *
 * Un aliment à valeur inconnue n'est ni classé ni compté : il est nommé dans
 * [MacroSources.unknown]. Un aliment connu à zéro n'est pas une source. Un aliment mesuré
 * deux fois, dont une sans valeur, figure dans les deux listes.
 *
 * @param detailed combien d'aliments sont nommés avant le reste.
 */
fun DaySummary.sourcesOf(macro: Macro, detailed: Int): MacroSources {
    // Par nom affiché : les lignes tapees a la main n'ont pas de fiche.
    val byName = dishes.flatMap { it.dish.entries }.groupBy { it.displayName }

    val known = byName
        .map { (name, entries) -> MacroSource(name, entries.mapNotNull { it.macros[macro] }.sum()) }
        .filter { it.value > 0.0 }
        .sortedByDescending { it.value }

    val rest = known.drop(detailed)

    return MacroSources(
        macro = macro,
        top = known.take(detailed),
        others = if (rest.isEmpty()) null else OtherSources(rest.size, rest.sumOf { it.value }),
        unknown = byName.filterValues { entries -> entries.any { it.macros[macro] == null } }.keys.toList(),
    )
}
