package app.hexavore.domain.usecase

import app.hexavore.domain.profile.Profiles
import app.hexavore.domain.profile.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Le système d'unités choisi, lu au même endroit par tous les écrans. Métrique sans profil
 * ou si le profil est illisible.
 */
class ObserveUnitSystem(private val profiles: Profiles) {
    operator fun invoke(): Flow<UnitSystem> = profiles
        .observeProfile()
        .map { it?.unitSystem ?: UnitSystem.METRIC }
        .catch { emit(UnitSystem.METRIC) }
}
