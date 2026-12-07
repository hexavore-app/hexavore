package app.hexavore.core.testing

import app.hexavore.domain.ai.AiExchange
import app.hexavore.domain.ai.AiExchangeLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Le journal des échanges, en mémoire comme le vrai, sans sa borne. `lastOrNull()` est le
 * dernier.
 */
class InMemoryAiExchanges(initial: List<AiExchange> = emptyList()) : AiExchangeLog {
    private val state = MutableStateFlow(initial)

    override fun observe(): Flow<List<AiExchange>> = state.asStateFlow()

    override fun record(exchange: AiExchange) {
        state.value = state.value + exchange
    }

    override fun clear() {
        state.value = emptyList()
    }
}
