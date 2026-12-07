package app.hexavore.domain.usecase

import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalId
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.profile.Profiles
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.profile.WeightLog
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * Une correction du profil, telle que l'écran la présente.
 *
 * [daily] vient de l'appelant et n'est pas recalculé : ce qui est montré est ce qui est
 * écrit, et un objectif manuel ne sort d'aucun calcul. [origin] décide du reste ; le poids
 * visé et l'échéance sont gardés dans les deux modes comme cap annoncé.
 */
data class GoalRevision(
    val profile: UserProfile,
    val request: GoalRequest,
    val daily: DailyGoal,
    val origin: GoalOrigin,
)

/**
 * Corrige le profil et l'objectif qui en découle. Un objectif corrigé est une **ligne de
 * plus** ([Goals.replace]). Ordre de l'onboarding : profil, pesée, objectif.
 */
class ReviseGoal(
    private val profiles: Profiles,
    private val weights: WeightLog,
    private val goals: Goals,
    private val clock: Clock,
    private val ids: IdGenerator,
) {
    suspend operator fun invoke(revision: GoalRevision) {
        val today = clock.today()

        profiles.save(revision.profile)
        recordWeighing(revision.request.currentWeightKg, today)

        val next = revision.toGoal(GoalId(ids.next()), today)
        val current = goals.observeCurrent().first()

        // Rien de neuf : pas de nouvelle version.
        if (current == null || !current.sameAimAs(next)) goals.replace(next)
    }

    /**
     * Le poids affiché n'est pas réécrit à la date du jour : ce serait affirmer une pesée
     * qui n'a pas eu lieu.
     */
    private suspend fun recordWeighing(weightKg: Double, today: LocalDate) {
        val latest = weights.observeLatest().first()
        if (latest?.weightKg != weightKg) weights.record(WeightEntry(today, weightKg))
    }
}

private fun GoalRevision.toGoal(id: GoalId, today: LocalDate) = Goal(
    id = id,
    startedAt = today,
    origin = origin,
    strategy = request.strategy,
    targetWeightKg = request.targetWeightKg,
    targetDate = request.targetDate,
    daily = daily,
)
