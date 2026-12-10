package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.notice.KeyRejection
import app.hexavore.domain.notice.Notice
import app.hexavore.domain.notice.NoticeSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * Les pastilles allumées, une clé par pastille. Absent vaut allumé : une nouvelle pastille
 * s'allume sans migration.
 */
internal class StoredNoticeSettings(
    private val preferences: SharedPreferences,
    private val dispatchers: DispatcherProvider,
) : NoticeSettings {
    private val enabled = MutableStateFlow(preferences.readEnabled())

    override fun observe(): Flow<Set<Notice>> = enabled

    override suspend fun setEnabled(notice: Notice, enabled: Boolean) = withContext(dispatchers.io) {
        preferences.edit { putBoolean(notice.key(), enabled) }
        // Relire le disque plutot que modifier la memoire.
        this@StoredNoticeSettings.enabled.value = preferences.readEnabled()
    }

    /** Oublie les quatre réglages. Appelé par l'effacement, comme les autres magasins. */
    internal suspend fun forget() = withContext(dispatchers.io) {
        preferences.edit { Notice.entries.forEach { remove(it.key()) } }
        enabled.value = preferences.readEnabled()
    }
}

/** Le souvenir d'une clé refusée, dans le fichier des réglages d'IA : il part avec la clé. */
internal class StoredKeyRejection(
    private val preferences: SharedPreferences,
    private val dispatchers: DispatcherProvider,
) : KeyRejection {
    private val rejected = MutableStateFlow(preferences.getBoolean(KEY_REJECTED, false))

    override fun observe(): Flow<Boolean> = rejected

    override suspend fun note() = write(true)

    override suspend fun clear() = write(false)

    private suspend fun write(value: Boolean) = withContext(dispatchers.io) {
        preferences.edit { putBoolean(KEY_REJECTED, value) }
        rejected.value = value
    }
}

/** Dérivé de l'énumération : une pastille ne peut pas arriver sans sa clé. */
private fun Notice.key(): String = "notice." + name.lowercase()

private fun SharedPreferences.readEnabled(): Set<Notice> =
    Notice.entries.filterTo(mutableSetOf()) { getBoolean(it.key(), true) }

private const val KEY_REJECTED = "ai.key_rejected"
