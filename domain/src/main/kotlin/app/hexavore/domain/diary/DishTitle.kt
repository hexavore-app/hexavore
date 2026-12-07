package app.hexavore.domain.diary

import java.time.ZoneId

/**
 * Le titre d'un plat : ce que l'utilisateur a écrit ([Named]), ou un moment à traduire
 * ([Moment]). Le domaine n'écrit pas de mots.
 */
sealed interface DishTitle {
    data class Named(val text: String) : DishTitle

    /**
     * Le moment du plat et son rang parmi ceux du même moment ce jour-là : « Déjeuner »,
     * puis « Déjeuner 2 ». Les plats nommés à la main ne comptent pas.
     */
    data class Moment(val moment: MealMoment, val rank: Int) : DishTitle
}

/**
 * Les titres des plats d'une journée, dans leur ordre.
 *
 * @param zone le fuseau du résumé qui les affiche, jamais celui de la machine.
 */
fun List<Dish>.titles(zone: ZoneId): List<DishTitle> {
    val seen = mutableMapOf<MealMoment, Int>()

    return map { dish ->
        val named = dish.title?.takeIf { it.isNotBlank() }
        if (named != null) {
            DishTitle.Named(named)
        } else {
            val moment = dish.momentIn(zone)
            val rank = seen.getOrDefault(moment, 0) + 1
            seen[moment] = rank
            DishTitle.Moment(moment, rank)
        }
    }
}

/** Le moment retenu à la saisie, sinon celui que dit l'heure du plat. */
fun Dish.momentIn(zone: ZoneId): MealMoment = moment ?: MealMoment.at(loggedAt.atZone(zone).toLocalTime())
