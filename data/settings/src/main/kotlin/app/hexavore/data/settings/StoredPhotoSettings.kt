package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.diary.PhotoSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * Garde-t-on les photos, dans son propre fichier. Allumé par défaut. Lu sans suspendre, au
 * moment où une analyse se termine.
 */
internal class StoredPhotoSettings(
    private val preferences: SharedPreferences,
    private val dispatchers: DispatcherProvider,
) : PhotoSettings {
    private val keeping = MutableStateFlow(preferences.getBoolean(KEEPING, true))

    override fun observeKeeping(): Flow<Boolean> = keeping

    override suspend fun keeping(): Boolean = keeping.value

    override suspend fun setKeeping(keep: Boolean) = withContext(dispatchers.io) {
        preferences.edit { putBoolean(KEEPING, keep) }
        keeping.value = keep
    }
}

private const val KEEPING = "photos.keeping"
