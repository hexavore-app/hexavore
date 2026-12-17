package app.hexavore.feature.entry

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.core.ui.FormMemory
import app.hexavore.domain.diary.DaySummary
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.diary.MealMoment
import app.hexavore.domain.diary.PhotoFile
import app.hexavore.domain.diary.impactOf
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.DraftOrigin
import app.hexavore.domain.usecase.GetDaySummary
import app.hexavore.domain.usecase.SaveDraft
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * L'écran de validation. Tout arrive en [app.hexavore.domain.diary.EntryDraft] : rien ici
 * ne teste la provenance.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
internal class EntryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val composition: DraftComposition,
    private val getDaySummary: GetDaySummary,
    private val saveDraft: SaveDraft,
    private val favorites: DraftFavorites,
    private val dishActions: DraftFiling,
    private val clock: Clock,
) : ViewModel() {
    private val dishId: DishId? = savedStateHandle.get<String>(EntryDestination.DISH_ID)?.let(::DishId)
    private val foodId: FoodId? = savedStateHandle.get<String>(EntryDestination.FOOD_ID)?.let(::FoodId)
    private val favoriteId: FavoriteDishId? =
        savedStateHandle.get<String>(EntryDestination.FAVORITE_ID)?.let(::FavoriteDishId)
    private val scannedFoodId: FoodId? =
        savedStateHandle.get<String>(EntryDestination.SCANNED_FOOD_ID)?.let(::FoodId)
    private val againDishId: DishId? = savedStateHandle.get<String>(EntryDestination.AGAIN_DISH_ID)?.let(::DishId)
    private val proposal: Boolean = savedStateHandle.get<Boolean>(EntryDestination.PROPOSAL) == true
    private val editingFavorite: Boolean = savedStateHandle.get<Boolean>(EntryDestination.EDITING_FAVORITE) == true

    private val form = MutableStateFlow<EntryForm?>(null)
    private val status = MutableStateFlow(Status.LOADING)

    /**
     * Le brouillon gardé à la mort du processus, relu avant la route : une proposition d'IA
     * ne s'ouvre qu'une fois (le dépôt se vide à la lecture).
     */
    private val memory = FormMemory(savedStateHandle, MEMORY_KEY, EntryMemory.serializer())

    /** Le formulaire à l'ouverture, pour [losesOnExit]. */
    private var opened: EntryForm? = null

    /**
     * L'image du brouillon. Avec [photoRemoved] : `null` seul ne distinguerait pas « jamais
     * eu » de « retirée », et seule la seconde efface un fichier. Rien n'est effacé avant
     * l'enregistrement.
     */
    private val photo = MutableStateFlow<PhotoFile?>(null)
    private var photoRemoved = false

    /**
     * Combien de fois l'image a été choisie : le dépôt réécrit le même chemin, l'affichage
     * mémorise par chemin.
     */
    private val photoChoices = MutableStateFlow(0)

    /** L'étoile et sa boîte de nom. */
    val favorite = DraftNaming(favorites, viewModelScope, form)

    /** Les trois gestes de l'en-tete. */
    val filing = DraftHeaderActions(dishActions, dishId, viewModelScope, form, photo, status)

    /** La reprise d'une proposition par le modele. */
    val revision = DraftRevision(dishActions.revising, viewModelScope, form, photo)

    /**
     * La journée visée, relue seulement quand la date change. Le brouillon ne l'attend
     * pas : il paraît d'abord, le restant suit.
     */
    private val day: Flow<DaySummary?> =
        form
            .map { it?.date }
            .distinctUntilChanged()
            .flatMapLatest { date ->
                if (date == null) {
                    flowOf(null)
                } else {
                    // Un echec ne prive que du restant ; la saisie reste possible.
                    getDaySummary(date)
                        .map<DaySummary, DaySummary?> { it }
                        .onStart { emit(null) }
                        .catch { emit(null) }
                }
            }

    val uiState: StateFlow<EntryUiState> =
        combine(form, status, day, favorite.naming, composition.units()) { form, status, day, naming, units ->
            when {
                status == Status.UNAVAILABLE -> EntryUiState.Unavailable
                status == Status.SAVED -> EntryUiState.Saved
                form == null -> EntryUiState.Loading
                status == Status.FAILED -> EntryUiState.Error(form)
                else -> EntryUiState.Content(
                    form = form,
                    units = units,
                    impact = day?.impactOf(form.toDraft()),
                    saving = status == Status.SAVING,
                    favoriteNameTaken = naming.taken,
                    favoriteProposal = naming.proposal,
                    editingFavorite = editingFavorite,
                    today = clock.today(),
                )
            }
        }
            // La photo se greffe apres la combinaison (`combine` s'arrete a cinq flux).
            .combine(photo) { state, image ->
                if (state is EntryUiState.Content) state.copy(photo = image) else state
            }
            .combine(photoChoices) { state, choices ->
                if (state is EntryUiState.Content) state.copy(photoRevision = choices) else state
            }
            // La copie aussi : une nouvelle, pas une piece de l'etat.
            .combine(filing.copied) { state, jour ->
                if (state is EntryUiState.Content) state.copy(copiedTo = jour) else state
            }
            // Et l'echec d'un signalement.
            .combine(filing.reportFailed) { state, rate ->
                if (state is EntryUiState.Content) state.copy(reportFailed = rate) else state
            }
            // La reprise par l'IA, et ce qu'on peut en annuler.
            .combine(combine(revision.state, revision.before) { phase, before -> phase to (before != null) }) {
                    state,
                    (phase, undoable),
                ->
                if (state is EntryUiState.Content) state.copy(revision = phase, revisionUndoable = undoable) else state
            }
            // Ce que quitter perdrait, en dernier.
            .map { state ->
                if (state is EntryUiState.Content) {
                    state.copy(unsaved = state.losesOnExit(opened, photoRemoved))
                } else {
                    state
                }
            }
            // Pas de `flowOn` : la conversion est legere, et un changement de dispatcher
            // couterait une image de latence au curseur.
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
                initialValue = EntryUiState.Loading,
            )

    /**
     * L'ouverture, gardée pour qu'une photo l'attende : ouvrir vide le dépôt des photos, et
     * une image revenue de l'appareil photo après la mort du processus serait jetée.
     */
    private val opening: Job = viewModelScope.launch {
        // Le brouillon garde d'abord, la route sinon. La photo ne repasse pas par
        // l'ouverture, qui viderait le depot.
        val kept = memory.recall()?.let { runCatching { it.recalled() }.getOrNull() }
        if (kept == null) {
            open()
        } else {
            opened = kept.opened
            form.value = kept.form
            photoRemoved = kept.photoRemoved
            photo.value = kept.photo?.let { runCatching { composition.keptPhoto(it, kept.form.dishId) }.getOrNull() }
            photoChoices.value = kept.photoChoices
            revision.restore(kept.beforeRevision)
            status.value = Status.EDITING
        }
    }

    init {
        // Apres l'ouverture : une photo choisie attend sa fin.
        viewModelScope.launch {
            opening.join()
            combine(form, photo, photoChoices, revision.before) { current, image, choices, before ->
                current?.takeIf { status.value != Status.SAVED }?.let {
                    EntryMemory(
                        form = it.toMemory(),
                        opened = opened?.toMemory(),
                        photo = image?.path,
                        photoRemoved = photoRemoved,
                        photoChoices = choices,
                        beforeRevision = before?.toMemory(),
                    )
                }
            }.collect { kept -> kept?.let(memory::keep) }
        }
    }

    /**
     * La fiche rendue par la recherche, ajoutée au plat en cours. L'écran la passe : le
     * `SavedStateHandle` du `ViewModel` n'est pas celui de l'entrée de pile.
     */
    fun onFoodPicked(id: FoodId) {
        viewModelScope.launch {
            val line = composition.line(id) ?: return@launch
            // Ajouter une ligne detache du favori.
            form.update { current ->
                current?.copy(lines = current.lines + EntryFormLine.of(line), favoriteId = null)
            }
        }
    }

    fun onLineEdit(id: DraftLineId, edit: LineEdit) {
        form.update { current -> current?.update(id) { line -> line.apply(edit) } }
    }

    fun onRemoveLine(id: DraftLineId) {
        // Retirer une ligne aussi.
        form.update { current -> current?.copy(lines = current.lines.filterNot { it.id == id }, favoriteId = null) }
    }

    /** Le titre du plat. Renommer ne détache pas du favori. */
    fun onTitle(text: String) {
        form.update { it?.copy(title = text.trim().takeIf(String::isNotEmpty)) }
    }

    /** Une pastille de moment efface le titre écrit : on veut le nom du moment. */
    fun onMoment(moment: MealMoment) {
        form.update { it?.copy(moment = moment, title = null) }
    }

    /** Après un échec d'écriture : le brouillon n'a pas bougé, il n'y a qu'à réessayer. */
    fun onRetry() {
        status.value = Status.EDITING
    }

    /** Retire l'image ; le fichier ne part qu'à l'enregistrement. */
    fun onRemovePhoto() {
        photoRemoved = true
        photo.value = null
    }

    /**
     * L'image prise ou choisie, déposée. Elle efface le souvenir d'avoir retiré la
     * précédente, sinon l'enregistrement la jetterait. Le réglage « garder les photos » ne
     * s'applique pas à un choix explicite.
     */
    fun onPhotoChosen(jpeg: ByteArray) {
        viewModelScope.launch {
            opening.join()
            val staged = runCatching { composition.choosePhoto(jpeg) }.getOrNull() ?: return@launch
            photoRemoved = false
            photo.value = staged
            photoChoices.update { it + 1 }
        }
    }

    /** Enregistrer : noter un repas, ou réécrire le favori qu'on est venu corriger. */
    fun onSave() {
        val current = form.value ?: return
        val draft = current.toDraft()
        if (!draft.saveable || status.value == Status.SAVING) return

        status.value = Status.SAVING
        viewModelScope.launch {
            // `favoriteId` vient de la route : le lien du brouillon tombe a la premiere
            // ligne touchee.
            val written = runCatching {
                val editing = favoriteId.takeIf { editingFavorite }
                if (editing != null) favorites.rewrite(draft, editing).let { null } else saveDraft(draft)
            }
            // La photo apres le plat : un rangement rate ne fait pas echouer un repas note.
            // Un favori ne range pas d'image.
            written.getOrNull()?.let { dish -> runCatching { composition.attachPhoto(dish, !photoRemoved) } }
            // Ecrit, le brouillon n'a plus rien a rendre.
            if (written.isSuccess) memory.forget()
            status.value = if (written.isSuccess) Status.SAVED else Status.FAILED
        }
    }

    private suspend fun open() {
        // « Comme hier » : un plat passe, rouvert comme neuf.
        val origin = againDishId?.let(DraftOrigin::Again) ?: origin(proposal, dishId, favoriteId, scannedFoodId, foodId)
        val relu = composition.open(origin)
        // Meme quand le plat a disparu : cet appel ecarte une image abandonnee dans le
        // depot.
        photo.value = runCatching { composition.photo(origin) }.getOrNull()

        if (relu == null) {
            status.value = Status.UNAVAILABLE
        } else {
            val ouvert = EntryForm.of(relu)
            opened = ouvert
            form.value = ouvert
            status.value = Status.EDITING
        }
    }

    /** L'étape de l'écran, séparée du formulaire qui bouge à chaque frappe. */
    internal enum class Status {
        LOADING,
        EDITING,
        SAVING,
        SAVED,

        /** Le plat visé n'a pas pu être rouvert : supprimé, ou illisible. */
        UNAVAILABLE,
        FAILED,
    }

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L

        /** Distincte des arguments de route, qui vivent dans le même `SavedStateHandle`. */
        const val MEMORY_KEY = "hexavore.entry.memory"
    }
}

/** Ce que la destination désigne : le seul endroit qui lit les cinq arguments. */
private fun origin(
    proposal: Boolean,
    dishId: DishId?,
    favoriteId: FavoriteDishId?,
    scannedFoodId: FoodId?,
    foodId: FoodId?,
): DraftOrigin = when {
    proposal -> DraftOrigin.Proposed
    dishId != null -> DraftOrigin.Dish(dishId)
    favoriteId != null -> DraftOrigin.Favorite(favoriteId)
    scannedFoodId != null -> DraftOrigin.Scanned(scannedFoodId)
    else -> DraftOrigin.New(foodId)
}

/**
 * Quitter perdrait-il quelque chose ? Un repas pas encore noté perd tout ce qu'il porte
 * (une proposition d'IA payée) ; un plat écrit ou un favori, seulement ce qui a changé. Une
 * ligne vierge ne compte pas.
 */
private fun EntryUiState.Content.losesOnExit(opened: EntryForm?, photoRemoved: Boolean): Boolean =
    if (form.dishId == null && !editingFavorite) {
        photo != null || form.toDraft().lines.any { !it.blank }
    } else {
        form != opened || photoRemoved || photoRevision > 0
    }
