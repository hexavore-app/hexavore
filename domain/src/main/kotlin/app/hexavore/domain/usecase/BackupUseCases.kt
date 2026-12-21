package app.hexavore.domain.usecase

import app.hexavore.domain.backup.BACKUP_ROTATION
import app.hexavore.domain.backup.BackupFile
import app.hexavore.domain.backup.BackupTarget
import app.hexavore.domain.backup.Snapshot
import app.hexavore.domain.backup.SnapshotArchive
import app.hexavore.domain.backup.SnapshotCodec
import app.hexavore.domain.backup.SnapshotRead
import app.hexavore.domain.backup.SnapshotStore
import app.hexavore.domain.backup.StoredPreferences
import app.hexavore.domain.diary.DishPhotos
import app.hexavore.domain.time.Clock
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate

/**
 * Tout ce que l'utilisateur a écrit, en octets : capturé puis encodé, donc figé à l'instant
 * de la capture. Sert [CreateBackup] et l'export par fichier.
 */
class ExportBackup(private val store: SnapshotStore, private val codec: SnapshotCodec) {
    suspend operator fun invoke(): ByteArray = codec.encode(store.capture())
}

/**
 * Écrit un instantané dans une cible et n'y garde que les plus récents. La rotation est
 * ici : la copie de sécurité d'avant restauration n'en garde qu'une.
 */
class CreateBackup(private val export: ExportBackup, private val clock: Clock) {
    /**
     * @param keep le nombre de fichiers gardés, le plus ancien partant d'abord.
     * @return le fichier écrit, ou l'échec (cible pleine, absente, refusée).
     */
    suspend operator fun invoke(target: BackupTarget, keep: Int = BACKUP_ROTATION): Result<BackupFile> = runCatching {
        val written = target.write(export(), clock.now())
        // La rotation apres l'ecriture : supprimer d'abord puis echouer perdrait une copie
        // saine.
        target.list().drop(keep).forEach { target.delete(it.id) }
        written
    }
}

/**
 * L'archive complète (journal et photos) écrite en flux dans le document choisi. La capture
 * précède l'ouverture du document ; les photos sont lues à l'écriture (une image arrivée
 * entre-temps ressortira orpheline et sera balayée).
 */
class ExportArchive(private val store: SnapshotStore, private val archive: SnapshotArchive) {
    suspend operator fun invoke(): PendingExport = PendingExport(store.capture(), archive)
}

/** Ce qui partira, figé, en attendant un document où l'écrire. */
class PendingExport internal constructor(private val snapshot: Snapshot, private val archive: SnapshotArchive) {
    /** @return les octets écrits, pour que l'écran puisse le dire. */
    suspend fun writeTo(sink: OutputStream): Long = archive.write(snapshot, sink)
}

/**
 * Remplace tout le contenu par celui d'une archive. Une copie de sécurité du journal est
 * écrite d'abord, mais après la lecture de l'archive : un import refusé ne la perd pas.
 * Elle ne porte pas les photos, qui restent sur le disque jusqu'au balayage. Les points
 * repartent du journal lu, pas du plancher du fichier ([withJournalFloor]).
 */
class RestoreArchive(
    private val store: SnapshotStore,
    private val archive: SnapshotArchive,
    private val createBackup: CreateBackup,
    private val safety: BackupTarget,
    private val clock: Clock,
) {
    suspend operator fun invoke(source: InputStream): RestoreOutcome =
        when (val read = runCatching { archive.read(source) }.getOrDefault(SnapshotRead.Unreadable)) {
            is SnapshotRead.Readable -> replace(read)
            is SnapshotRead.TooRecent -> RestoreOutcome.TooRecent(read.formatVersion)
            SnapshotRead.Unreadable -> RestoreOutcome.Unreadable
        }

    private suspend fun replace(read: SnapshotRead.Readable): RestoreOutcome = runCatching {
        createBackup(safety, keep = 1)
        store.replace(read.snapshot.withJournalFloor(clock.today()))
        RestoreOutcome.Restored(read.snapshot.entryCount)
    }.getOrElse { RestoreOutcome.Failed }
}

/**
 * Le plancher de points repart du journal lu, à [today]. Celui du fichier peut venir d'un
 * autre historique (plats supprimés, formule d'une autre version) et figer les points sur un
 * nombre que le journal ne justifie pas. Paliers et leur état restent : sans eux, leurs
 * célébrations reviendraient.
 */
private fun Snapshot.withJournalFloor(today: LocalDate): Snapshot {
    val journal = dishes.inJournal(today)
    val claimed = progress.unlocked.keys - progress.unclaimed
    val points = journalPoints(journal, perfectDays(journal, goals, today), claimed, today)
    return copy(progress = progress.copy(points = points))
}

/**
 * Revient à l'état d'avant la dernière restauration. L'état quitté devient la nouvelle
 * copie de sécurité : un retour par erreur ne perd rien. Rend le journal, pas les photos.
 */
class UndoRestore(
    private val store: SnapshotStore,
    private val codec: SnapshotCodec,
    private val createBackup: CreateBackup,
    private val safety: BackupTarget,
) {
    /** Quand la copie a été prise, ou `null` s'il n'y en a pas — et rien à proposer. */
    suspend fun available(): Instant? = runCatching { safety.list().firstOrNull()?.createdAt }.getOrNull()

    suspend operator fun invoke(): RestoreOutcome =
        when (val read = runCatching { latest() }.getOrDefault(SnapshotRead.Unreadable)) {
            is SnapshotRead.Readable -> replace(read)
            is SnapshotRead.TooRecent -> RestoreOutcome.TooRecent(read.formatVersion)
            SnapshotRead.Unreadable -> RestoreOutcome.Unreadable
        }

    private suspend fun latest(): SnapshotRead =
        safety.list().firstOrNull()?.let { safety.read(it.id) }?.let { codec.decode(it) } ?: SnapshotRead.Unreadable

    private suspend fun replace(read: SnapshotRead.Readable): RestoreOutcome = runCatching {
        createBackup(safety, keep = 1).getOrThrow()
        store.replace(read.snapshot)
        RestoreOutcome.Restored(read.snapshot.entryCount)
    }.getOrElse { RestoreOutcome.Failed }
}

/** Ce qu'une restauration a donné. */
sealed interface RestoreOutcome {
    data class Restored(val entryCount: Int) : RestoreOutcome

    /** Le fichier vient d'une version plus récente. Rien n'a été touché. */
    data class TooRecent(val formatVersion: Int) : RestoreOutcome

    /** Ni du JSON, ni du gzip, ni la bonne forme. Rien n'a été touché. */
    data object Unreadable : RestoreOutcome

    /** L'écriture a échoué. La copie de sécurité, elle, est là. */
    data object Failed : RestoreOutcome
}

/**
 * Tout effacer : journal, profil, objectifs, clés, comptes, photos, et la copie de
 * sécurité.
 *
 * Les préférences sont effacées par celui qui les range
 * ([StoredPreferences][app.hexavore.domain.backup.StoredPreferences]). Le journal part
 * d'abord : un échec ensuite laisse des réglages sans journal, que l'application sait
 * afficher. Les sauvegardes rangées ailleurs par l'utilisateur ne sont pas touchées. Le
 * réglage des photos reste, comme le thème.
 */
class EraseEverything(
    private val store: SnapshotStore,
    private val preferences: StoredPreferences,
    private val photos: DishPhotos,
    private val safety: BackupTarget,
) {
    suspend operator fun invoke() {
        store.erase()
        photos.forgetAll()
        preferences.erase()
        safety.list().forEach { safety.delete(it.id) }
    }
}
