package app.hexavore.core.common.ai

import app.hexavore.domain.ai.AiExchange
import app.hexavore.domain.ai.AiExchangeLog
import app.hexavore.domain.ai.REPORTABLE_HISTORY
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Le dernier échange avec un fournisseur ([REPORTABLE_HISTORY]), en mémoire seulement, pour
 * qu'un signalement puisse le joindre.
 *
 * `MutableStateFlow` : OkHttp écrit depuis son fil, un écran lit depuis un autre, et
 * `update` est atomique.
 */
@Singleton
class RecentExchanges @Inject constructor() : AiExchangeLog {
    private val exchanges = MutableStateFlow<List<AiExchange>>(emptyList())

    override fun observe(): Flow<List<AiExchange>> = exchanges

    override fun record(exchange: AiExchange) {
        exchanges.update { (listOf(exchange) + it).take(REPORTABLE_HISTORY) }
    }

    override fun clear() {
        exchanges.value = emptyList()
    }
}
