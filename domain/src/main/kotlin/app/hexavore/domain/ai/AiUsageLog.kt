package app.hexavore.domain.ai

import kotlinx.coroutines.flow.Flow

/**
 * Ce que les analyses ont consommé, par fournisseur et par modèle (les tarifs sont par
 * modèle). L'utilisateur paie ses appels ; le compte ne quitte pas l'appareil.
 */
interface AiUsageLog {
    /**
     * Note un appel facturé. [usage] est `null` quand le fournisseur ne compte pas :
     * l'appel compte quand même.
     */
    suspend fun record(provider: AiProvider, model: String, usage: TokenUsage?)

    fun observe(): Flow<List<AiUsageEntry>>
}

/**
 * Un compte pour un modèle. [calls] compte les appels facturés : une clé refusée n'a rien
 * coûté, une réponse illisible si.
 */
data class AiUsageEntry(val provider: AiProvider, val model: String, val calls: Int, val input: Int, val output: Int)
