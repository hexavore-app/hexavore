package app.hexavore.feature.progress

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryAppearanceSettings
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProgressStore
import app.hexavore.domain.progress.Achievement.LevelReached
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.Progress
import app.hexavore.domain.progress.StoredProgress
import app.hexavore.domain.usecase.ClaimBadge
import app.hexavore.domain.usecase.ObserveGrowthKind
import app.hexavore.domain.usecase.ObserveProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** L'écran de progression montre ce que le domaine compte, et rien avant. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class ProgressViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @BeforeEach
    fun installer() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun retirer() = Dispatchers.resetMain()

    @Test
    fun `avant la premiere lecture, rien n'est compte`() = runTest(dispatcher) {
        assertEquals(Progress.NONE, modele(StoredProgress()).uiState.value)
    }

    @Test
    fun `les points ranges s'affichent`() = runTest(dispatcher) {
        val modele = modele(StoredProgress(points = 5_000, bestStreak = 12))
        backgroundScope.launch { modele.uiState.collect { } }

        assertEquals(5_000L, modele.uiState.value.points)
        assertEquals(12, modele.uiState.value.tally.bestStreak)
    }

    @Test
    fun `recuperer joue la recompense sur la jauge, puis fete le niveau passe`() = runTest(dispatcher) {
        // 90 points et un palier de 25 a recuperer : le niveau 2 tombe a 100, avec une etape.
        val modele = modele(aRecuperer(points = 90))
        backgroundScope.launch { modele.uiState.collect { } }

        modele.onClaim(Badge.FIRST_SCAN)

        assertEquals(
            ClaimGain(Badge.FIRST_SCAN, from = 90, to = 115, reached = LevelReached(level = 2, newStage = 1)),
            modele.gain.value,
        )
        assertNull(modele.celebrating.value, "rien avant que la jauge arrive")
        assertEquals(emptySet<Badge>(), modele.uiState.value.claimable)

        modele.onGainShown()

        assertNull(modele.gain.value)
        assertEquals(LevelReached(level = 2, newStage = 1), modele.celebrating.value)
        modele.onCelebrated()
        assertNull(modele.celebrating.value)
    }

    @Test
    fun `un double toucher ne paie pas deux fois`() = runTest(dispatcher) {
        val store = InMemoryProgressStore(aRecuperer(points = 0))
        val modele = modele(store)
        backgroundScope.launch { modele.uiState.collect { } }

        modele.onClaim(Badge.FIRST_SCAN)
        modele.onClaim(Badge.FIRST_SCAN)
        modele.onGainShown()
        modele.onClaim(Badge.FIRST_SCAN)

        assertEquals(Badge.FIRST_SCAN.reward.toLong(), store.stored.points)
        assertNull(modele.celebrating.value, "25 points ne passent pas un niveau")
    }

    private fun aRecuperer(points: Long) = StoredProgress(
        points = points,
        unlocked = mapOf(Badge.FIRST_SCAN to DAY),
        unclaimed = setOf(Badge.FIRST_SCAN),
    )

    private fun modele(stored: StoredProgress) = modele(InMemoryProgressStore(stored))

    private fun modele(store: InMemoryProgressStore) = ProgressViewModel(
        ObserveProgress(
            InMemoryDiaryRepository(),
            InMemoryGoals(),
            store,
            FixedClock.atNoon(DAY),
        ),
        ObserveGrowthKind(InMemoryAppearanceSettings()),
        ClaimBadge(store),
    )

    private companion object {
        val DAY: LocalDate = LocalDate.of(2026, 3, 15)
    }
}
