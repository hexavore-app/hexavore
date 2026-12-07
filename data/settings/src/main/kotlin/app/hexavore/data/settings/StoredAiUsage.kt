package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.AiUsageEntry
import app.hexavore.domain.ai.AiUsageLog
import app.hexavore.domain.ai.TokenUsage
import app.hexavore.domain.concurrency.DispatcherProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

/**
 * Le compteur d'usage dans les préférences, pas dans Room : trois entiers par couple
 * fournisseur-modèle. Une clé par compte (`appels,entrée,sortie`), écrite d'un coup. Le
 * modèle est saisi librement : la lecture découpe une seule fois, par la gauche.
 */
internal class StoredAiUsage(private val preferences: SharedPreferences, private val dispatchers: DispatcherProvider) :
    AiUsageLog {
    override suspend fun record(provider: AiProvider, model: String, usage: TokenUsage?) {
        val key = keyOf(provider, model)
        val before = preferences.getString(key, null).toCounts()

        preferences.edit {
            putString(
                key,
                listOf(
                    before.calls + 1,
                    before.input + (usage?.input ?: 0),
                    before.output + (usage?.output ?: 0),
                ).joinToString(separator = FIELD_SEPARATOR.toString()),
            )
        }
    }

    /** Un flux : « Tester » fait bouger le compteur à l'écran. */
    override fun observe(): Flow<List<AiUsageEntry>> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(readAll()) }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        send(readAll())
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.flowOn(dispatchers.io)

    /** Tout, du plus consommé au moins. Une clé illisible est ignorée. */
    private fun readAll(): List<AiUsageEntry> = preferences.all.keys
        .filter { it.startsWith(USAGE_PREFIX) }
        .mapNotNull { key -> entryOf(key) }
        .sortedByDescending { it.input + it.output }

    private fun entryOf(key: String): AiUsageEntry? = key
        .removePrefix(USAGE_PREFIX)
        .splitOnce()
        ?.let { (provider, model) ->
            AiProvider.entries.firstOrNull { it.name == provider }?.let { known ->
                val counts = preferences.getString(key, null).toCounts()
                AiUsageEntry(known, model, counts.calls, counts.input, counts.output)
            }
        }

    private fun keyOf(provider: AiProvider, model: String) = USAGE_PREFIX + provider.name + FIELD_SEPARATOR + model

    private fun String.splitOnce(): Pair<String, String>? {
        val cut = indexOf(FIELD_SEPARATOR)
        return if (cut <= 0) null else substring(0, cut) to substring(cut + 1)
    }

    private fun String?.toCounts(): Counts {
        val parts = this?.split(FIELD_SEPARATOR)?.mapNotNull { it.toIntOrNull() }.orEmpty()
        return if (parts.size == COUNT_FIELDS) Counts(parts[0], parts[1], parts[2]) else Counts()
    }

    private data class Counts(val calls: Int = 0, val input: Int = 0, val output: Int = 0)
}

private const val USAGE_PREFIX = "usage/"
private const val FIELD_SEPARATOR = ','
private const val COUNT_FIELDS = 3
