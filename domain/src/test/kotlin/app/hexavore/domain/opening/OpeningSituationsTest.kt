package app.hexavore.domain.opening

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProgressStore
import app.hexavore.domain.ai.AiConfiguration
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.AiSettings
import app.hexavore.domain.ai.ApiKey
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.report.CrashReports
import app.hexavore.domain.tour.TourSettings
import app.hexavore.domain.usecase.ObserveProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** Ce que l'ouverture sait de l'application. Un port en panne vaut la réponse prudente. */
class OpeningSituationsTest {
    @Test
    fun `chaque port dit sa part`() = runTest {
        val situation = OpeningSituations(
            ai = { CONFIGURATION },
            tour = TourSeen(flowOf(true)),
            crashes = Pending("une trace"),
            progress = progress((2L..8L).map { dish(TODAY.minusDays(it)) }),
        ).current()

        assertEquals(
            OpeningSituation(
                aiConfigured = true,
                tourSeen = true,
                crashPending = true,
                frozen = setOf(TODAY.minusDays(1)),
                // Sept journees notees valent le niveau 2 : la deuxieme etape.
                stage = 1,
            ),
            situation,
        )
    }

    @Test
    fun `rien de configure, rien de vu, rien en attente`() = runTest {
        val situation = OpeningSituations(
            ai = { null },
            tour = TourSeen(flowOf(false)),
            crashes = Pending(null),
            progress = progress(emptyList()),
        ).current()

        assertEquals(OpeningSituation(aiConfigured = false, tourSeen = false, crashPending = false), situation)
    }

    @Test
    fun `un port qui echoue vaut la reponse prudente`() = runTest {
        val panne = IllegalStateException("panne")
        val situation = OpeningSituations(
            ai = AiSettings { throw panne },
            tour = TourSeen(flow { throw panne }),
            crashes = object : CrashReports {
                override suspend fun pending(): String = throw panne

                override suspend fun clear() = Unit
            },
            progress = progress(emptyList(), failing = true),
        ).current()

        assertEquals(OpeningSituation(aiConfigured = false, tourSeen = false, crashPending = false), situation)
    }

    @Test
    fun `un message ne parait qu'apres le tour, et jamais sur un plantage`() {
        assertTrue(OpeningSituation(aiConfigured = false, tourSeen = true, crashPending = false).quiet)
        assertFalse(OpeningSituation(aiConfigured = true, tourSeen = false, crashPending = false).quiet)
        assertFalse(OpeningSituation(aiConfigured = true, tourSeen = true, crashPending = true).quiet)
    }

    private fun progress(dishes: List<Dish>, failing: Boolean = false) = ObserveProgress(
        InMemoryDiaryRepository(dishes),
        InMemoryGoals(failure = failing),
        InMemoryProgressStore(),
        FixedClock.atNoon(TODAY),
    )

    private fun dish(date: LocalDate) = Dish(
        id = DishId("plat-$date"),
        date = date,
        source = EntrySource.MANUAL,
        loggedAt = FixedClock.atNoon(date).instant,
        entries = emptyList(),
    )

    private class TourSeen(private val seen: Flow<Boolean>) : TourSettings {
        override fun observeSeen(): Flow<Boolean> = seen

        override suspend fun markSeen() = Unit
    }

    private class Pending(private val trace: String?) : CrashReports {
        override suspend fun pending(): String? = trace

        override suspend fun clear() = Unit
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 10, 25)

        val CONFIGURATION = AiConfiguration(
            provider = AiProvider.GEMINI,
            apiKey = ApiKey("cle-de-test"),
            model = "modele",
            baseUrl = "https://exemple.invalid/",
        )
    }
}
