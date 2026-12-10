package app.hexavore.domain.ai

import kotlinx.coroutines.flow.Flow

/**
 * La nouvelle d'une clé acceptée, gardée en mémoire jusqu'à ce qu'un écran la dise.
 *
 * Un port plutôt qu'un résultat de navigation : on arrive souvent à l'écran des clés depuis
 * l'accueil, et l'écran qui reprend la main, quel qu'il soit, la dit. Rien sur le disque :
 * après un processus tué, la clé est enregistrée et les boutons s'allument d'eux-mêmes.
 */
interface KeyAcceptance {
    /** La nouvelle en attente, ou `null` quand il n'y a rien à dire. */
    fun observe(): Flow<AcceptedKey?>

    /** Le fournisseur vient d'accepter une clé, **et elle est enregistrée**. */
    fun announce(key: AcceptedKey)

    /** Un écran l'a dite : elle ne doit pas reparaître sur le suivant. */
    fun consume()
}

/**
 * Une clé que le fournisseur vient d'accepter.
 *
 * @param vision `false` si le modèle ne lit pas les images : la nouvelle ne promet alors
 *   pas la photo.
 */
data class AcceptedKey(val vision: Boolean)
