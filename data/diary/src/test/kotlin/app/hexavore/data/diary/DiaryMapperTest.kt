package app.hexavore.data.diary

import app.hexavore.core.database.dao.DishWithEntries
import app.hexavore.core.database.entity.DishEntity
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.MealMoment
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * Ce que la correspondance fait d'une valeur inconnue : une source inconnue devient
 * `MANUAL`, un moment inconnu devient `null` pour laisser l'heure décider.
 */
class DiaryMapperTest {
    @Test
    fun `un moment inconnu se lit comme absent`() {
        assertNull(plat(moment = "BRUNCH").toDomain().moment)
    }

    @Test
    fun `un moment connu se lit tel quel`() {
        assertEquals(MealMoment.DINNER, plat(moment = "DINNER").toDomain().moment)
    }

    @Test
    fun `une source inconnue retombe sur la saisie manuelle`() {
        assertEquals(EntrySource.MANUAL, plat(source = "TELEPATHIE").toDomain().source)
    }

    private fun plat(source: String = "MANUAL", moment: String? = null) = DishWithEntries(
        dish = DishEntity(
            id = "d1",
            date = "2026-03-15",
            source = source,
            loggedAt = 0L,
            title = null,
            moment = moment,
            createdAt = 0L,
            updatedAt = 0L,
        ),
        entries = emptyList(),
    )
}
