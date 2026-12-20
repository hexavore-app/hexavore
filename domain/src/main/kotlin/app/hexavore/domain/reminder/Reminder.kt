package app.hexavore.domain.reminder

import app.hexavore.domain.diary.MealMoment
import kotlinx.coroutines.flow.Flow
import java.time.LocalTime

/**
 * Ce qui a le droit de sonner **hors de l'application**.
 *
 * Une notification coupée au niveau du système ne se rallume pas : d'où la règle, **aucun
 * rappel ne sonne s'il n'a rien à dire** (repas déjà noté, journée notée, aucune série en
 * cours). Trois repas, la série, la pesée et le retour après une absence ; pas de goûter, que
 * tout le monde ne prend pas.
 */
enum class Reminder(
    /**
     * Le moment couvert, `null` pour la série. Un rappel de repas se tait si un plat de ce
     * moment existe déjà, au sens de [MealMoment].
     */
    val moment: MealMoment?,
    /** L'heure à laquelle il sonne, tant que personne ne l'a déplacée ni qu'aucune n'est apprise. */
    val default: LocalTime,
    val channel: ReminderChannel,
    /**
     * Allumé dès l'installation et à la mise à jour, ou éteint tant que la personne ne l'a pas
     * choisi : une notification qu'on n'a pas demandée ne s'allume pas toute seule.
     */
    val onByDefault: Boolean = true,
) {
    BREAKFAST(moment = MealMoment.BREAKFAST, default = MORNING, channel = ReminderChannel.MEALS),
    LUNCH(moment = MealMoment.LUNCH, default = MIDDAY, channel = ReminderChannel.MEALS),
    DINNER(moment = MealMoment.DINNER, default = EVENING, channel = ReminderChannel.MEALS),

    /**
     * La série en danger, en fin de journée. Se tait si la journée est notée ou si aucune
     * série ne court.
     */
    STREAK(moment = null, default = NIGHT, channel = ReminderChannel.STREAK),

    /** La pesée, quand la dernière date d'au moins une semaine. Jamais avant la première. */
    WEIGHING(moment = null, default = WEIGHING_TIME, channel = ReminderChannel.WEIGHT, onByDefault = false),

    /** Le retour après trois jours, puis après une semaine, sans repas noté. */
    RETURN(moment = null, default = RETURN_TIME, channel = ReminderChannel.MEALS, onByDefault = false),

    /** Ce qui pousse a franchi une étape : une fois par étape, le matin. */
    STAGE(moment = null, default = STAGE_TIME, channel = ReminderChannel.PROGRESS, onByDefault = false),

    /** La série est cassée et rien n'est noté aujourd'hui : une fois par cassure. */
    FADING(moment = null, default = FADING_TIME, channel = ReminderChannel.PROGRESS, onByDefault = false),

    /** Une suggestion d'ajustement d'objectif est prête : une fois par suggestion. */
    ADJUSTMENT(moment = null, default = ADJUSTMENT_TIME, channel = ReminderChannel.WEIGHT, onByDefault = false),
}

/**
 * Les canaux, dans l'ordre de priorité (série, repas, poids, progrès) : quand deux rappels se
 * gênent (trois heures d'écart, trois par jour), le premier l'emporte. Android les règle un par un.
 */
enum class ReminderChannel { STREAK, MEALS, WEIGHT, PROGRESS }

/**
 * Les heures par défaut, placées après les repas (on n'a pas le téléphone en main en
 * mangeant). Non écrites sur le disque tant que personne ne les déplace.
 */
private val MORNING: LocalTime = LocalTime.of(8, 0)
private val MIDDAY: LocalTime = LocalTime.of(12, 30)
private val EVENING: LocalTime = LocalTime.of(19, 30)

/** Assez tard pour que la journée soit jouée, assez tôt pour pouvoir encore la noter. */
private val NIGHT: LocalTime = LocalTime.of(21, 0)

/** Le matin, avant la journée, pour une pesée à jeun. */
private val WEIGHING_TIME: LocalTime = LocalTime.of(8, 15)

/** Au milieu du jour, quand on a le temps de noter un repas. */
private val RETURN_TIME: LocalTime = LocalTime.of(12, 45)

/** Le matin, pour que ce qui a grandi la veille se voie dès l'ouverture de la journée. */
private val STAGE_TIME: LocalTime = LocalTime.of(9, 30)

/** En fin de journée, quand la série cassée a encore une chance d'être reprise ce soir. */
private val FADING_TIME: LocalTime = LocalTime.of(19, 0)

/** En fin d'après-midi, après le repas du midi, quand l'adaptation est prête à être lue. */
private val ADJUSTMENT_TIME: LocalTime = LocalTime.of(18, 30)

/** Quand chaque rappel sonne, et lesquels. Tous allumés par défaut. */
data class ReminderSetup(
    val enabled: Set<Reminder> = Reminder.entries.filterTo(mutableSetOf()) { it.onByDefault },
    val times: Map<Reminder, LocalTime> = emptyMap(),
) {
    /** L'heure de ce rappel : celle qu'on a choisie, ou celle par défaut. */
    operator fun get(reminder: Reminder): LocalTime = times[reminder] ?: reminder.default

    /** Ce rappel est-il allumé ? */
    operator fun contains(reminder: Reminder): Boolean = reminder in enabled
}

/**
 * Les heures en vigueur : celle réglée à la main, sinon celle apprise des repas, sinon celle
 * par défaut. Une heure réglée à la main ne bouge plus.
 */
data class ReminderPlan(val setup: ReminderSetup, val learned: Map<Reminder, LocalTime> = emptyMap()) {
    operator fun get(reminder: Reminder): LocalTime = setup.times[reminder] ?: learned[reminder] ?: reminder.default

    /** L'heure vient-elle des repas notés ? */
    fun isLearned(reminder: Reminder): Boolean = reminder !in setup.times && reminder in learned

    /** Réglée à la main : elle sonne même dans le silence de la nuit, puisqu'on l'a demandée. */
    fun isFixed(reminder: Reminder): Boolean = reminder in setup.times

    /** Les rappels allumés et leur heure. */
    val schedule: Map<Reminder, LocalTime>
        get() = setup.enabled.associateWith(::get)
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
    /** Reprend tout : ce qui manque à [schedule] s'annule, le reste se replace. */
    suspend fun reschedule(schedule: Map<Reminder, LocalTime>)
}

/**
 * Ce que l'application a déjà annoncé : l'étape, et le montant de la dernière suggestion. Ce n'est
 * pas un réglage de la personne, donc pas dans [ReminderSettings].
 */
interface ReminderAnnouncements {
    /** `null` tant que la base n'est pas posée (au premier lancement après la mise à jour). */
    suspend fun announcedStage(): Int?

    suspend fun announceStage(stage: Int)

    /** Le montant (en kcal) de la dernière suggestion annoncée. */
    suspend fun announcedAdjustment(): Int?

    suspend fun announceAdjustment(kcal: Int)
}
