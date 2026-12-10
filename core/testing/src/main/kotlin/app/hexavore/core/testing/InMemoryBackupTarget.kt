package app.hexavore.core.testing

import app.hexavore.domain.backup.BackupFile
import app.hexavore.domain.backup.BackupFileId
import app.hexavore.domain.backup.BackupTarget
import java.time.Instant

/**
 * Des sauvegardes empilées en mémoire, rendues du plus récent au plus ancien comme l'exige
 * le port : sinon une rotation fautive passerait.
 */
class InMemoryBackupTarget(var failing: Boolean = false) : BackupTarget {
    private val files = mutableMapOf<String, Pair<BackupFile, ByteArray>>()

    /** Ce que la cible contient, pour qu'un test l'affirme. */
    val names: List<String> get() = files.values.map { it.first.name }

    override suspend fun list() = files.values.map { it.first }.sortedByDescending { it.createdAt }

    override suspend fun write(bytes: ByteArray, at: Instant): BackupFile {
        check(!failing) { "cette cible refuse d'ecrire" }

        val file = BackupFile(
            id = BackupFileId(at.toString()),
            name = "hexavore-$at.json.gz",
            createdAt = at,
            sizeBytes = bytes.size.toLong(),
        )
        files[file.id.value] = file to bytes
        return file
    }

    override suspend fun read(id: BackupFileId): ByteArray? = files[id.value]?.second

    override suspend fun delete(id: BackupFileId) {
        files.remove(id.value)
    }
}
