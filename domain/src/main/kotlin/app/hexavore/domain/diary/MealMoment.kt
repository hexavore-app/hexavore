package app.hexavore.domain.diary

import java.time.LocalTime

/**
 * Le moment de la journée d'un plat. Il se déduit de l'heure et ne sert qu'à **nommer** le
 * plat ; il ne le range nulle part.
 */
enum class MealMoment {
    BREAKFAST,
    LUNCH,
    SNACK,
    DINNER,
    ;

    companion object {
        /**
         * Le moment d'une heure locale. Les bornes tombent entre deux repas, et la nuit
         * appartient au dîner.
         */
        fun at(time: LocalTime): MealMoment = when {
            time < BREAKFAST_FROM -> DINNER
            time < LUNCH_FROM -> BREAKFAST
            time < SNACK_FROM -> LUNCH
            time < DINNER_FROM -> SNACK
            else -> DINNER
        }
    }
}

private val BREAKFAST_FROM: LocalTime = LocalTime.of(5, 0)
private val LUNCH_FROM: LocalTime = LocalTime.of(11, 0)
private val SNACK_FROM: LocalTime = LocalTime.of(15, 0)
private val DINNER_FROM: LocalTime = LocalTime.of(18, 0)
