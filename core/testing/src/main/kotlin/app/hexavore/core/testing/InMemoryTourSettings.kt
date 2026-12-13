package app.hexavore.core.testing

import app.hexavore.domain.tour.TourSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Un souvenir de tour qu'on peut lire et poser, sans disque. */
class InMemoryTourSettings : TourSettings {
    val seen = MutableStateFlow(false)

    override fun observeSeen(): Flow<Boolean> = seen

    override suspend fun markSeen() {
        seen.value = true
    }
}
