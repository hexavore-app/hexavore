package app.hexavore.domain.usecase

import app.hexavore.domain.profile.Profiles
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * La taille du profil, sur laquelle une pesée se juge avant d'être écrite. `null` sans
 * profil lisible : on juge alors sur toutes les tailles.
 */
class ObserveHeight(private val profiles: Profiles) {
    operator fun invoke(): Flow<Double?> = profiles
        .observeProfile()
        .map { it?.heightCm }
        .catch { emit(null) }
}
