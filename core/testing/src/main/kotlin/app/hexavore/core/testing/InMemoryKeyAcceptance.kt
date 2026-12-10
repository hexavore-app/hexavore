package app.hexavore.core.testing

import app.hexavore.domain.ai.AcceptedKey
import app.hexavore.domain.ai.KeyAcceptance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * La mécanique de `PendingKeyAcceptance`, recopiée car les tests des modules d'écran ne
 * voient pas `:core:common`.
 */
class InMemoryKeyAcceptance : KeyAcceptance {
    private val pending = MutableStateFlow<AcceptedKey?>(null)

    /** Ce qui attend d'être dit, pour qu'un cas vérifie sans s'abonner. */
    val current: AcceptedKey? get() = pending.value

    override fun observe(): Flow<AcceptedKey?> = pending

    override fun announce(key: AcceptedKey) {
        pending.value = key
    }

    override fun consume() {
        pending.value = null
    }
}
