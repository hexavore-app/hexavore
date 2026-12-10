package app.hexavore.domain.usecase

import app.hexavore.domain.profile.WeightLog
import java.time.LocalDate

/**
 * Retire la pesée d'un jour, immédiatement : une suppression différée disparaîtrait avec un
 * processus tué ([RestoreWeight] l'annule). Un objectif déjà calculé ne bouge pas.
 */
class DeleteWeight(private val weights: WeightLog) {
    suspend operator fun invoke(date: LocalDate) = weights.delete(date)
}
