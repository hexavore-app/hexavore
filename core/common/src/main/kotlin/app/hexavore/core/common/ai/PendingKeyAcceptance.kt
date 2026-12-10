package app.hexavore.core.common.ai

import app.hexavore.domain.ai.AcceptedKey
import app.hexavore.domain.ai.KeyAcceptance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * La nouvelle d'une clé acceptée, en mémoire jusqu'à ce qu'un écran la dise. Un seul
 * emplacement : la dernière chasse la précédente.
 */
@Singleton
class PendingKeyAcceptance @Inject constructor() : KeyAcceptance {
    private val pending = MutableStateFlow<AcceptedKey?>(null)

    override fun observe(): Flow<AcceptedKey?> = pending

    override fun announce(key: AcceptedKey) {
        pending.value = key
    }

    override fun consume() {
        pending.value = null
    }
}
