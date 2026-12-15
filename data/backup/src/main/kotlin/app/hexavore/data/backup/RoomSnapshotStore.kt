package app.hexavore.data.backup

import androidx.room.withTransaction
import app.hexavore.core.database.HexavoreDatabase
import app.hexavore.core.database.dao.BackupReadDao
import app.hexavore.core.database.dao.BackupWriteDao
import app.hexavore.core.database.entity.ProgressEntity
import app.hexavore.core.database.entity.UnlockedBadgeEntity
import app.hexavore.core.database.eraseUserData
import app.hexavore.data.diary.toComponents
import app.hexavore.data.diary.toDomain
import app.hexavore.data.diary.toEntity
import app.hexavore.data.food.toDomain
import app.hexavore.data.food.toEntity
import app.hexavore.data.profile.toDomain
import app.hexavore.data.profile.toEntity
import app.hexavore.domain.backup.Snapshot
import app.hexavore.domain.backup.SnapshotStore
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.goal.AdjustmentSettings
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.StoredProgress
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tout ce que l'utilisateur a écrit, lu et remplacé d'un bloc, avec les mappeurs des
 * modules qui les portent (deux traductions divergeraient). L'état de l'adaptation vient
 * des préférences, pas de la base.
 */
@Singleton
@Suppress("LongParameterList")
class RoomSnapshotStore @Inject constructor(
    private val database: HexavoreDatabase,
    private val reads: BackupReadDao,
    private val writes: BackupWriteDao,
    private val adjustment: AdjustmentSettings,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
) : SnapshotStore {
    override suspend fun capture(): Snapshot = withContext(dispatchers.io) {
        // Une ligne unique, lue une fois.
        val progress = reads.progress()

        Snapshot(
            exportedAt = clock.now(),
            // Pour la lecture humaine : SNAPSHOT_FORMAT_VERSION decide de la relecture.
            appVersion = BuildConfig.VERSION_LABEL,
            profile = reads.profile()?.toDomain(),
            goals = reads.goals().map { it.toDomain() },
            weights = reads.weights().map { it.toDomain() },
            dishes = reads.dishes().map { it.toDomain() },
            // Sans rayon ni titre court : ils se relisent dans la base de reference.
            foods = reads.foods().map { it.toDomain() },
            favorites = reads.favorites().map { it.toDomain() },
            adjustment = adjustment.observe().first(),
            // Ce que la progression a fige ; le reste se recalcule.
            progress = StoredProgress(
                points = progress?.points ?: 0,
                bestStreak = progress?.bestStreak ?: 0,
                bestPerfectStreak = progress?.bestPerfectStreak ?: 0,
                unlocked = reads.badges().mapNotNull { row ->
                    val badge = Badge.entries.firstOrNull { it.name == row.badge } ?: return@mapNotNull null
                    runCatching { badge to LocalDate.parse(row.unlockedOn) }.getOrNull()
                }.toMap(),
                unclaimed = reads.badges().filterNot { it.claimed }
                    .mapNotNull { row -> Badge.entries.firstOrNull { it.name == row.badge } }
                    .toSet(),
            ),
        )
    }

    /**
     * Tout vider puis tout écrire, en une transaction.
     *
     * Les insertions suivent les clés étrangères : aliments, favoris, **puis** plats
     * (`dish.favorite_id` cite un favori), puis lignes. Dans l'autre ordre, toute
     * sauvegarde utilisant les favoris échouait à la restauration.
     */
    override suspend fun replace(snapshot: Snapshot) = withContext(dispatchers.io) {
        val now = clock.now().toEpochMilli()

        database.withTransaction {
            database.eraseUserData()
            snapshot.profile?.let { writes.insertProfile(it.toEntity(now)) }
            writes.insertGoals(snapshot.goals.map { it.toEntity(now) })
            // L'identifiant d'une pesee derive de sa date, stable d'une restauration a
            // l'autre.
            writes.insertWeights(snapshot.weights.map { it.toEntity(id = "poids-${it.date}", now = now) })
            // Les aliments d'abord : lignes et composants les citent.
            writes.insertFoods(snapshot.foods.map { it.toEntity(now) })
            // Les favoris avant les plats, qui les citent.
            writes.insertFavorites(snapshot.favorites.map { it.toEntity(now) })
            writes.insertComponents(snapshot.favorites.flatMap { it.toComponents() })
            writes.insertDishes(snapshot.dishes.map { it.toEntity(now) })
            writes.insertEntries(snapshot.dishes.flatMap { dish -> dish.entries.map { it.toEntity(now) } })
            // La progression en dernier ; elle ne cite rien.
            snapshot.progress.takeIf { it != StoredProgress() }?.let { stored ->
                writes.insertProgress(
                    ProgressEntity(
                        points = stored.points,
                        bestStreak = stored.bestStreak,
                        bestPerfectStreak = stored.bestPerfectStreak,
                    ),
                )
                writes.insertBadges(
                    stored.unlocked.map { (badge, on) ->
                        UnlockedBadgeEntity(
                            badge = badge.name,
                            unlockedOn = on.toString(),
                            claimed = badge !in stored.unclaimed,
                        )
                    },
                )
            }
        }

        // L'adaptation vit dans les preferences, donc hors de la transaction, et apres
        // elle : un echec ne doit pas la poser sur un journal inchange.
        adjustment.restore(snapshot.adjustment)
    }

    override suspend fun erase() = withContext(dispatchers.io) {
        database.withTransaction { database.eraseUserData() }
    }
}
