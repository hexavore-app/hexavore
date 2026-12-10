package app.hexavore.feature.entry

import app.hexavore.domain.usecase.FavoriteOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * La boîte de nommage : le nom proposé et s'il vient d'être refusé, dans un seul flux pour
 * que `combine` voie les deux. `proposal` à `null` ferme la boîte : le champ, non contrôlé,
 * garde le texte de sa première composition, donc la boîte n'ouvre qu'une fois le nom
 * connu.
 */
internal data class Naming(val proposal: String? = null, val taken: Boolean = false)

/**
 * L'étoile du brouillon et la boîte qui demande un nom. Elle écrit dans le formulaire : un
 * favori enregistré rattache le brouillon, une étoile éteinte l'en détache.
 */
internal class DraftNaming(
    private val favorites: DraftFavorites,
    private val scope: CoroutineScope,
    private val form: MutableStateFlow<EntryForm?>,
) {
    private val state = MutableStateFlow(Naming())

    val naming: StateFlow<Naming> = state.asStateFlow()

    /**
     * Ouvre la boîte sur un nom libre dérivé du titre. Les mots viennent de l'écran
     * (ressources). La boîte s'ouvre sur le nom final, jamais avant : le champ non contrôlé
     * garderait le premier.
     */
    fun propose(base: String, numbered: (String, Int) -> String) {
        scope.launch {
            state.value = Naming(proposal = runCatching { favorites.propose(base, numbered) }.getOrDefault(base))
        }
    }

    /** La boîte se referme, sans rien enregistrer. */
    fun dismiss() {
        state.value = Naming()
    }

    /**
     * Met le plat en favori sous ce nom. Un nom pris laisse la boîte ouverte avec lui, pour
     * le corriger.
     */
    fun save(name: String) {
        val current = form.value ?: return
        state.update { it.copy(taken = false) }

        scope.launch {
            val outcome = runCatching { favorites.save(current.toDraft(), name, current.favoriteId) }
            when (val result = outcome.getOrNull()) {
                is FavoriteOutcome.Saved -> {
                    form.update { it?.copy(favoriteId = result.id) }
                    // La boite se referme sur l'ecriture aboutie seulement.
                    state.value = Naming()
                }

                FavoriteOutcome.NameTaken -> state.update { it.copy(taken = true) }
                null -> Unit
            }
        }
    }

    /** Éteindre l'étoile supprime le favori : c'est le seul chemin. */
    fun remove() {
        val id = form.value?.favoriteId ?: return
        form.update { it?.copy(favoriteId = null) }
        scope.launch { runCatching { favorites.remove(id) } }
    }
}
