package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.goal.ADHERENCE_WINDOW_DAYS
import app.hexavore.domain.goal.AdjustmentSettings
import app.hexavore.domain.goal.AdjustmentSetup
import app.hexavore.domain.goal.AdjustmentSuggestion
import app.hexavore.domain.goal.EnergyExpenditureCalculator
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalSafetyPolicy
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.goal.MacroDistributionPolicy
import app.hexavore.domain.goal.adherentOn
import app.hexavore.domain.goal.correctionKcal
import app.hexavore.domain.goal.persistentGap
import app.hexavore.domain.profile.Profiles
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeightAim
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.profile.WeightLog
import app.hexavore.domain.profile.declaredAim
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Ce que l'adaptation hebdomadaire propose, s'il y a lieu. Elle n'écrit rien
 * ([RespondToAdjustment] le fait). Le silence est la norme ; il faut :
 *
 * 1. l'adaptation active, et aucune réponse depuis deux semaines ;
 * 2. au moins dix des quatorze derniers jours notés ;
 * 3. un objectif avec poids cible et échéance ;
 * 4. un écart de plus de 0,15 kg par semaine, deux semaines de suite dans le même sens ;
 * 5. une correction, garde-fous compris, non nulle et dans le bon sens.
 */
class SuggestGoalAdjustment(
    private val weights: WeightLog,
    private val diary: DiaryRepository,
    private val goals: Goals,
    private val profiles: Profiles,
    private val settings: AdjustmentSettings,
    private val clock: Clock,
) {
    /**
     * `null` tant qu'il n'y a rien à dire. Le jour est lu une fois, pour que lecture et
     * fenêtres s'accordent à minuit.
     */
    operator fun invoke(): Flow<AdjustmentSuggestion?> {
        val today = clock.today()

        return combine(
            weights.observeHistory(),
            diary.observeRange(today.minusDays(ADHERENCE_WINDOW_DAYS - 1L), today),
            goals.observeCurrent(),
            profiles.observeProfile(),
            settings.observe(),
        ) { log, dishes, goal, profile, setup ->
            suggestion(Facts(today, log, dishes.map { it.date }.toSet(), goal, profile, setup))
        }
    }

    /** Tout ce qu'il faut savoir pour décider, à un jour donné. */
    private data class Facts(
        val today: LocalDate,
        val log: List<WeightEntry>,
        val noted: Set<LocalDate>,
        val goal: Goal?,
        val profile: UserProfile?,
        val setup: AdjustmentSetup,
    )

    /** Ce dont la correction a besoin, séparé du droit de parler. */
    private data class Ingredients(val goal: Goal, val profile: UserProfile, val aim: WeightAim)

    private fun Facts.ingredients(): Ingredients? {
        val aim = goal?.declaredAim(log)
        return if (goal == null || profile == null || aim == null) null else Ingredients(goal, profile, aim)
    }

    private fun suggestion(facts: Facts): AdjustmentSuggestion? {
        val speaking = facts.setup.openOn(facts.today) && facts.noted.adherentOn(facts.today)
        val ingredients = facts.ingredients()

        return if (!speaking || ingredients == null) {
            null
        } else {
            facts.log
                .persistentGap(ingredients.aim.weeklySlope, facts.today)
                ?.let { gap -> propose(facts, ingredients, gap) }
        }
    }

    /**
     * L'objectif corrigé, garde-fous et répartition compris : la carte annonce ce qui sera
     * écrit. `null` si la correction s'annule, ou si les garde-fous la retournent (les
     * bornes suivent la dépense du jour).
     */
    private fun propose(facts: Facts, ingredients: Ingredients, gapKgPerWeek: Double): AdjustmentSuggestion? {
        val (goal, profile, aim) = ingredients
        val currentWeightKg = facts.log.last().weightKg
        val tdee = EnergyExpenditureCalculator.totalExpenditure(profile, currentWeightKg, facts.today)
        val correction = correctionKcal(gapKgPerWeek)
        val budget = GoalSafetyPolicy.apply(
            rawDeltaKcal = goal.daily.kcal + correction - tdee,
            tdee = tdee,
            currentWeightKg = currentWeightKg,
            targetWeightKg = goal.targetWeightKg,
            sex = profile.sex,
            from = facts.today,
        )
        // Arrondi avant la repartition, comme CalculateDailyGoal.
        val kcal = (tdee + budget.dailyDeltaKcal).roundToInt().toDouble()

        return AdjustmentSuggestion(
            actualWeeklyKg = aim.weeklySlope - gapKgPerWeek,
            aimedWeeklyKg = aim.weeklySlope,
            current = goal.daily,
            proposed = MacroDistributionPolicy.distribute(
                kcal = kcal,
                strategy = goal.strategy,
                currentWeightKg = currentWeightKg,
                targetWeightKg = goal.targetWeightKg ?: currentWeightKg,
            ).goal,
        ).takeIf { it.deltaKcal != 0 && (it.deltaKcal > 0) == (correction > 0) }
    }
}
