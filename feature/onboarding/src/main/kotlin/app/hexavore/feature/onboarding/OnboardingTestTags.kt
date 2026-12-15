package app.hexavore.feature.onboarding

import app.hexavore.domain.profile.WorkActivity

/** Les nœuds que les tests désignent sans lire leur texte. */
object OnboardingTestTags {
    const val DISCLAIMER = "onboarding_disclaimer"
    const val NEXT = "onboarding_next"
    const val BACK = "onboarding_back"
    const val RESTORE = "onboarding_restore"

    /** La ligne sous « Continuer » qui dit ce qui manque. */
    const val MISSING = "onboarding_missing"
    const val FINISH = "onboarding_finish"
    const val USE_REACHABLE = "onboarding_use_reachable"
    const val KEEP_FAST_DATE = "onboarding_keep_fast_date"
    const val RESULT_UNAVAILABLE = "onboarding_result_unavailable"
    const val SAVE_FAILED = "onboarding_save_failed"

    /** Le choix d'une activité au travail. */
    fun work(work: WorkActivity): String = "onboarding_work_${work.name}"
    const val RESULT_HEXAGON = "onboarding_result_hexagon"
}
