package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.food.ContributionSettings
import app.hexavore.domain.food.ContributionSetup
import app.hexavore.domain.food.OffAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * Le compte Open Food Facts et la cible d'envoi, dans leur propre fichier : effacer ses
 * réglages d'IA ne déconnecte pas le compte. Seul le mot de passe est chiffré.
 */
internal class StoredContributionSettings(
    private val preferences: SharedPreferences,
    private val cipher: SecretCipher,
    private val dispatchers: DispatcherProvider,
) : ContributionSettings {
    private val setup = MutableStateFlow(preferences.readContribution(cipher))

    override fun observe(): Flow<ContributionSetup> = setup

    override suspend fun save(account: OffAccount) = write {
        preferences.edit {
            putString(USER_ID, account.userId.trim())
            putString(PASSWORD, cipher.encrypt(account.password))
        }
    }

    override suspend fun forget() = write {
        // Les deux ensemble : un identifiant seul n'ouvre rien.
        preferences.edit {
            remove(USER_ID)
            remove(PASSWORD)
        }
    }

    override suspend fun useSandbox(sandbox: Boolean) = write {
        preferences.edit { putBoolean(SANDBOX, sandbox) }
    }

    /** Écrit hors du fil principal, puis **relit** : l'affichage montre le disque. */
    private suspend fun write(block: () -> Unit) = withContext(dispatchers.io) {
        block()
        setup.value = preferences.readContribution(cipher)
    }
}

/**
 * L'état relu. Un mot de passe qui ne se déchiffre plus vaut aucun compte, pas un mot de
 * passe vide.
 */
private fun SharedPreferences.readContribution(cipher: SecretCipher): ContributionSetup {
    val userId = getString(USER_ID, null)
    val password = getString(PASSWORD, null)?.let(cipher::decrypt)

    return ContributionSetup(
        account = if (userId != null && password != null) OffAccount(userId, password) else null,
        sandbox = getBoolean(SANDBOX, false),
    )
}

private const val USER_ID = "off.user_id"
private const val PASSWORD = "off.password"
private const val SANDBOX = "off.sandbox"
