package app.hexavore.data.settings

import android.app.LocaleManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.language.ContentLanguages
import app.hexavore.domain.language.LanguageMode
import app.hexavore.domain.language.LanguageSettings
import app.hexavore.domain.language.SystemLanguages
import app.hexavore.domain.language.resolve
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.withContext

/**
 * La langue, réglée et appliquée. La plateforme détient la réponse : depuis Android 13,
 * elle retient la langue de l'application et l'expose dans ses propres réglages.
 *
 * À partir d'Android 13, `LocaleManager` est lu directement :
 * `AppCompatDelegate.getApplicationLocales` a besoin d'une activité vivante, et rendrait
 * une liste vide dans [restore]. En deçà, AppCompat ne retient la langue que le temps du
 * processus : nos préférences servent de rappel, et [restore] la réapplique. L'écriture
 * passe toujours par `AppCompatDelegate.setApplicationLocales`.
 */
internal class StoredLanguageSettings(
    private val context: Context,
    private val preferences: SharedPreferences,
    private val dispatchers: DispatcherProvider,
    private val systemLanguages: SystemLanguages,
) : LanguageSettings,
    ContentLanguages {
    private val current = MutableStateFlow(applied())

    /** Relu à chaque abonnement : la langue a pu changer dans les réglages d'Android. */
    override fun observe(): Flow<LanguageMode> = current.onSubscription { current.value = applied() }

    override suspend fun choose(mode: LanguageMode) = withContext(dispatchers.io) {
        // Noter avant d'appliquer : appliquer recree les activites.
        preferences.edit { putString(LANGUAGE_MODE, mode.code) }
        current.value = mode
        // Avant Android 13, AppCompat recree les activites : seul le fil principal le peut.
        withContext(dispatchers.main) { AppCompatDelegate.setApplicationLocales(mode.toLocaleList()) }
    }

    /** Réapplique la langue notée, en deçà d'Android 13 seulement ; au-delà, rien à écraser. */
    override fun restore() {
        if (applied() is LanguageMode.Chosen) return
        val noted = LanguageMode.ofCode(preferences.getString(LANGUAGE_MODE, null))
        if (noted is LanguageMode.Chosen) AppCompatDelegate.setApplicationLocales(noted.toLocaleList())
    }

    /**
     * Recalculée à chaque appel : la langue du téléphone change sans redémarrer le
     * processus.
     */
    override fun current(): ContentLanguage = applied().resolve(systemLanguages.tags())

    /**
     * Le réglage tel que la plateforme l'applique. Liste vide ou langue inconnue : suivre
     * le système.
     */
    private fun applied(): LanguageMode {
        // La plateforme rend une etiquette complete (`fr-FR`).
        return ContentLanguage.ofTag(appliedTag())?.let(LanguageMode::Chosen) ?: LanguageMode.System
    }

    private fun appliedTag(): String? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.getSystemService(LocaleManager::class.java)?.applicationLocales?.get(0)?.toLanguageTag()
    } else {
        AppCompatDelegate.getApplicationLocales()[0]?.toLanguageTag()
    }
}

/** « Suivre le système » est une liste vide : c'est ainsi qu'on retire une langue imposée. */
private fun LanguageMode.toLocaleList(): LocaleListCompat = when (this) {
    LanguageMode.System -> LocaleListCompat.getEmptyLocaleList()
    is LanguageMode.Chosen -> LocaleListCompat.forLanguageTags(language.tag)
}

private const val LANGUAGE_MODE = "appearance.language_mode"
