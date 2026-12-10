package app.hexavore.core.testing

import app.hexavore.domain.goal.AdjustmentSettings
import app.hexavore.domain.goal.AdjustmentSetup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

/**
 * Les réponses aux suggestions, en mémoire. Les trois écritures restent distinctes, comme
 * dans le vrai.
 */
class InMemoryAdjustmentSettings(initial: AdjustmentSetup = AdjustmentSetup()) : AdjustmentSettings {
    private val state = MutableStateFlow(initial)

    /** L'état courant, pour qu'un test l'affirme sans passer par un flux. */
    val setup: AdjustmentSetup get() = state.value

    override fun observe(): Flow<AdjustmentSetup> = state

    override suspend fun accepted(on: LocalDate) {
        state.value = state.value.copy(lastAcceptedOn = on)
    }

    override suspend fun ignored(on: LocalDate) {
        state.value = state.value.copy(lastIgnoredOn = on)
    }

    override suspend fun stop() {
        state.value = state.value.copy(enabled = false)
    }

    /** Remplace l'etat entier, comme le vrai. */
    override suspend fun restore(setup: AdjustmentSetup) {
        state.value = setup
    }
}
