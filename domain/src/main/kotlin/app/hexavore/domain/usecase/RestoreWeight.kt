package app.hexavore.domain.usecase

import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.profile.WeightLog
import kotlinx.coroutines.flow.first

/**
 * Remet une pesée retirée ([DeleteWeight]), sans les bornes de [RecordWeight] : elle avait
 * été acceptée.
 *
 * @return `false` si une pesée du même jour a été notée entre-temps ; rien n'est alors
 *   écrit.
 */
class RestoreWeight(private val weights: WeightLog) {
    suspend operator fun invoke(entry: WeightEntry): Boolean {
        if (weights.observeHistory().first().any { it.date == entry.date }) return false
        weights.record(entry)
        return true
    }
}
