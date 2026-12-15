package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProgressStore
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntryId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.diary.FoodEntry
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalId
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.nutrition.Macros
import app.hexavore.domain.progress.Achievement
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.Joker
import app.hexavore.domain.progress.Level
import app.hexavore.domain.progress.Points
import app.hexavore.domain.progress.StoredProgress
import app.hexavore.domain.progress.Streaks
import app.hexavore.domain.progress.Vitality
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * La progression, du journal à l'affichage. Ce qui se dérive et ce qui se range diffèrent :
 * la lecture garde le plus grand des deux.
 */
internal class ProgressTest {
    private val clock = FixedClock.atNoon(TODAY)
    private val store = InMemoryProgressStore()

    // --- Ce qui se derive --------------------------------------------------------

    @Test
    fun `chaque plat rapporte des points le jour meme`() = runTest {
        // La recompense est immediate : c'est ce qui la rend une recompense.
        val progress = observe(dishesOn(TODAY, count = 2))

        assertEquals(2L * Points.PER_DISH, progress.points)
    }

    @Test
    fun `seuls les trois premiers plats du jour rapportent`() = runTest {
        // Decouper un repas en dix plats ne paie pas.
        val progress = observe(dishesOn(TODAY, count = Points.DISHES_PER_DAY + 4))

        assertEquals(Points.DISHES_PER_DAY.toLong() * Points.PER_DISH, progress.points)
    }

    @Test
    fun `le plafond se compte jour par jour`() = runTest {
        val progress = observe(dishesOn(TODAY, count = 3) + dishesOn(TODAY.minusDays(1), count = 3))

        assertEquals(6L * Points.PER_DISH + Points.PER_LOGGED_DAY, progress.points)
    }

    @Test
    fun `une journee close ajoute ce qu'une journee en cours n'ajoute pas`() = runTest {
        // Le jour en cours ne paie pas sa journee.
        val progress = observe(dishesOn(TODAY.minusDays(1), count = 1))

        assertEquals(Points.PER_DISH + Points.PER_LOGGED_DAY.toLong(), progress.points)
    }

    @Test
    fun `une journee close et parfaite rapporte les deux`() = runTest {
        val progress = observe(dishesOn(TODAY.minusDays(1), count = 1, kcal = 2000.0, protein = 120.0))

        assertEquals(
            Points.PER_DISH + Points.PER_LOGGED_DAY + Points.PER_PERFECT_DAY.toLong(),
            progress.points,
        )
        assertEquals(1, progress.streaks.perfect)
    }

    @Test
    fun `les modes essayes se lisent dans les plats eux-memes`() = runTest {
        // La decouverte se lit dans les plats.
        val progress = observe(dishesOn(TODAY, count = 1, source = EntrySource.BARCODE))

        assertTrue(Badge.FIRST_SCAN in progress.tally.discovered)
        assertFalse(Badge.FIRST_PHOTO in progress.tally.discovered)
    }

    @Test
    fun `chaque mode de saisie a sa decouverte`() = runTest {
        val dishes = dishesOn(TODAY, count = 1, source = EntrySource.PHOTO_AI) +
            dishesOn(TODAY.minusDays(1), count = 1, source = EntrySource.TEXT_AI)

        val progress = observe(dishes)

        assertEquals(setOf(Badge.FIRST_PHOTO, Badge.FIRST_TEXT), progress.tally.discovered)
    }

    @Test
    fun `un plat ne a partir d'un favori prouve qu'on sait les enregistrer`() = runTest {
        val dish = dishesOn(TODAY, count = 1).single().copy(favoriteId = FavoriteDishId("favori"))

        val progress = observe(listOf(dish))

        assertEquals(setOf(Badge.FIRST_FAVORITE), progress.tally.discovered)
    }

    @Test
    fun `les paliers deja pris s'ajoutent aux points du journal`() = runTest {
        val store = InMemoryProgressStore(StoredProgress(unlocked = mapOf(Badge.STREAK_3 to TODAY)))

        val progress = ObserveProgress(
            InMemoryDiaryRepository(dishesOn(TODAY, count = 1)),
            InMemoryGoals(listOf(GOAL)),
            store,
            clock,
        )().first()

        assertEquals(Points.PER_DISH.toLong() + Badge.STREAK_3.reward, progress.points)
    }

    // --- Le prochain palier ----------------------------------------------------

    @Test
    fun `sans rien de fait, le prochain palier est la premiere serie`() = runTest {
        assertEquals(Badge.STREAK_3, observe(emptyList()).next)
    }

    @Test
    fun `le prochain palier est celui dont il manque le moins, rapporte a son seuil`() = runTest {
        // Il manque 1 jour sur 7 a la serie (14 %), 5 plats sur 50 au volume (10 %),
        // et tout le seuil au premier jour parfait : c'est le volume qui est le plus pres.
        val store = InMemoryProgressStore(
            StoredProgress(bestStreak = 6, unlocked = mapOf(Badge.STREAK_3 to TODAY, Badge.DISHES_10 to TODAY)),
        )

        val progress = ObserveProgress(
            InMemoryDiaryRepository(dishesOn(TODAY, count = 45)),
            InMemoryGoals(listOf(GOAL)),
            store,
            clock,
        )().first()

        assertEquals(Badge.DISHES_50, progress.next)
    }

    @Test
    fun `une decouverte n'est jamais annoncee comme le prochain palier`() = runTest {
        val allButDiscoveries = Badge.entries.filter { it.family != Badge.Family.DISCOVERY }
        val store = InMemoryProgressStore(StoredProgress(unlocked = allButDiscoveries.associateWith { TODAY }))

        val progress = ObserveProgress(InMemoryDiaryRepository(), InMemoryGoals(listOf(GOAL)), store, clock)().first()

        assertEquals(null, progress.next)
    }

    // --- Ce qui se range ---------------------------------------------------------

    @Test
    fun `un plancher range l'emporte sur un journal qui a maigri`() = runTest {
        // Le plancher range tient face a un journal corrige.
        val store = InMemoryProgressStore(StoredProgress(points = 5_000, bestStreak = 120))
        val progress = ObserveProgress(
            InMemoryDiaryRepository(dishesOn(TODAY, count = 1)),
            InMemoryGoals(listOf(GOAL)),
            store,
            clock,
        )().first()

        assertEquals(5_000L, progress.points)
        assertEquals(120, progress.tally.bestStreak)
    }

    /** Les plats du tour ne rapportent ni points ni paliers, jusqu'au bout de la chaîne. */
    @Test
    fun `les plats du tour ne rapportent ni points ni paliers`() = runTest {
        val diary = InMemoryDiaryRepository()
        ShowTourSample(diary, clock)()
        val observe = ObserveProgress(diary, InMemoryGoals(listOf(GOAL)), store, clock)

        val progress = observe().first()
        val fallen = AdvanceProgress(store, clock)(progress)

        assertEquals(0, progress.tally.dishes, "le journal ne porte que les plats du tour")
        assertEquals(0L, progress.points)
        assertNull(fallen, "aucun niveau ne doit passer pendant le tour")
        assertTrue(store.stored.unlocked.isEmpty())
    }

    @Test
    fun `avancer fige les paliers atteints, leurs points a recuperer`() = runTest {
        val diary = InMemoryDiaryRepository(dishesOn(TODAY, count = 10))
        val observe = ObserveProgress(diary, InMemoryGoals(listOf(GOAL)), store, clock)
        val avant = observe().first()

        AdvanceProgress(store, clock)(avant)
        val apres = observe().first()

        assertEquals(TODAY, store.stored.unlocked[Badge.DISHES_10])
        assertTrue(Badge.DISHES_10 in apres.claimable)
        assertEquals(avant.points, apres.points, "un palier qui tombe ne rapporte rien tout seul")
    }

    @Test
    fun `recuperer un palier verse ses points, une seule fois`() = runTest {
        val diary = InMemoryDiaryRepository(dishesOn(TODAY, count = 10))
        val observe = ObserveProgress(diary, InMemoryGoals(listOf(GOAL)), store, clock)
        AdvanceProgress(store, clock)(observe().first())
        val avant = observe().first()
        val recuperer = ClaimBadge(store)

        recuperer(avant, Badge.DISHES_10)
        val apres = observe().first()
        recuperer(apres, Badge.DISHES_10)

        assertEquals(avant.points + Badge.DISHES_10.reward, apres.points)
        assertEquals(apres.points, observe().first().points)
        assertTrue(apres.claimable.isEmpty())
    }

    @Test
    fun `recuperer fait passer le niveau, et l accueil ne le fete pas une seconde fois`() = runTest {
        val seuil = Level.thresholdOf(2)
        val proche = InMemoryProgressStore(
            StoredProgress(
                points = seuil - 10,
                unlocked = mapOf(Badge.STREAK_3 to TODAY),
                unclaimed = setOf(Badge.STREAK_3),
            ),
        )
        val observe = ObserveProgress(InMemoryDiaryRepository(), InMemoryGoals(listOf(GOAL)), proche, clock)

        val passe = ClaimBadge(proche)(observe().first(), Badge.STREAK_3)
        val accueil = AdvanceProgress(proche, clock)(observe().first())

        assertEquals(2, passe?.level)
        assertNull(accueil)
    }

    @Test
    fun `un palier pris avant la mise a jour compte comme recupere`() = runTest {
        val ancien = InMemoryProgressStore(StoredProgress(unlocked = mapOf(Badge.STREAK_3 to TODAY)))

        val progress = ObserveProgress(InMemoryDiaryRepository(), InMemoryGoals(listOf(GOAL)), ancien, clock)().first()

        assertEquals(Badge.STREAK_3.reward.toLong(), progress.points)
        assertTrue(progress.claimable.isEmpty())
    }

    @Test
    fun `un niveau gagne se fete une fois, avec l'etape qui change`() = runTest {
        val diary = InMemoryDiaryRepository((1L..3L).flatMap { dishesOn(TODAY.minusDays(it), count = 3) })
        val observe = ObserveProgress(diary, InMemoryGoals(listOf(GOAL)), store, clock)
        val advance = AdvanceProgress(store, clock)

        val fallen = advance(observe().first())
        val again = advance(observe().first())

        assertEquals(Achievement.LevelReached(level = 2, newStage = 1), fallen)
        assertNull(again)
    }

    @Test
    fun `un niveau sans nouvelle etape se fete sans elle`() = runTest {
        val start = InMemoryProgressStore(StoredProgress(points = Level.thresholdOf(2)))
        val diary = InMemoryDiaryRepository((1L..5L).flatMap { dishesOn(TODAY.minusDays(it), count = 3) })

        val fallen =
            AdvanceProgress(start, clock)(ObserveProgress(diary, InMemoryGoals(listOf(GOAL)), start, clock)().first())

        assertEquals(Achievement.LevelReached(level = 3, newStage = null), fallen)
    }

    @Test
    fun `un journal qui a maigri ne refait pas monter`() = runTest {
        // Un plat supprime puis remis : les points ranges sont un plancher.
        val start = InMemoryProgressStore(StoredProgress(points = Level.thresholdOf(4)))
        val diary = InMemoryDiaryRepository((1L..3L).flatMap { dishesOn(TODAY.minusDays(it), count = 3) })

        val fallen =
            AdvanceProgress(start, clock)(ObserveProgress(diary, InMemoryGoals(listOf(GOAL)), start, clock)().first())

        assertNull(fallen)
    }

    @Test
    fun `un releve qui n'apporte rien n'ecrit rien`() = runTest {
        // Ecrire ne relance pas d'avancee.
        val observe = ObserveProgress(
            InMemoryDiaryRepository(dishesOn(TODAY, count = 1)),
            InMemoryGoals(listOf(GOAL)),
            store,
            clock,
        )
        val advance = AdvanceProgress(store, clock)
        advance(observe().first())
        val writes = store.writes

        advance(observe().first())

        assertEquals(writes, store.writes)
    }

    @Test
    fun `un joker gele la veille vide, sans en payer la journee`() = runTest {
        val hier = TODAY.minusDays(1)
        val semaine = (2L..8L).flatMap { dishesOn(TODAY.minusDays(it), count = 1) }

        val progress = observe(semaine)

        assertEquals(7, progress.streaks.logging)
        assertEquals(0, progress.streaks.jokers)
        assertEquals(setOf(hier), progress.streaks.frozen)
        // Sept journees closes paient, le jour gele non.
        assertEquals(7L * (Points.PER_DISH + Points.PER_LOGGED_DAY), progress.points)
    }

    @Test
    fun `une serie cassee fait faner, et l'etape ne recule pas`() = runTest {
        val avant = observe(dishesOn(TODAY.minusDays(10), count = 3))
        val apres = observe(dishesOn(TODAY.minusDays(10), count = 3) + dishesOn(TODAY, count = 1))

        assertEquals(Vitality.WILTED, avant.vitality)
        assertEquals(Vitality.RECOVERING, apres.vitality)
        assertTrue(apres.stage >= avant.stage)
    }

    @Test
    fun `un palier deja pris garde sa date`() = runTest {
        // Un palier pris garde sa date.
        val advance = AdvanceProgress(store, clock)
        val observe = ObserveProgress(
            InMemoryDiaryRepository(dishesOn(TODAY, count = 10)),
            InMemoryGoals(listOf(GOAL)),
            store,
            clock,
        )
        advance(observe().first())

        clock.instant = TODAY.plusDays(3).atTime(12, 0).atZone(ZoneOffset.UTC).toInstant()
        AdvanceProgress(store, clock)(observe().first())

        assertEquals(TODAY, store.stored.unlocked[Badge.DISHES_10])
    }

    // --- Ce que l'ecran de progression montre ------------------------------------

    @Test
    fun `la semaine des series va d il y a six jours a aujourd hui, jours sauves compris`() = runTest {
        // Huit jours notes, un oubli (sauve par le joker gagne au septieme), puis aujourd'hui.
        val notes = (3L..10L).flatMap { dishesOn(TODAY.minusDays(it), count = 1) } +
            dishesOn(TODAY.minusDays(1), count = 1) + dishesOn(TODAY, count = 1)
        val week = observe(notes).streaks.week

        assertEquals((6L downTo 0L).map { TODAY.minusDays(it) }, week.map { it.date })
        assertTrue(week.single { it.date == TODAY.minusDays(2) }.frozen, "le jour oublie, gele")
        assertFalse(week.single { it.date == TODAY.minusDays(2) }.logged)
        assertTrue(week.last().logged)
    }

    @Test
    fun `le prochain joker se compte en jours de serie, et se tait quand la reserve est pleine`() {
        assertEquals(7, Streaks(logging = 0, perfect = 0).daysToNextJoker)
        assertEquals(2, Streaks(logging = 12, perfect = 0, jokers = 1).daysToNextJoker)
        assertNull(Streaks(logging = 30, perfect = 0, jokers = Joker.MAX_HELD).daysToNextJoker)
    }

    @Test
    fun `chaque famille montre son prochain palier et ou l on en est`() = runTest {
        AdvanceProgress(store, clock)(observe(dishesOn(TODAY, count = 12)))
        val progress = observe(dishesOn(TODAY, count = 12))

        assertEquals(Badge.DISHES_50, progress.nextIn(Badge.Family.VOLUME))
        assertEquals(12, progress.towards(Badge.DISHES_50))
        // Borne au seuil : la barre ne deborde pas.
        assertEquals(Badge.DISHES_10.threshold, progress.towards(Badge.DISHES_10))
        assertEquals(1, progress.towards(Badge.STREAK_3))
    }

    @Test
    fun `une famille toute prise n a plus de prochain palier`() = runTest {
        Badge.entries.filter { it.family == Badge.Family.DISCOVERY }.forEach { store.unlock(it, TODAY) }

        assertNull(observe(emptyList()).nextIn(Badge.Family.DISCOVERY))
    }

    private suspend fun observe(dishes: List<Dish>) = ObserveProgress(
        InMemoryDiaryRepository(dishes),
        InMemoryGoals(listOf(GOAL)),
        store,
        clock,
    )().first()

    private fun dishesOn(
        date: LocalDate,
        count: Int,
        kcal: Double = 10.0,
        protein: Double = 1.0,
        source: EntrySource = EntrySource.MANUAL,
    ): List<Dish> = List(count) { index ->
        Dish(
            id = DishId("plat-$date-$index"),
            date = date,
            source = source,
            loggedAt = date.atTime(12, index % 60).toInstant(ZoneOffset.UTC),
            entries = listOf(
                FoodEntry(
                    id = EntryId("ligne-$date-$index"),
                    dishId = DishId("plat-$date-$index"),
                    displayName = "Aliment",
                    quantity = 100.0,
                    unit = "g",
                    grams = 100.0,
                    // Le premier plat porte les macros : compte et justesse se reglent
                    // separement.
                    macros = if (index == 0) {
                        Macros(kcal, protein, 200.0, 40.0, 60.0, 30.0)
                    } else {
                        Macros(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
                    },
                ),
            ),
        )
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 9, 29)

        val GOAL = Goal(
            id = GoalId("objectif"),
            startedAt = TODAY.minusYears(1),
            origin = GoalOrigin.CALCULATED,
            strategy = GoalStrategy.LOSE,
            daily = DailyGoal(kcal = 2000.0, protein = 120.0, carbs = 220.0, sugars = 50.0, fat = 67.0, fiber = 30.0),
        )
    }
}
