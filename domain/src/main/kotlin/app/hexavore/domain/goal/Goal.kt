package app.hexavore.domain.goal

import java.time.LocalDate

/** Identifiant d'un objectif. UUIDv4 généré côté application. */
@JvmInline
value class GoalId(val value: String)

/**
 * D'où viennent les six chiffres : calculés depuis le profil et le poids visé, ou saisis à
 * la main, et alors plus rien ne les recalcule.
 */
enum class GoalOrigin {
    /** Calculé depuis le profil et l'échéance. Un changement de profil le déplace. */
    CALCULATED,

    /** Saisi à la main. Aucun recalcul n'y touche, quoi qui change ailleurs. */
    MANUAL,

    /** Issu d'une suggestion d'adaptation hebdomadaire, acceptée. */
    ADJUSTMENT,
}

/**
 * Un objectif **daté**, jamais modifié en place : une modification crée une ligne et clôt
 * l'ancienne par [endedAt]. Une journée se compare donc toujours à son propre objectif.
 *
 * **Invariant** : au plus un objectif avec `endedAt == null`, tenu par un index unique
 * partiel. [origin] décide si un recalcul peut y toucher. En mode manuel, [targetWeightKg]
 * et [targetDate] ne pilotent rien : ils décrivent le cap, d'où le journal de poids tire sa
 * trajectoire.
 */
data class Goal(
    val id: GoalId,
    val startedAt: LocalDate,
    val endedAt: LocalDate? = null,
    val origin: GoalOrigin,
    val strategy: GoalStrategy,
    val targetWeightKg: Double? = null,
    val targetDate: LocalDate? = null,
    val daily: DailyGoal,
) {
    /** Celui qui court. Il n'y en a qu'un. */
    val active: Boolean get() = endedAt == null

    /**
     * Vaut-il pour cette journée ? Début inclus, fin exclue : le jour du remplacement
     * appartient au nouveau.
     */
    fun coversOn(date: LocalDate): Boolean = !date.isBefore(startedAt) && (endedAt == null || date.isBefore(endedAt))

    /**
     * Le même cap que [other] ? Identifiant et dates de validité exclus ; [origin] compte.
     * Enregistrer sans rien changer n'écrit donc pas de nouvelle version.
     */
    fun sameAimAs(other: Goal): Boolean = origin == other.origin &&
        strategy == other.strategy &&
        targetWeightKg == other.targetWeightKg &&
        targetDate == other.targetDate &&
        daily == other.daily
}
