package app.hexavore.domain.concurrency

import kotlinx.coroutines.CoroutineDispatcher

/**
 * Les dispatchers de coroutines, injectés pour qu'un test les remplace par un dispatcher de
 * test.
 */
interface DispatcherProvider {
    /** Fil principal. Réservé à ce qui touche l'interface. */
    val main: CoroutineDispatcher

    /** Calcul. Résumés de journée, agrégations, conversions. */
    val default: CoroutineDispatcher

    /** Entrées-sorties bloquantes : base de données, fichiers, réseau. */
    val io: CoroutineDispatcher
}
