package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.goal.AdjustmentSettings
import app.hexavore.domain.goal.AdjustmentSetup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Les réponses aux suggestions d'ajustement, dans leur propre fichier, non chiffrées. Dates
 * en ISO.
 */
internal class StoredAdjustmentSettings(
    private val preferences: SharedPreferences,
    private val dispatchers: DispatcherProvider,
) : AdjustmentSettings {
    private val setup = MutableStateFlow(preferences.readAdjustment())

    override fun observe(): Flow<AdjustmentSetup> = setup

    override suspend fun accepted(on: LocalDate) = write {
        preferences.edit { putString(LAST_ACCEPTED, on.toString()) }
    }

    override suspend fun ignored(on: LocalDate) = write {
        preferences.edit { putString(LAST_IGNORED, on.toString()) }
    }

    override suspend fun stop() = write {
        preferences.edit { putBoolean(ENABLED, false) }
    }

    override suspend fun restore(setup: AdjustmentSetup) = write {
        preferences.edit {
            putBoolean(ENABLED, setup.enabled)
            // Une date absente est retiree, pas ecrite vide (que `LocalDate.parse`
            // rejetterait).
            putString(LAST_ACCEPTED, setup.lastAcceptedOn?.toString())
            putString(LAST_IGNORED, setup.lastIgnoredOn?.toString())
        }
    }

    /** Repart de zéro : adaptation active, sans souvenir. */
    internal suspend fun forget() = restore(AdjustmentSetup())

    /** Écrit hors du fil principal, puis **relit** : l'affichage montre le disque. */
    private suspend fun write(block: () -> Unit) = withContext(dispatchers.io) {
        block()
        setup.value = preferences.readAdjustment()
    }
}

/** L'état relu. Une date illisible vaut aucune date. */
private fun SharedPreferences.readAdjustment() = AdjustmentSetup(
    enabled = getBoolean(ENABLED, true),
    lastAcceptedOn = getString(LAST_ACCEPTED, null)?.toLocalDateOrNull(),
    lastIgnoredOn = getString(LAST_IGNORED, null)?.toLocalDateOrNull(),
)

private fun String.toLocalDateOrNull(): LocalDate? = runCatching { LocalDate.parse(this) }.getOrNull()

private const val ENABLED = "adjustment.enabled"
private const val LAST_ACCEPTED = "adjustment.last_accepted"
private const val LAST_IGNORED = "adjustment.last_ignored"
