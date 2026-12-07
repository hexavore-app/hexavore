package app.hexavore.data.backup

import android.content.Context
import app.hexavore.domain.backup.BackupFile
import app.hexavore.domain.backup.BackupFileId
import app.hexavore.domain.backup.BackupTarget
import app.hexavore.domain.concurrency.DispatcherProvider
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * Des sauvegardes dans le stockage interne. Elles meurent avec l'application : elles
 * servent à la copie de sécurité écrite avant une restauration, pour revenir en arrière.
 */
class InternalBackupTarget(private val directory: File, private val dispatchers: DispatcherProvider) : BackupTarget {
    constructor(context: Context, dispatchers: DispatcherProvider, name: String) :
        this(File(context.filesDir, name), dispatchers)

    override suspend fun list(): List<BackupFile> = withContext(dispatchers.io) {
        directory
            .listFiles { file -> file.isFile && file.name.endsWith(EXTENSION) }
            .orEmpty()
            .map { it.toBackupFile() }
            // Du plus recent au plus ancien : l'ordre que la rotation suppose.
            .sortedByDescending { it.createdAt }
    }

    override suspend fun write(bytes: ByteArray, at: Instant): BackupFile = withContext(dispatchers.io) {
        directory.mkdirs()
        File(directory, fileName(at)).also { it.writeBytes(bytes) }.toBackupFile()
    }

    override suspend fun read(id: BackupFileId): ByteArray? = withContext(dispatchers.io) {
        File(directory, id.value).takeIf { it.isFile }?.readBytes()
    }

    override suspend fun delete(id: BackupFileId) {
        withContext(dispatchers.io) { File(directory, id.value).delete() }
    }

    /** L'identifiant est le nom du fichier. */
    private fun File.toBackupFile() = BackupFile(
        id = BackupFileId(name),
        name = name,
        createdAt = stampOf(name) ?: Instant.ofEpochMilli(lastModified()),
        sizeBytes = length(),
    )
}

/**
 * L'instant écrit dans le nom, pas `lastModified()`, dont la granularité confond deux
 * écritures rapprochées et ferait supprimer la plus récente. `null` pour un fichier nommé
 * autrement : sa date de modification sert alors.
 */
private fun stampOf(name: String): Instant? = runCatching {
    STAMP.parse(name.removePrefix(PREFIX).removeSuffix(EXTENSION), Instant::from)
}.getOrNull()

/**
 * `hexavore-{ISO8601}.json.gz`, les deux-points remplacés par des tirets (interdits sur
 * bien des systèmes). L'ordre du nom reste chronologique.
 */
private fun fileName(at: Instant): String = "$PREFIX${STAMP.format(at)}$EXTENSION"

private val STAMP: DateTimeFormatter = DateTimeFormatter
    .ofPattern("yyyy-MM-dd'T'HH-mm-ss")
    .withZone(java.time.ZoneOffset.UTC)

private const val PREFIX = "hexavore-"
private const val EXTENSION = ".json.gz"
