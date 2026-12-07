package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.ai.DeepAnalysisSettings
import app.hexavore.domain.concurrency.DispatcherProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * Si le modèle doit interroger le catalogue, dans le fichier des réglages d'IA : effacer
 * ses clés le remet à zéro. Aucun appel ne le lit aujourd'hui.
 */
internal class StoredDeepAnalysisSettings(
    private val preferences: SharedPreferences,
    private val dispatchers: DispatcherProvider,
) : DeepAnalysisSettings {
    private val state = MutableStateFlow(preferences.getBoolean(DEEP_ANALYSIS, false))

    override fun observe(): Flow<Boolean> = state

    /** L'état courant, sans suspendre. */
    fun enabled(): Boolean = state.value

    override suspend fun setEnabled(enabled: Boolean) = withContext(dispatchers.io) {
        preferences.edit { putBoolean(DEEP_ANALYSIS, enabled) }
        state.value = enabled
    }

    /** Repart décochée, comme sur une installation neuve. */
    internal suspend fun forget() = setEnabled(enabled = false)
}

private const val DEEP_ANALYSIS = "ai.deep_analysis"
