package app.hexavore.domain.ai

import app.hexavore.domain.diary.EntryDraft
import java.util.concurrent.atomic.AtomicReference

/**
 * Ce qu'un modèle vient de proposer, déjà résolu en brouillon, en attendant l'écran de
 * validation.
 *
 * Une route ne peut pas porter cinq lignes, et le canal de résultat rend une valeur à
 * l'écran précédent : d'où ce dépôt, qui ne tient qu'une proposition. La résolution se fait
 * pendant l'analyse, sous l'indicateur d'attente. Volatil : une proposition ne survit pas à
 * la mort du processus.
 */
interface PendingProposal {
    /** Dépose le brouillon proposé. Un second remplace le premier. */
    fun offer(draft: EntryDraft)

    /**
     * Reprend le brouillon et **vide le dépôt** : un retour arrière ne ressuscite pas un
     * plat déjà enregistré. `null` s'il n'y a rien.
     */
    fun take(): EntryDraft?
}

/**
 * Le dépôt en mémoire. `AtomicReference` : l'analyse finit sur le dispatcher d'E/S, la
 * reprise a lieu sur le fil principal.
 */
class InMemoryPendingProposal : PendingProposal {
    private val pending = AtomicReference<EntryDraft?>(null)

    override fun offer(draft: EntryDraft) {
        pending.set(draft)
    }

    override fun take(): EntryDraft? = pending.getAndSet(null)
}
