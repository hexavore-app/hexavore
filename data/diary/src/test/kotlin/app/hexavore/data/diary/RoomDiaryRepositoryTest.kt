package app.hexavore.data.diary

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.hexavore.core.database.HexavoreDatabase
import app.hexavore.core.database.entity.FoodEntity
import app.hexavore.core.testing.FixedClock
import app.hexavore.domain.food.FoodId
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * Le contrat joué sur Room, sous Robolectric : transaction, cascade, `ORDER BY`, `REAL`
 * nullable.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [ROBOLECTRIC_SDK])
class RoomDiaryRepositoryTest : DiaryContract() {
    private val bases = mutableListOf<HexavoreDatabase>()

    @After
    fun fermer() = bases.forEach { it.close() }

    override fun open(): OpenJournal {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val base = Room
            .inMemoryDatabaseBuilder(context, HexavoreDatabase::class.java)
            .build()
            .also(bases::add)

        return OpenJournal(
            diary = RoomDiaryRepository(
                dao = base.diaryDao(),
                calendar = base.calendarDao(),
                favorites = base.favoriteDishDao(),
                clock = FixedClock(MAINTENANT),
            ),
            citations = RoomFoodCitations(base.foodCitationsDao()),
            // La fiche doit exister avant le plat qui la cite.
            givenFood = { base.foodDao().upsert(fiche(it)) },
        )
    }

    /** La fiche la plus dépouillée que la table accepte : seul son identifiant compte ici. */
    private fun fiche(id: FoodId) = FoodEntity(
        id = id.value,
        source = "CUSTOM",
        sourceRef = null,
        name = id.value,
        nameSearch = id.value,
        brand = null,
        kcal100 = null,
        protein100 = null,
        carb100 = null,
        sugar100 = null,
        fat100 = null,
        fiber100 = null,
        saturatedFat100 = null,
        salt100 = null,
        defaultServingG = null,
        isLiquid = null,
        fetchedAt = null,
        lastUsedAt = null,
        useCount = 0,
        isFavorite = false,
        createdAt = MAINTENANT.toEpochMilli(),
        updatedAt = MAINTENANT.toEpochMilli(),
    )

    private companion object {
        val MAINTENANT: Instant = Instant.parse("2026-08-10T10:00:00Z")
    }
}

/** Une version embarquée par Robolectric : ces tests portent sur SQLite, pas sur une API. */
internal const val ROBOLECTRIC_SDK = 33
