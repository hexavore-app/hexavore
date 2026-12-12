package app.hexavore.feature.entry

import androidx.lifecycle.SavedStateHandle
import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.FixedLanguage
import app.hexavore.core.testing.InMemoryAiExchanges
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryDishPhotos
import app.hexavore.core.testing.InMemoryFavoriteDishes
import app.hexavore.core.testing.InMemoryFoodCatalog
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryNewDishNews
import app.hexavore.core.testing.InMemoryProfiles
import app.hexavore.core.testing.InMemorySelectedDay
import app.hexavore.core.testing.RecordedReports
import app.hexavore.core.testing.SequentialIdGenerator
import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.EstimatedUnit
import app.hexavore.domain.ai.EstimationOutcome
import app.hexavore.domain.ai.InMemoryPendingProposal
import app.hexavore.domain.ai.Recognition
import app.hexavore.domain.ai.RecognitionInput
import app.hexavore.domain.ai.RecognitionOutcome
import app.hexavore.domain.ai.RecognizedItem
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.DishPhotos
import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.diary.EntryId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FoodEntry
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodServing
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.Macros
import app.hexavore.domain.nutrition.NutrientValues
import app.hexavore.domain.usecase.AddFoodLine
import app.hexavore.domain.usecase.AttachDishPhoto
import app.hexavore.domain.usecase.ChooseDishPhoto
import app.hexavore.domain.usecase.CopyDishToDate
import app.hexavore.domain.usecase.CreateDraft
import app.hexavore.domain.usecase.DeleteDish
import app.hexavore.domain.usecase.GetDaySummary
import app.hexavore.domain.usecase.GetDishDraft
import app.hexavore.domain.usecase.GetFavoriteDraft
import app.hexavore.domain.usecase.KeptDraftPhoto
import app.hexavore.domain.usecase.LogDish
import app.hexavore.domain.usecase.ObserveUnitSystem
import app.hexavore.domain.usecase.OpenDraft
import app.hexavore.domain.usecase.OpenDraftPhoto
import app.hexavore.domain.usecase.ProposeFavoriteName
import app.hexavore.domain.usecase.RemoveFavoriteDish
import app.hexavore.domain.usecase.ReportAnalysis
import app.hexavore.domain.usecase.ResolveFoodLabel
import app.hexavore.domain.usecase.ResolveRecognition
import app.hexavore.domain.usecase.ReviseMeal
import app.hexavore.domain.usecase.SaveDraft
import app.hexavore.domain.usecase.SaveFavoriteDish
import app.hexavore.domain.usecase.UpdateDish
import app.hexavore.domain.usecase.UpdateFavoriteDish
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import java.time.LocalDate

/**
 * Le décor commun des tests de l'écran de validation : les dépôts en mémoire, la fabrique
 * du `ViewModel` et ses arguments de route, les fiches et la proposition déposée.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal abstract class EntryViewModelFixture {
    protected val dispatcher = UnconfinedTestDispatcher()
    protected val jour = LocalDate.of(2026, 3, 15)
    protected val clock = FixedClock.atNoon(jour)
    protected val diary = InMemoryDiaryRepository()
    protected val catalogue = InMemoryFoodCatalog()
    protected val ids = SequentialIdGenerator()

    /** Une seule fabrique, donc un seul jour regarde. */
    protected val create = CreateDraft(clock, ids, InMemorySelectedDay(clock.today()))

    /** Un objectif de maintien : le restant se compte par rapport à lui. */
    protected val objectif = InMemoryGoals.maintenance(jour)
    protected val goals = InMemoryGoals(listOf(objectif))

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Le premier état qui n'est plus un chargement : le contenu, ou l'aveu qu'il n'y en a pas. */
    protected suspend fun EntryViewModel.settled(): EntryUiState =
        uiState.first { it is EntryUiState.Content || it is EntryUiState.Unavailable }

    // --- Decor ---------------------------------------------------------------

    protected fun platDeja(kcal: Double): Dish {
        val id = DishId("plat-deja")
        return Dish(
            id = id,
            date = jour,
            source = EntrySource.MANUAL,
            loggedAt = clock.now(),
            entries = listOf(
                FoodEntry(
                    id = EntryId("ligne-deja"),
                    dishId = id,
                    displayName = "Deja note",
                    quantity = 100.0,
                    unit = "g",
                    grams = 100.0,
                    macros = Macros.caloriesOnly(kcal),
                ),
            ),
        )
    }

    protected fun remplir(viewModel: EntryViewModel, id: DraftLineId, nom: String = "Riz", kcal: String = "195") {
        viewModel.onLineEdit(id, LineEdit.Name(nom))
        viewModel.onLineEdit(id, LineEdit.Quantity("150"))
        viewModel.onLineEdit(id, LineEdit.MacroValue(Macro.CALORIES, kcal))
    }

    protected suspend fun EntryViewModel.content(): EntryUiState.Content =
        uiState.filterIsInstance<EntryUiState.Content>().first()

    /**
     * Ce que fait l'écran quand la recherche rend une fiche : appeler le `ViewModel`, pas
     * remplir son `SavedStateHandle`.
     */
    protected fun ajouterAliment(viewModel: EntryViewModel, food: Food = RIZ) {
        runBlocking { catalogue.save(food) }
        viewModel.onFoodPicked(food.id)
    }

    @Suppress("LongParameterList")
    protected fun viewModel(
        dishId: String? = null,
        favoriteId: String? = null,
        scannedFoodId: String? = null,
        proposal: Boolean = false,
        editingFavorite: Boolean = false,
        depot: DishPhotos = photos,
        /**
         * Le `SavedStateHandle` de l'écran ; le passer à un second `ViewModel` imite une
         * recréation.
         */
        handle: SavedStateHandle = route(dishId, favoriteId, scannedFoodId, proposal, editingFavorite),
        objectifs: Goals = goals,
    ) = EntryViewModel(
        savedStateHandle = handle,
        composition = DraftComposition(
            openDraft = OpenDraft(
                dishes = GetDishDraft(diary, ids, clock),
                favorites = GetFavoriteDraft(favoris, catalogue, create, ids),
                create = create,
                foods = catalogue,
                pending = pending,
            ),
            addFoodLine = AddFoodLine(catalogue, create),
            observeUnitSystem = ObserveUnitSystem(profils),
            openDraftPhoto = OpenDraftPhoto(depot),
            attachDishPhoto = AttachDishPhoto(depot),
            chooseDishPhoto = ChooseDishPhoto(depot),
            keptDraftPhoto = KeptDraftPhoto(depot),
        ),
        getDaySummary = GetDaySummary(diary, objectifs, clock),
        saveDraft = SaveDraft(
            log = LogDish(diary, catalogue, favoris, clock, ids),
            update = UpdateDish(diary, ids),
            news = InMemoryNewDishNews(),
        ),
        favorites = DraftFavorites(
            saveFavoriteDish = SaveFavoriteDish(favoris, ids),
            removeFavoriteDish = RemoveFavoriteDish(favoris),
            proposeFavoriteName = ProposeFavoriteName(favoris),
            updateFavoriteDish = UpdateFavoriteDish(favoris, diary),
        ),
        dishActions = DraftFiling(
            copyTo = CopyDishToDate(diary, clock, ids),
            delete = DeleteDish(diary),
            reporting = DraftReporting(ReportAnalysis(rapports), echanges, photos),
            revising = DraftRevising(
                revise = ReviseMeal(
                    recognizer = { input ->
                        envoyes += input
                        reponse
                    },
                    resolve = resolution,
                ),
                photos = { null },
                settings = { null },
            ),
        ),
        clock = clock,
    )

    protected fun route(
        dishId: String? = null,
        favoriteId: String? = null,
        scannedFoodId: String? = null,
        proposal: Boolean = false,
        editingFavorite: Boolean = false,
    ) = SavedStateHandle(
        listOfNotNull(
            dishId?.let { "dishId" to it },
            favoriteId?.let { "favoriteId" to it },
            scannedFoodId?.let { "scannedFoodId" to it },
            "proposal" to proposal,
            "editingFavorite" to editingFavorite,
        ).toMap(),
    )

    /** Ce qu'un signalement aurait envoye : le vrai ouvrirait un courriel. */
    protected val rapports = RecordedReports()
    protected val echanges = InMemoryAiExchanges()

    protected val profils = InMemoryProfiles()
    protected val photos = InMemoryDishPhotos()

    /** Deux images de decor : ce port designe un fichier, il ne le lit jamais. */
    protected val image = byteArrayOf(1, 2, 3)
    protected val autreImage = byteArrayOf(4, 5, 6)

    protected val favoris = InMemoryFavoriteDishes()

    /** Le dépôt des propositions, partagé entre l'analyse qui dépose et l'écran qui reprend. */
    protected val pending = InMemoryPendingProposal()

    protected val resolution = ResolveRecognition(
        ResolveFoodLabel(catalogue, FixedLanguage()),
        create,
        // Aucun repli : ces cas veulent des lignes vides.
        estimate = { EstimationOutcome.Estimated(emptyList()) },
        // Le francais : les libelles des decors de ce fichier le sont.
        languages = FixedLanguage(),
    )

    /** Ce que l'analyse aurait déposé, déjà résolu, avec la phrase envoyée au modèle. */
    protected suspend fun deposer(vararg items: RecognizedItem, phrase: String? = null) {
        pending.offer(resolution(Recognition(items.toList()), EntrySource.TEXT_AI).copy(request = phrase))
    }

    /** Ce que la reprise a envoyé au modèle, et ce qu'il répond. */
    protected val envoyes = mutableListOf<RecognitionInput>()
    protected var reponse: RecognitionOutcome = RecognitionOutcome.Failed(AiError.Unparseable)

    protected fun item(label: String, quantity: Double) =
        RecognizedItem(label = label, quantity = quantity, unit = EstimatedUnit.G, confidence = 0.9f)

    companion object {
        /** Bien plus qu'il n'en faut en temps virtuel, où rien ne s'écoule seul. */
        const val OUVERTURE_MILLIS = 1_000L

        val RIZ = Food(
            id = FoodId("f-riz"),
            source = FoodSource.CIQUAL,
            sourceRef = "9104",
            name = "Riz blanc, cuit",
            per100g = NutrientValues(kcal = 155.0),
        )

        val POMME = Food(
            id = FoodId("f-pomme"),
            source = FoodSource.CIQUAL,
            sourceRef = "13039",
            name = "Pomme, chair et peau, crue",
            per100g = NutrientValues(kcal = 54.0, fiber = 1.4),
            servings = listOf(FoodServing("1 pomme moyenne", grams = 150.0, isDefault = true)),
        )

        val POULET = Food(
            id = FoodId("f-poulet"),
            source = FoodSource.CIQUAL,
            sourceRef = "36005",
            name = "Poulet roti",
            per100g = NutrientValues(kcal = 200.0),
        )
    }
}
