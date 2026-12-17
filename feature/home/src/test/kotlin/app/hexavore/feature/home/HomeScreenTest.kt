package app.hexavore.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hexavore.core.designsystem.DesignSystemTestTags
import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.SampleDiary
import app.hexavore.core.uitesting.Appels
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.activeEnBas
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.diary.DaySummary
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.NewDish
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.progress.Achievement
import app.hexavore.domain.usecase.GetDaySummary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** L'accueil, par ses états : chacun se montre, répond, et se laisse lire par TalkBack. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val aujourdHui = LocalDate.of(2026, 12, 11)

    @Test
    fun `le chargement ne montre aucun etat de journee`() {
        montre(HomeUiState.Loading)

        ETATS.forEach { compose.onNodeWithTag(it).assertDoesNotExist() }
        compose.assertAccessible(BARRES)
    }

    @Test
    fun `l echec dit l echec et reessaie, sans jamais montrer une journee vide`() {
        val reessai = Compteur()
        montre(HomeUiState.Error, actions = actionsMuettes().copy(onRetry = reessai.rappel))

        compose.onNodeWithTag(HomeTestTags.UNREADABLE_DAY).assertIsDisplayed()
        compose.onNodeWithTag(HomeTestTags.EMPTY_DAY).assertDoesNotExist()
        compose.onNodeWithTag(HomeTestTags.RETRY).performScrollTo().performClick()
        assertEquals(1, reessai.fois)
        compose.assertAccessible(BARRES)
    }

    @Test
    fun `sans objectif, une invitation a le poser`() {
        val pose = Compteur()
        montre(
            contenu(journee(aujourdHui, objectif = null)),
            actions = actionsMuettes().copy(onSetUpGoal = pose.rappel),
        )

        compose.onNodeWithTag(HomeTestTags.NO_GOAL).assertIsDisplayed()
        compose.onNodeWithTag(HomeTestTags.REMAINING).assertDoesNotExist()
        compose.onNodeWithTag(HomeTestTags.SET_UP_GOAL).performScrollTo().performClick()
        assertEquals(1, pose.fois)
        compose.assertAccessible(BARRES)
    }

    @Test
    fun `une journee vide d aujourd hui montre le chiffre restant et l invitation du jour`() {
        montre(contenu(journee(aujourdHui)))

        compose.onNodeWithTag(HomeTestTags.REMAINING).assertIsDisplayed()
        compose.onNodeWithTag(HomeTestTags.EMPTY_DAY).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(HomeTestTags.EMPTY_PAST_DAY).assertDoesNotExist()
        compose.assertAccessible(BARRES)
    }

    @Test
    fun `une journee passee vide se dit au passe, et la puce ramene a aujourd hui`() {
        val hier = aujourdHui.minusDays(1)
        val retour = Compteur()
        montre(contenu(journee(hier)), jour = hier, onBackToToday = retour.rappel)

        compose.onNodeWithTag(HomeTestTags.EMPTY_PAST_DAY).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(HomeTestTags.BACK_TO_TODAY).performClick()
        assertEquals(1, retour.fois)
        compose.assertAccessible(BARRES)
    }

    @Test
    fun `une journee notee montre ses plats et aucun etat vide`() {
        montre(contenu(journee(aujourdHui, plats = true)))

        compose.onNodeWithTag(HomeTestTags.REMAINING).assertIsDisplayed()
        compose.onNodeWithTag(HomeTestTags.EMPTY_DAY).assertDoesNotExist()
        compose.assertAccessible(BARRES)
    }

    @Test
    fun `l en-tete ouvre le poids, les reglages et la progression`() {
        val poids = Compteur()
        val reglages = Compteur()
        val progression = Compteur()
        montre(
            HomeUiState.Loading,
            actions = actionsMuettes().copy(onOpenWeight = poids.rappel, onOpenSettings = reglages.rappel),
            progres = ProgressPanel(onOpen = progression.rappel),
        )

        compose.onNodeWithTag(HomeTestTags.OPEN_WEIGHT).performClick()
        compose.onNodeWithTag(HomeTestTags.OPEN_SETTINGS).performClick()
        compose.onNodeWithTag(HomeTestTags.LEVEL).performClick()
        assertEquals(listOf(1, 1, 1), listOf(poids.fois, reglages.fois, progression.fois))
    }

    @Test
    fun `l anneau de niveau n est que sur aujourd hui`() {
        val hier = aujourdHui.minusDays(1)
        montre(contenu(journee(hier)), jour = hier)

        compose.onNodeWithTag(HomeTestTags.LEVEL).assertDoesNotExist()
    }

    @Test
    fun `l appareil photo part tout de suite quand l IA est prete`() {
        val photo = Compteur()
        montre(HomeUiState.Loading, actions = actionsMuettes().copy(onShoot = photo.rappel))

        compose.onNodeWithTag(HomeTestTags.SHOOT).activeEnBas()
        assertEquals(1, photo.fois)
        compose.onNodeWithTag(HomeTestTags.AI_CONFIGURE).assertDoesNotExist()
    }

    @Test
    fun `sans IA, l appareil photo explique et mene a la cle`() {
        val photo = Compteur()
        val cle = Compteur()
        montre(
            HomeUiState.Loading,
            actions = actionsMuettes().copy(onShoot = photo.rappel, onConfigureAi = cle.rappel),
            ia = false,
        )

        compose.onNodeWithTag(HomeTestTags.SHOOT).activeEnBas()
        compose.assertAccessible(BARRES)
        compose.onNodeWithTag(HomeTestTags.AI_CONFIGURE).performClick()
        assertEquals(0, photo.fois)
        assertEquals(1, cle.fois)
    }

    @Test
    fun `le menu des autres facons mene au scan, a la saisie et aux favoris`() {
        val scan = Compteur()
        val main = Compteur()
        val favoris = Compteur()
        montre(
            HomeUiState.Loading,
            actions = actionsMuettes().copy(
                onScan = scan.rappel,
                onAddDish = main.rappel,
                onOpenFavorites = favoris.rappel,
            ),
        )

        listOf(HomeTestTags.ADD_SCAN, HomeTestTags.ADD_BY_HAND, HomeTestTags.ADD_FAVORITES).forEach { entree ->
            compose.onNodeWithTag(HomeTestTags.MORE).activeEnBas()
            compose.assertAccessible(BARRES)
            compose.onNodeWithTag(entree).activeEnBas()
            compose.waitForIdle()
        }
        assertEquals(listOf(1, 1, 1), listOf(scan.fois, main.fois, favoris.fois))
    }

    @Test
    fun `toucher un plat l ouvre`() {
        val ouverts = Appels<DishId>()
        val resume = journee(aujourdHui, plats = true)
        montre(contenu(resume), actions = actionsMuettes().copy(onEditDish = ouverts::recoit))

        val plat = resume.dishes.first().dish.id
        compose.onNodeWithTag(HomeTestTags.dish(plat)).performScrollTo().performClick()
        assertEquals(listOf(plat), ouverts.tous)
    }

    @Test
    fun `un plat neuf joue son halo, puis la nouvelle est consommee`() {
        val joue = Compteur()
        montre(contenu(journee(aujourdHui, plats = true)), nouvelles = platNeuf(joue))

        compose.waitForIdle()
        assertEquals(1, joue.fois)
        compose.onNodeWithTag(HomeTestTags.REMAINING).assertIsDisplayed()
    }

    @Test
    fun `sans hexagone, la nouvelle est consommee quand meme`() {
        val joue = Compteur()
        montre(contenu(journee(aujourdHui, objectif = null)), nouvelles = platNeuf(joue))

        compose.waitForIdle()
        assertEquals(1, joue.fois)
    }

    @Test
    fun `la celebration attend que l anneau ait joue son gain`() {
        val niveau = Achievement.LevelReached(level = 13, newStage = null)
        var gain by mutableStateOf<PointsGain?>(PointsGain(from = 1190, to = 1200))
        compose.setEcran {
            HomeScreen(
                state = HomeUiState.Loading,
                drawn = true,
                pendingUndo = null,
                actions = actionsMuettes(),
                today = aujourdHui,
                progress = ProgressPanel(celebrating = niveau, gain = gain, onGainShown = {}),
            )
        }

        compose.onNodeWithTag(DesignSystemTestTags.CELEBRATION).assertDoesNotExist()
        gain = null
        compose.onNodeWithTag(DesignSystemTestTags.CELEBRATION).assertExists()
    }

    private fun montre(
        etat: HomeUiState,
        actions: HomeActions = actionsMuettes(),
        jour: LocalDate? = null,
        onBackToToday: () -> Unit = {},
        ia: Boolean = true,
        progres: ProgressPanel = ProgressPanel(),
        nouvelles: HomeNews = HomeNews(),
    ) = compose.setEcran {
        HomeScreen(
            state = etat,
            drawn = true,
            pendingUndo = null,
            actions = actions,
            aiConfigured = ia,
            day = jour,
            today = aujourdHui,
            onBackToToday = onBackToToday,
            progress = progres,
            news = nouvelles,
        )
    }

    private fun platNeuf(joue: Compteur) =
        HomeNews(newDish = NewDish(dishId = DishId("neuf"), kcal = 420.0), onNewDishShown = joue.rappel)

    private fun contenu(resume: DaySummary) = HomeUiState.Content(resume)

    /** Une journée lue par le vrai cas d'usage : ce que l'écran reçoit vraiment. */
    private fun journee(
        date: LocalDate,
        plats: Boolean = false,
        objectif: Goal? = InMemoryGoals.maintenance(date.minusDays(7)),
    ): DaySummary = runBlocking {
        val journal = InMemoryDiaryRepository(if (plats) SampleDiary.day(date) else emptyList())
        GetDaySummary(journal, InMemoryGoals(listOfNotNull(objectif)), FixedClock.atNoon(aujourdHui))(date).first()
    }

    private companion object {
        /**
         * Les barres de macros, 22 dp de haut, gardent leur dessin (choix de l'auteur) :
         * Compose élargit leur zone de toucher à 48 dp, et elles gardent nom et rôle.
         */
        val BARRES = Macro.entries.map(HomeTestTags::macroBar).toSet()

        val ETATS = listOf(
            HomeTestTags.NO_GOAL,
            HomeTestTags.BEFORE_FIRST_GOAL,
            HomeTestTags.UNREADABLE_DAY,
            HomeTestTags.EMPTY_DAY,
            HomeTestTags.EMPTY_PAST_DAY,
        )
    }
}

/** Des actions qui ne font rien : chaque test remplace celle qu'il juge. */
internal fun actionsMuettes() = HomeActions(
    onAddDish = {},
    onScan = {},
    onEditDish = {},
    onDeleteDish = {},
    onToggleFavorite = { _, _ -> },
    onCopyDish = { _, _ -> },
    onAnalyse = {},
    onShoot = {},
    onOpenFavorites = {},
    onUndo = {},
    onUndoExpired = {},
    onRetry = {},
    onSetUpGoal = {},
    onOpenSettings = {},
    onConfigureAi = {},
    onOpenWeight = {},
)
