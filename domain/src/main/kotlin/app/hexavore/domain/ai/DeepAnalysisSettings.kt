package app.hexavore.domain.ai

import kotlinx.coroutines.flow.Flow

/**
 * Ancien réglage de l'analyse approfondie, encore stocké mais plus lu : elle se décide par
 * [AiProvider.tooling].
 */
interface DeepAnalysisSettings {
    fun observe(): Flow<Boolean>

    suspend fun setEnabled(enabled: Boolean)
}
