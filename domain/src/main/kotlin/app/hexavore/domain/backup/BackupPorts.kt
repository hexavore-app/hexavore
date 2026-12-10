package app.hexavore.domain.backup

import java.io.InputStream
import java.io.OutputStream
import java.time.Instant

/**
 * L'état complet de l'application, et son remplacement. Toujours un remplacement, jamais
 * une fusion : fusionner corromprait en silence.
 */
interface SnapshotStore {
    /** Tout ce que l'utilisateur a écrit, maintenant. */
    suspend fun capture(): Snapshot

    /** Vide tout puis écrit [snapshot], **en une transaction**. */
    suspend fun replace(snapshot: Snapshot)

    /** Vide tout. Ne touche pas aux secrets, rangés ailleurs. */
    suspend fun erase()
}

/**
 * Le passage entre un [Snapshot] et des octets (JSON compressé). Le domaine garde la
 * règle : version, migrations, refus d'un fichier trop récent.
 */
interface SnapshotCodec {
    suspend fun encode(snapshot: Snapshot): ByteArray

    /** Ne lance pas : un fichier illisible est un résultat, pas un accident. */
    suspend fun decode(bytes: ByteArray): SnapshotRead
}

/**
 * L'archive exportée : le journal **et** les photos, en flux pour ne pas tenir des
 * centaines de mégaoctets en mémoire. Le journal vient en premier, pour refuser un fichier
 * trop récent avant de toucher aux photos.
 */
interface SnapshotArchive {
    /** @return le nombre d'octets écrits, pour que l'écran puisse le dire. */
    suspend fun write(snapshot: Snapshot, sink: OutputStream): Long

    /**
     * Lit le journal d'une archive **et range ses photos au passage**. Si le remplacement
     * échoue ensuite, le balayage du démarrage les emporte. Accepte aussi un ancien fichier
     * de journal seul.
     */
    suspend fun read(source: InputStream): SnapshotRead
}

/** Ce qu'on a réussi à lire d'un fichier. */
sealed interface SnapshotRead {
    data class Readable(val snapshot: Snapshot) : SnapshotRead

    /** Le fichier vient d'une version plus récente : refusé, jamais importé à moitié. */
    data class TooRecent(val formatVersion: Int) : SnapshotRead

    /** Ni du JSON, ni du gzip, ni la bonne forme. */
    data object Unreadable : SnapshotRead
}

/**
 * Un endroit où des sauvegardes s'empilent et tournent (stockage interne). L'export par le
 * sélecteur de documents n'en est pas un : rien à lister.
 */
interface BackupTarget {
    /** Les fichiers présents, du plus récent au plus ancien. */
    suspend fun list(): List<BackupFile>

    suspend fun write(bytes: ByteArray, at: Instant): BackupFile

    /** `null` si le fichier a disparu entre la liste et la lecture. */
    suspend fun read(id: BackupFileId): ByteArray?

    suspend fun delete(id: BackupFileId)
}

@JvmInline
value class BackupFileId(val value: String)

/** Un fichier de sauvegarde : date et taille suffisent à le reconnaître. */
data class BackupFile(val id: BackupFileId, val name: String, val createdAt: Instant, val sizeBytes: Long)

/**
 * Cinq sauvegardes : une seule serait écrasée par une copie corrompue, vingt ne se
 * choisissent plus.
 */
const val BACKUP_ROTATION = 5
