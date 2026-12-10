package app.hexavore.core.ui

import androidx.lifecycle.SavedStateHandle
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * Ce qu'une saisie garde pour survivre à la mort du processus (fréquente pendant la prise
 * de photo), dans le `SavedStateHandle` du `ViewModel`.
 *
 * Quelques kilo-octets, jamais une image : Android plafonne cet état. Une mémoire illisible
 * (abîmée, autre version) fait repartir l'écran de sa route.
 */
class FormMemory<T>(
    private val handle: SavedStateHandle,
    private val key: String,
    private val serializer: KSerializer<T>,
) {
    /** Ce que la saisie était quand le processus est mort, ou `null` s'il n'y a rien à rendre. */
    fun recall(): T? = handle.get<String>(key)?.let { text ->
        runCatching { FORMAT.decodeFromString(serializer, text) }.getOrNull()
    }

    fun keep(value: T) {
        handle[key] = FORMAT.encodeToString(serializer, value)
    }

    /** La saisie est arrivée à destination : il n'y a plus rien à rendre. */
    fun forget() {
        handle.remove<String>(key)
    }

    private companion object {
        /** Un champ inconnu ne rend pas la memoire illisible. */
        val FORMAT = Json { ignoreUnknownKeys = true }
    }
}
