package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.ai.PhotoConsent
import app.hexavore.domain.concurrency.DispatcherProvider
import kotlinx.coroutines.withContext

/**
 * Le consentement photo, non chiffré, dans le fichier des clés d'IA : effacer ses réglages
 * d'IA l'efface aussi. Lu hors du fil principal.
 */
internal class StoredPhotoConsent(
    private val preferences: SharedPreferences,
    private val dispatchers: DispatcherProvider,
) : PhotoConsent {
    override suspend fun accepted(): Boolean = withContext(dispatchers.io) {
        preferences.getBoolean(PHOTO_CONSENT, false)
    }

    override suspend fun accept() = withContext(dispatchers.io) {
        preferences.edit { putBoolean(PHOTO_CONSENT, true) }
    }
}

private const val PHOTO_CONSENT = "photo_consent"
