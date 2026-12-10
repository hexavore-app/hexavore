package app.hexavore.domain.ai

import kotlinx.coroutines.flow.Flow
import java.time.Instant

/**
 * Un aller-retour avec un fournisseur, tel qu'on peut le relire. Rien n'est écrit sur le
 * disque : [AiExchangeLog] vit en mémoire et meurt avec le processus.
 */
data class AiExchange(
    val at: Instant,
    /** Le point d'entrée appelé, **sans la chaîne de requête** — certains y mettent la clé. */
    val endpoint: String,
    val status: Int,
    val request: String,
    val response: String,
)

/** Les derniers échanges, du plus récent au plus ancien, dans une file bornée. */
interface AiExchangeLog {
    fun observe(): Flow<List<AiExchange>>

    /** Note un échange, sans suspendre : l'appelant est un intercepteur sur le fil d'OkHttp. */
    fun record(exchange: AiExchange)

    fun clear()
}

/**
 * Un seul échange gardé : celui qu'un signalement joint au courriel. Il ne part que si
 * l'utilisateur signale **puis** envoie.
 */
const val REPORTABLE_HISTORY = 1
