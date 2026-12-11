package app.hexavore

import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalId
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.profile.Activity
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WorkActivity
import kotlinx.coroutines.runBlocking

/**
 * Un profil et un objectif, écrits par le vrai graphe : sans objectif, l'application
 * s'ouvre sur l'onboarding, qui a ses propres tests. [joursAvant] recule le début de
 * l'objectif : un jour d'avant n'a ni hexagone ni chiffre.
 */
internal fun JourneyGraph.ecritUnProfilEtUnObjectif(joursAvant: Long = 0) = runBlocking {
    val aujourdHui = clock().today()
    profiles().save(
        UserProfile(
            birthDate = aujourdHui.minusYears(AGE),
            sex = Sex.UNSPECIFIED,
            heightCm = TAILLE_CM,
            activity = Activity(WorkActivity.DESK, WeeklySessions(SEANCES)),
        ),
    )
    // En dur : ces tests ne jugent pas la formule.
    goals().replace(
        Goal(
            id = GoalId(ids().next()),
            startedAt = aujourdHui.minusDays(joursAvant),
            origin = GoalOrigin.CALCULATED,
            strategy = GoalStrategy.MAINTAIN,
            daily = DailyGoal(
                kcal = KCAL,
                protein = PROTEINES,
                carbs = GLUCIDES,
                sugars = SUCRES,
                fat = LIPIDES,
                fiber = FIBRES,
            ),
        ),
    )
}

private const val AGE = 30L
private const val TAILLE_CM = 175.0
private const val SEANCES = 2
private const val KCAL = 2400.0
private const val PROTEINES = 120.0
private const val GLUCIDES = 280.0
private const val SUCRES = 60.0
private const val LIPIDES = 80.0
private const val FIBRES = 30.0
