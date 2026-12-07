package app.hexavore.domain.usecase

import app.hexavore.domain.profile.BodyBounds
import app.hexavore.domain.profile.Profiles
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.profile.WeightLog
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.first

/**
 * Noter une pesée. Refusée pour une date future, ou pour un poids hors de [BodyBounds]
 * (jugé sur la taille du profil s'il y en a une) : 999 kg entrerait sinon dans le calcul de
 * l'objectif. L'écran désactive son bouton avant ; ceci est le filet.
 */
class RecordWeight(private val weights: WeightLog, private val profiles: Profiles, private val clock: Clock) {
    /** @return `false` si la pesée est refusée, et rien n'est alors écrit. */
    suspend operator fun invoke(entry: WeightEntry): Boolean {
        // Un profil illisible ne bloque pas la pesee : elle se juge sur toutes les tailles.
        val heightCm = runCatching { profiles.observeProfile().first()?.heightCm }.getOrNull()
        if (entry.date.isAfter(clock.today()) || entry.weightKg !in BodyBounds.weightsFor(heightCm)) return false
        weights.record(entry)
        return true
    }
}
