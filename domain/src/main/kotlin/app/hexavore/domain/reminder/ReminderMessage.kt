package app.hexavore.domain.reminder

import app.hexavore.domain.diary.DishId
import app.hexavore.domain.progress.GrowthKind

/**
 * Les phrases d'un rappel, à la voix de ce qui pousse. Chacune dit ce qu'elle demande ;
 * l'adaptateur les écrit. Jamais le poids, jamais un reproche, jamais un bravo pour un
 * déficit ; jamais le joker, même un soir où il couvre la série.
 */
enum class ReminderLine(val reminder: Reminder, val needs: Need = Need.NOTHING) {
    BREAKFAST_HELLO(Reminder.BREAKFAST),
    BREAKFAST_SENTENCE(Reminder.BREAKFAST),
    BREAKFAST_AGAIN(Reminder.BREAKFAST, Need.AGAIN),
    BREAKFAST_GROW(Reminder.BREAKFAST),
    LUNCH_SENTENCE(Reminder.LUNCH),
    LUNCH_LEFT(Reminder.LUNCH, Need.KCAL_LEFT),
    LUNCH_AGAIN(Reminder.LUNCH, Need.AGAIN),
    LUNCH_GROW(Reminder.LUNCH),
    DINNER_LAST(Reminder.DINNER),
    DINNER_LEFT(Reminder.DINNER, Need.KCAL_LEFT),
    DINNER_AGAIN(Reminder.DINNER, Need.AGAIN),
    DINNER_GROW(Reminder.DINNER),

    /** Les phrases de la série disent toutes que la journée est vide, dîner compris. */
    STREAK_TOGETHER(Reminder.STREAK),
    STREAK_NEXT(Reminder.STREAK),
    STREAK_TONIGHT(Reminder.STREAK),

    WEIGHING_ASK(Reminder.WEIGHING),

    RETURN_THREE(Reminder.RETURN, Need.ABSENT_THREE),
    RETURN_WEEK(Reminder.RETURN, Need.ABSENT_WEEK),

    STAGE_REACHED(Reminder.STAGE),

    FADING_ONE(Reminder.FADING),

    ADJUSTMENT_READY(Reminder.ADJUSTMENT),
    ;

    /** Ce qu'une phrase cite, sans quoi elle ne se dit pas. */
    enum class Need { NOTHING, KCAL_LEFT, AGAIN, ABSENT_THREE, ABSENT_WEEK }

    companion object {
        /**
         * La phrase la moins récemment dite parmi celles qui ont ce qu'elles demandent :
         * jamais deux fois de suite la même tant qu'une autre peut parler.
         */
        fun pick(reminder: Reminder, available: Set<Need>, posts: List<ReminderPost>): ReminderLine {
            val lastSaid = posts.mapNotNull { post -> post.line?.let { it to post.at } }.toMap()
            return entries
                .filter { it.reminder == reminder && it.needs in available }
                .minBy { lastSaid[it]?.toEpochMilli() ?: Long.MIN_VALUE }
        }
    }
}

/** Le plat d'hier au même moment, que « Comme hier » rouvre en validation. */
data class AgainDish(val id: DishId, val name: String)

/** Ce que dit un rappel qui sonne, et les boutons qu'il porte. */
data class ReminderMessage(
    val reminder: Reminder,
    /** `null` pour l'annonce de la pause, qui a sa phrase et aucun bouton. */
    val line: ReminderLine?,
    val kind: GrowthKind,
    val streakDays: Int = 0,
    val kcalLeft: Int? = null,
    val again: AgainDish? = null,
    /** Une clé d'IA est réglée : le bouton « Photo » ouvre l'appareil photo. */
    val photo: Boolean = false,
    /** L'étape montrée en image : seulement pour l'étape atteinte, sinon 0 et aucune image. */
    val stage: Int = 0,
)

/**
 * Le retour sonne au troisième jour sans repas noté, puis à la semaine, et se tait ensuite.
 * `null` pour toute autre durée : c'est ce qui décide si le retour sonne aujourd'hui.
 */
fun returnAfter(absentDays: Int?): ReminderLine.Need? = when (absentDays) {
    RETURN_AFTER_THREE -> ReminderLine.Need.ABSENT_THREE
    RETURN_AFTER_WEEK -> ReminderLine.Need.ABSENT_WEEK
    else -> null
}

private const val RETURN_AFTER_THREE = 3
private const val RETURN_AFTER_WEEK = 7
