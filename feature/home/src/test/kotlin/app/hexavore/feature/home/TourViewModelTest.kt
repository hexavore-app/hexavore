package app.hexavore.feature.home

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.domain.tour.TourSettings
import app.hexavore.domain.usecase.HideTourSample
import app.hexavore.domain.usecase.ShowTourSample
import app.hexavore.feature.home.tour.TourReplay
import app.hexavore.feature.home.tour.TourStep
import app.hexavore.feature.home.tour.TourViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Le tour revient tant qu'on n'y a pas répondu (Passer, aller au bout, Configurer) ; fermer
 * l'application n'est pas une réponse.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TourViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val reglages = FakeTourSettings()
    private val journal = InMemoryDiaryRepository()

    @BeforeEach
    fun installeLeFil() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun rendLeFil() = Dispatchers.resetMain()

    @Test
    fun `une premiere ouverture lance le tour et pose les plats d exemple`() = runTest(dispatcher) {
        val viewModel = tour()
        testScheduler.runCurrent()

        assertEquals(TourStep.AI, viewModel.step.value, "Le tour commence par la cle.")
        assertTrue(journal.observeDay(JOUR).first().isNotEmpty(), "Les plats d'exemple ne sont pas la.")
        assertFalse(reglages.seen.value, "Le tour ne doit pas etre oublie avant d'avoir ete repondu.")
    }

    @Test
    fun `passer le tour y repond, et il ne revient plus`() = runTest(dispatcher) {
        val viewModel = tour()
        testScheduler.runCurrent()

        viewModel.onFinish()
        testScheduler.runCurrent()

        assertNull(viewModel.step.value)
        assertTrue(reglages.seen.value)
        assertTrue(journal.observeDay(JOUR).first().isEmpty(), "Les plats d'exemple sont restes.")
    }

    @Test
    fun `aller au bout y repond aussi`() = runTest(dispatcher) {
        val viewModel = tour()
        testScheduler.runCurrent()

        // Sans cle, la derniere etape est celle du mode degrade.
        repeat(TourStep.entries.size) { viewModel.onNext(keyless = true) }
        testScheduler.runCurrent()

        assertNull(viewModel.step.value)
        assertTrue(reglages.seen.value)
    }

    @Test
    fun `partir chercher une cle met le tour en pause, sans y repondre`() = runTest(dispatcher) {
        val viewModel = tour()
        testScheduler.runCurrent()

        viewModel.onConfigure()
        testScheduler.runCurrent()

        assertEquals(TourStep.DAY, viewModel.step.value, "Au retour, le tour reprend apres la cle.")
        assertFalse(reglages.seen.value, "Chercher une cle n'est pas une reponse au tour.")
        assertTrue(journal.observeDay(JOUR).first().isNotEmpty(), "Les plats d'exemple sont partis trop tot.")
    }

    @Test
    fun `une cle deja posee saute l etape de la cle`() = runTest(dispatcher) {
        val viewModel = tour()
        testScheduler.runCurrent()

        viewModel.onKeyConfigured()

        assertEquals(TourStep.DAY, viewModel.step.value)
        viewModel.onKeyConfigured()
        assertEquals(TourStep.DAY, viewModel.step.value, "Une etape plus loin, une cle ne fait plus rien sauter.")
    }

    @Test
    fun `avec une cle, le tour finit sans l etape degradee`() = runTest(dispatcher) {
        val viewModel = tour()
        testScheduler.runCurrent()

        while (viewModel.step.value != TourStep.SETTINGS) viewModel.onNext(keyless = false)
        viewModel.onNext(keyless = false)
        testScheduler.runCurrent()

        assertNull(viewModel.step.value)
        assertTrue(reglages.seen.value)
    }

    @Test
    fun `une ouverture apres un tour abandonne le rejoue, sans doubler les plats`() = runTest(dispatcher) {
        tour()
        testScheduler.runCurrent()
        // L'application se ferme au milieu : rien n'a repondu, et les plats sont restes.
        val seconde = tour()
        testScheduler.runCurrent()

        assertEquals(TourStep.AI, seconde.step.value)
        assertEquals(TAILLE, journal.observeDay(JOUR).first().size, "Les plats d'exemple se sont doubles.")
    }

    @Test
    fun `un tour deja repondu ne se rejoue pas`() = runTest(dispatcher) {
        reglages.seen.value = true

        val viewModel = tour()
        testScheduler.runCurrent()
        testScheduler.runCurrent()

        assertNull(viewModel.step.value)
        assertTrue(journal.observeDay(JOUR).first().isEmpty())
    }

    private fun tour(): TourViewModel {
        val clock = FixedClock.atNoon(JOUR)
        return TourViewModel(
            settings = reglages,
            showSample = ShowTourSample(journal, clock),
            hideSample = HideTourSample(journal),
            // Jamais de rejeu, comme pour un utilisateur.
            replay = TourReplay.NEVER,
        )
    }

    private companion object {
        val JOUR: LocalDate = LocalDate.of(2026, 1, 15)

        /** Trois plats : un par source que le tour montre. */
        const val TAILLE = 3
    }
}

/** Un souvenir de tour qu'on peut lire et poser, sans disque. */
private class FakeTourSettings : TourSettings {
    val seen = MutableStateFlow(false)

    override fun observeSeen(): Flow<Boolean> = seen

    override suspend fun markSeen() {
        seen.value = true
    }
}
