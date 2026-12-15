package app.hexavore.domain.diary

import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.MacroTotals
import app.hexavore.domain.progress.PerfectDay
import java.time.LocalDate
import java.time.ZoneId

/** Un plat et ses six totaux, calculés ici une fois pour que deux écrans ne divergent pas. */
data class DishSummary(
    val dish: Dish,
    val totals: MacroTotals,
    /** Calculé pour la journée entière : le rang d'un plat dépend de ses voisins ([titles]). */
    val title: DishTitle,
)

/**
 * Ce qu'affiche l'accueil pour une journée. [logged] distingue « rien noté » de « rien
 * mangé » : une journée sans saisie n'est pas une journée à zéro.
 */
data class DaySummary(
    val date: LocalDate,
    /** Le fuseau qui a choisi la journée des plats, pour lire leur heure dans le même. */
    val zone: ZoneId,
    /**
     * L'objectif **actif ce jour-là**, pas celui d'aujourd'hui. `null` avant le premier
     * objectif : l'accueil montre alors les totaux sans jauge.
     */
    val goal: DailyGoal?,
    val totals: MacroTotals,
    val dishes: List<DishSummary>,
    /**
     * `true` quand la journée précède le premier objectif alors qu'un objectif court
     * aujourd'hui. L'accueil n'y relance pas l'onboarding, qu'on a déjà fait.
     */
    val beforeFirstGoal: Boolean = false,
    /**
     * Les cibles (calories, protéines, fibres) dans leur fourchette ([PerfectDay.within]) :
     * l'accueil fait luire un quartier qui y entre. Jamais une limite.
     */
    val inRange: Set<Macro> = emptySet(),
    /** La journée tient-elle sa fourchette à cet instant ([PerfectDay]) ? */
    val perfect: Boolean = false,
) {
    val logged: Boolean get() = dishes.isNotEmpty()
}
