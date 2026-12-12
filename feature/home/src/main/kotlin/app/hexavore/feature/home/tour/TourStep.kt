package app.hexavore.feature.home.tour

import androidx.annotation.StringRes
import app.hexavore.domain.nutrition.Macro
import app.hexavore.feature.home.R

/**
 * Les étapes du tour, dans l'ordre du récit. **La clé d'abord** : sans elle, la photo et la
 * phrase, que la fiche promet en premier, ne marchent pas, et la découvrir plus tard dans
 * une barre rouge faisait croire à un piège. Puis ce qu'on obtient, les six compteurs dans
 * le sens du cadran (calories en haut), et les gestes. [AI] ne paraît qu'à qui n'a pas de
 * clé ; [DEGRADED], à la fin, qu'à qui l'a remise à plus tard, pour dire ce qu'il a perdu.
 */
enum class TourStep(
    @StringRes val title: Int,
    @StringRes val body: Int,
    val target: TourTarget?,
    /** Le quartier mis en avant pendant l'étape, s'il y en a un. */
    val macro: Macro? = null,
) {
    /** Sans ancre : c'est une proposition, pas une désignation. */
    AI(R.string.tour_ai_title, R.string.tour_ai_body, null),

    DAY(R.string.tour_day_title, R.string.tour_day_body, TourTarget.DAY),

    CALORIES(R.string.tour_calories_title, R.string.tour_calories_body, TourTarget.HEXAGON, Macro.CALORIES),
    PROTEIN(R.string.tour_protein_title, R.string.tour_protein_body, TourTarget.HEXAGON, Macro.PROTEIN),
    FIBER(R.string.tour_fiber_title, R.string.tour_fiber_body, TourTarget.HEXAGON, Macro.FIBER),
    CARBS(R.string.tour_carbs_title, R.string.tour_carbs_body, TourTarget.HEXAGON, Macro.CARBS),
    SUGARS(R.string.tour_sugars_title, R.string.tour_sugars_body, TourTarget.HEXAGON, Macro.SUGARS),
    FAT(R.string.tour_fat_title, R.string.tour_fat_body, TourTarget.HEXAGON, Macro.FAT),

    CALENDAR(R.string.tour_calendar_title, R.string.tour_calendar_body, TourTarget.CALENDAR),

    DESCRIBE(R.string.tour_describe_title, R.string.tour_describe_body, TourTarget.FIELD),
    PHOTO(R.string.tour_photo_title, R.string.tour_photo_body, TourTarget.CAMERA),
    MORE(R.string.tour_more_title, R.string.tour_more_body, TourTarget.MORE),

    SETTINGS(R.string.tour_settings_title, R.string.tour_settings_body, TourTarget.SETTINGS),

    DEGRADED(R.string.tour_degraded_title, R.string.tour_degraded_body, TourTarget.FIELD),
    ;

    /** L'étape d'après dans l'ordre de l'énumération, ou `null` à la fin. */
    fun next(keyless: Boolean): TourStep? = when (this) {
        // Sans cle, le tour finit par ce qu'on a remis a plus tard.
        SETTINGS -> DEGRADED.takeIf { keyless }
        DEGRADED -> null
        else -> entries[ordinal + 1]
    }
}

/**
 * L'alerte rouge de la barre se tait pendant le tour, sauf à la dernière étape sans clé,
 * qui l'explique.
 */
internal fun TourStep?.hidesKeyWarning(): Boolean = this != null && this != TourStep.DEGRADED
