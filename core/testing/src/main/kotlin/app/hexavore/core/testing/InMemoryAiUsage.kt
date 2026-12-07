package app.hexavore.core.testing

import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.AiUsageEntry
import app.hexavore.domain.ai.AiUsageLog
import app.hexavore.domain.ai.TokenUsage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Le compteur d'usage, qui additionne vraiment. */
class InMemoryAiUsage : AiUsageLog {
    private val entries = MutableStateFlow<List<AiUsageEntry>>(emptyList())

    /** Ce qui a été enregistré, dans l'ordre : ce que les cas de routage inspectent. */
    val recorded = mutableListOf<AiUsageEntry>()

    override suspend fun record(provider: AiProvider, model: String, usage: TokenUsage?) {
        val before = entries.value.firstOrNull { it.provider == provider && it.model == model }
        val after = AiUsageEntry(
            provider = provider,
            model = model,
            calls = (before?.calls ?: 0) + 1,
            input = (before?.input ?: 0) + (usage?.input ?: 0),
            output = (before?.output ?: 0) + (usage?.output ?: 0),
        )

        recorded += after
        entries.value = entries.value.filterNot { it.provider == provider && it.model == model } + after
    }

    override fun observe(): Flow<List<AiUsageEntry>> = entries
}
