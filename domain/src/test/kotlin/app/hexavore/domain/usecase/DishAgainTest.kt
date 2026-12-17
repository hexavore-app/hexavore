package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.SampleDiary
import app.hexavore.core.testing.SequentialIdGenerator
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntrySource
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** « Comme hier » rouvre le plat d'hier comme un plat neuf d'aujourd'hui, à valider. */
class DishAgainTest {
    private val diary = InMemoryDiaryRepository()
    private val clock = FixedClock.atNoon(TODAY)
    private val drafts = GetDishDraft(diary, SequentialIdGenerator(), clock)

    @Test
    fun `le plat d'hier devient un brouillon neuf d'aujourd'hui`() = runTest {
        diary.setContent(SampleDiary.day(TODAY.minusDays(1)))

        val draft = requireNotNull(drafts.again(DishId("sample-13")))

        assertNull(draft.dishId, "un nouveau plat, pas une modification")
        assertEquals(TODAY, draft.date)
        assertEquals(3, draft.lines.size)
        assertTrue(draft.lines.all { it.entryId == null })
        assertEquals(EntrySource.PHOTO_AI, draft.source)
        assertNull(draft.favoriteId)
    }

    @Test
    fun `un plat disparu ne rouvre rien`() = runTest {
        assertNull(drafts.again(DishId("disparu")))
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 3, 15)
    }
}
