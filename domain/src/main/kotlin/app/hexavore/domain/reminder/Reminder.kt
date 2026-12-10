package app.hexavore.domain.reminder

import app.hexavore.domain.diary.MealMoment
import kotlinx.coroutines.flow.Flow
import java.time.LocalTime

/**
 * Ce qui a le droit de sonner **hors de l'application**.
 *
 * Une notification coupée au niveau du système ne se rallume pas : d'où la règle, **aucun
 * rappel ne sonne s'il n'a rien à dire** (repas déjà noté, journée notée, aucune série en
 * cours). Trois repas et la série ; pas de goûter, que tout le monde ne prend pas.
 */
enum class Reminder(
    /**
     * Le moment couvert, `null` pour la série. Un rappel de repas se tait si un plat de ce
     * moment existe déjà, au sens de [MealMoment].
     */
    val moment: MealMoment?,
    /** L'heure à laquelle il sonne, tant que personne ne l'a déplacée. */
    val default: LocalTime,
) {
    BREAKFAST(moment = MealMoment.BREAKFAST, default = MORNING),
    LUNCH(moment = MealMoment.LUNCH, default = MIDDAY),
    DINNER(moment = MealMoment.DINNER, default = EVENING),

    /**
     * La série en danger, en fin de journée. Se tait si la journée est notée ou si aucune
     * série ne court.
     */
    STREAK(moment = null, default = NIGHT),
}

/**
 * Les heures par défaut, placées après les repas (on n'a pas le téléphone en main en
 * mangeant). Non écrites sur le disque tant que personne ne les déplace.
 */
private val MORNING: LocalTime = LocalTime.of(8, 0)
private val MIDDAY: LocalTime = LocalTime.of(12, 30)
private val EVENING: LocalTime = LocalTime.of(19, 30)

/** Assez tard pour que la journée soit jouée, assez tôt pour pouvoir encore la noter. */
private val NIGHT: LocalTime = LocalTime.of(21, 0)

/** Quand chaque rappel sonne, et lesquels. Tous allumés par défaut. */
data class ReminderSetup(
    val enabled: Set<Reminder> = Reminder.entries.toSet(),
    val times: Map<Reminder, LocalTime> = emptyMap(),
) {
    /** L'heure de ce rappel : celle qu'on a choisie, ou celle par défaut. */
    operator fun get(reminder: Reminder): LocalTime = times[reminder] ?: reminder.default

    /** Ce rappel est-il allumé ? */
    operator fun contains(reminder: Reminder): Boolean = reminder in enabled
}

/** Ce que l'utilisateur a réglé. */
interface ReminderSettings {
    fun observe(): Flow<ReminderSetup>

    suspend fun current(): ReminderSetup

    suspend fun setEnabled(reminder: Reminder, enabled: Boolean)

    suspend fun setTime(reminder: Reminder, time: LocalTime)

    /**
     * A-t-on déjà demandé la permission de notifier ? Une fois seulement : au-delà de deux
     * refus, Android ne montre plus rien. Posée à la fin de l'onboarding, ou à la première
     * ouverture de l'accueil pour une installation plus ancienne.
     */
    suspend fun permissionAsked(): Boolean

    suspend fun markPermissionAsked()
}

/**
 * Les rappels déjà affichés. Ouvrir l'application les rend caducs : une notification de 8 h
 * ne doit pas rester pendant qu'on note son petit-déjeuner.
 */
fun interface PostedReminders {
    /** Retire ce qui est affiché. Ne fait rien quand il n'y a rien. */
    fun clear()
}

/**
 * Ce qui place les rappels dans le temps, hors de l'application. Le domaine dit lesquels et
 * à quelle heure ; l'adaptateur gère la plateforme.
 */
interface ReminderScheduler {
    /** Reprend tout : ce qui est éteint s'annule, ce qui est allumé se replace. */
    suspend fun reschedule(setup: ReminderSetup)
}
