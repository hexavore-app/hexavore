package app.hexavore.core.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * La valeur que ce flux émet **après** [write] : une relecture passerait même si le port ne
 * ré-émettait jamais.
 *
 * @param write l'écriture qui doit provoquer une émission.
 * @param matching ce qu'on attend ; les émissions intermédiaires sont ignorées.
 * @param timeoutMillis au-delà, l'absence d'émission est un échec.
 * @throws IllegalStateException si le flux ne ré-émet pas à temps.
 */
suspend fun <T> Flow<T>.firstAfter(
    write: suspend () -> Unit,
    matching: (T) -> Boolean,
    timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
): T = coroutineScope {
    val received = Channel<T>(Channel.UNLIMITED)
    val collection = launch(Dispatchers.Default) { collect { received.send(it) } }
    try {
        withTimeout(timeoutMillis) {
            // La valeur courante d'abord : la collecte a demarre.
            received.receive()
            write()
            var value = received.receive()
            while (!matching(value)) value = received.receive()
            value
        }
    } catch (_: TimeoutCancellationException) {
        error("le flux n a pas re-emis apres l ecriture : est-il encore une lecture unique ?")
    } finally {
        collection.cancel()
    }
}

private const val DEFAULT_TIMEOUT_MILLIS = 5_000L
