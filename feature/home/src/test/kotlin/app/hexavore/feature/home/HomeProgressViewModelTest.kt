package app.hexavore.feature.home

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryAppearanceSettings
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProgressStore
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntryId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FoodEntry
import app.hexavore.domain.nutrition.Macros
import app.hexavore.domain.progress.Achievement
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.usecase.AdvanceProgress
import app.hexavore.domain.usecase.ObserveGrowthKind
import app.hexavore.domain.usecase.ObserveProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** Un palier ne se fête qu'une fois, même si le flux repart au retour sur l'accueil. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class HomeProgressViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val clock = FixedClock.atNoon(TODAY)
    private val store = InMemoryProgressStore()
    private val diary = InMemoryDiaryRepository(dishesOn(TODAY, count = 10))

    /** Trois journées pleines avant aujourd'hui : 180 points, le niveau 2. */
    private val niveau = InMemoryDiaryRepository((1L..3L).flatMap { dishesOn(TODAY.minusDays(it), count = 3) })

    @BeforeEach
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `un palier qui tombe ne se fete pas, sa pastille attend qu on le recupere`() = runTest {
        val viewModel = viewModel()
        val observation = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        assertEquals(emptyList<Achievement>(), viewModel.celebrating.value)
        assertTrue(Badge.DISHES_10 in viewModel.uiState.value.claimable)
        observation.cancel()
    }

    @Test
    fun `un niveau passe se fete`() = runTest {
        val viewModel = viewModel(niveau)
        val observation = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        assertEquals(listOf(Achievement.LevelReached(level = 2, newStage = 1)), viewModel.celebrating.value)
        observation.cancel()
    }

    @Test
    fun `un niveau deja fete ne revient pas quand l ecran est rouvert`() = runTest {
        // Le flux s'arrete et repart.
        val viewModel = viewModel(niveau)
        val premiere = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        viewModel.onCelebrated()
        premiere.cancel()
        advanceUntilIdle()

        val seconde = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        assertEquals(emptyList<Achievement>(), viewModel.celebrating.value)
        seconde.cancel()
    }

    @Test
    fun `une animation interrompue ne se rejoue pas non plus`() = runTest {
        // On navigue pendant la gerbe : `onCelebrated` n'est jamais appele, et la file ne
        // se remplit pas deux fois.
        val viewModel = viewModel(niveau)
        val premiere = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        val avant = viewModel.celebrating.value
        premiere.cancel()
        advanceUntilIdle()

        val seconde = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        assertEquals(avant, viewModel.celebrating.value, "la file ne doit pas s'allonger")
        seconde.cancel()
    }

    @Test
    fun `la premiere lecture n est pas un gain`() = runTest {
        val viewModel = viewModel(InMemoryDiaryRepository(dishesOn(TODAY, count = 1)))
        val observation = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        assertNull(viewModel.gain.value)
        observation.cancel()
    }

    @Test
    fun `un plat qui rapporte laisse un gain, depuis les points d avant`() = runTest {
        val sobre = InMemoryDiaryRepository(dishesOn(TODAY, count = 1))
        val viewModel = viewModel(sobre)
        val observation = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        val avant = viewModel.uiState.value.points

        sobre.save(dishesOn(TODAY, count = 2).last())
        advanceUntilIdle()

        assertEquals(PointsGain(from = avant, to = viewModel.uiState.value.points), viewModel.gain.value)
        observation.cancel()
    }

    @Test
    fun `l anneau rend ce qu il a montre, et garde ce qui est venu depuis`() = runTest {
        val sobre = InMemoryDiaryRepository(dishesOn(TODAY, count = 1))
        val viewModel = viewModel(sobre)
        val observation = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()
        sobre.save(dishesOn(TODAY, count = 2).last())
        advanceUntilIdle()
        val premier = viewModel.gain.value!!
        sobre.save(dishesOn(TODAY, count = 3).last())
        advanceUntilIdle()
        val total = viewModel.uiState.value.points

        viewModel.onGainShown(upTo = premier.to)
        assertEquals(PointsGain(from = premier.to, to = total), viewModel.gain.value)

        viewModel.onGainShown(upTo = total)
        assertNull(viewModel.gain.value)
        observation.cancel()
    }

    @Test
    fun `le premier plat du jour fait monter la serie, que le gain porte`() = runTest {
        val journal = InMemoryDiaryRepository(dishesOn(TODAY.minusDays(1), count = 1))
        val viewModel = viewModel(journal)
        val observation = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        journal.save(dishesOn(TODAY, count = 1).first().copy(id = DishId("aujourdhui")))
        advanceUntilIdle()

        assertEquals(2, viewModel.gain.value?.streak)
        observation.cancel()
    }

    @Test
    fun `un second plat ne refait pas monter la serie`() = runTest {
        val journal = InMemoryDiaryRepository(dishesOn(TODAY, count = 1))
        val viewModel = viewModel(journal)
        val observation = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        journal.save(dishesOn(TODAY, count = 2).last())
        advanceUntilIdle()

        assertNull(viewModel.gain.value?.streak)
        observation.cancel()
    }

    @Test
    fun `le premier plat apres une serie cassee fait reprendre ce qui pousse`() = runTest {
        val journal = InMemoryDiaryRepository(dishesOn(TODAY.minusDays(5), count = 1))
        val viewModel = viewModel(journal)
        val observation = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        journal.save(dishesOn(TODAY, count = 1).first().copy(id = DishId("reprise")))
        advanceUntilIdle()

        assertEquals(true, viewModel.gain.value?.regrew)
        viewModel.onGainShown(upTo = viewModel.gain.value!!.from)
        assertEquals(false, viewModel.gain.value?.regrew, "la reprise se joue une fois")
        observation.cancel()
    }

    @Test
    fun `un plat qui ne releve rien de fane ne rejoue pas la reprise`() = runTest {
        val journal = InMemoryDiaryRepository(dishesOn(TODAY, count = 1))
        val viewModel = viewModel(journal)
        val observation = backgroundScope.launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        journal.save(dishesOn(TODAY, count = 2).last())
        advanceUntilIdle()

        assertEquals(false, viewModel.gain.value?.regrew)
        observation.cancel()
    }

    private fun viewModel(journal: InMemoryDiaryRepository = diary) = HomeProgressViewModel(
        observeProgress = ObserveProgress(journal, InMemoryGoals(), store, clock),
        advanceProgress = AdvanceProgress(store, clock),
        observeGrowthKind = ObserveGrowthKind(InMemoryAppearanceSettings()),
    )

    private fun dishesOn(date: LocalDate, count: Int): List<Dish> = List(count) { index ->
        Dish(
            id = DishId("plat-$index"),
            date = date,
            source = EntrySource.MANUAL,
            loggedAt = date.atTime(12, index % 60).toInstant(ZoneOffset.UTC),
            entries = listOf(
                FoodEntry(
                    id = EntryId("ligne-$index"),
                    dishId = DishId("plat-$index"),
                    displayName = "Aliment",
                    quantity = 100.0,
                    unit = "g",
                    grams = 100.0,
                    macros = Macros(10.0, 1.0, 2.0, 0.5, 0.5, 1.0),
                ),
            ),
        )
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 9, 29)
    }
}
