package app.hexavore.domain.tour

import kotlinx.coroutines.flow.Flow

/**
 * Le tour guidé a-t-il eu lieu ? Un réglage à part de l'onboarding : le tour montre des
 * gestes, il ne calcule rien. Vu une fois, il ne revient qu'après un effacement complet.
 */
interface TourSettings {
    fun observeSeen(): Flow<Boolean>

    suspend fun markSeen()
}
