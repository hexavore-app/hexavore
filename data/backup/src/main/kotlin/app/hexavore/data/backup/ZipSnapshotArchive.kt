package app.hexavore.data.backup

import app.hexavore.domain.backup.Snapshot
import app.hexavore.domain.backup.SnapshotArchive
import app.hexavore.domain.backup.SnapshotCodec
import app.hexavore.domain.backup.SnapshotRead
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.DishPhotos
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FilterOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * L'archive : un zip dont la première entrée est le journal ([JsonSnapshotCodec],
 * `hexavore.json.gz`), puis les photos. Le journal d'abord, pour refuser un fichier trop
 * récent avant d'écrire une image. Un ancien export, gzip nu, se reconnaît à ses deux
 * premiers octets.
 */
@Singleton
class ZipSnapshotArchive @Inject constructor(
    private val codec: SnapshotCodec,
    private val photos: DishPhotos,
    private val dispatchers: DispatcherProvider,
) : SnapshotArchive {
    override suspend fun write(snapshot: Snapshot, sink: OutputStream): Long {
        val journal = codec.encode(snapshot)
        val kept = photos.observeKept().first()

        return withContext(dispatchers.io) {
            val counted = CountingOutputStream(sink)
            ZipOutputStream(counted).use { zip ->
                zip.putNextEntry(ZipEntry(JOURNAL))
                zip.write(journal)
                zip.closeEntry()

                // Recopiees par un tampon, jamais tout en memoire.
                kept.forEach { (dish, photo) ->
                    val file = File(photo.path)
                    if (!file.exists()) return@forEach
                    zip.putNextEntry(ZipEntry(PHOTOS + dish.value + EXTENSION))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            counted.written
        }
    }

    override suspend fun read(source: InputStream): SnapshotRead = withContext(dispatchers.io) {
        val buffered = BufferedInputStream(source)
        if (!buffered.looksLikeZip()) return@withContext codec.decode(buffered.readBytes())

        var journal: SnapshotRead = SnapshotRead.Unreadable
        ZipInputStream(buffered).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                // Le journal refuse : rien n'est ecrit.
                if (entry.name == JOURNAL) {
                    journal = codec.decode(zip.readBytes())
                    if (journal !is SnapshotRead.Readable) return@use
                } else {
                    entry.dishId()?.let { dish -> keep(dish, zip.readBytes()) }
                }
                entry = zip.nextEntry
            }
        }
        journal
    }

    /**
     * Range une photo par les gestes de l'application (déposer puis attacher), qui valident
     * l'identifiant.
     */
    private suspend fun keep(dish: DishId, jpeg: ByteArray) {
        photos.stage(jpeg)
        photos.attach(dish)
    }
}

/**
 * Le plat d'une entrée de photo, ou `null` pour tout le reste (dossier, ajout, chemin qui
 * remonte) : l'entrée est laissée.
 */
private fun ZipEntry.dishId(): DishId? = name
    .takeIf { !isDirectory && it.startsWith(PHOTOS) && it.endsWith(EXTENSION) }
    ?.removePrefix(PHOTOS)
    ?.removeSuffix(EXTENSION)
    ?.takeIf { SAFE_NAME.matches(it) }
    ?.let(::DishId)

/** `PK` pour un zip, `1f 8b` pour un gzip ; le flux est remis au début. */
private fun BufferedInputStream.looksLikeZip(): Boolean {
    mark(SIGNATURE.size)
    val head = ByteArray(SIGNATURE.size)
    var filled = 0
    // Une lecture peut rendre moins que demande, et `readNBytes` n'existe qu'a partir
    // d'Android 13.
    while (filled < head.size) {
        val read = read(head, filled, head.size - filled)
        if (read < 0) break
        filled += read
    }
    reset()
    return filled == SIGNATURE.size && head.contentEquals(SIGNATURE)
}

/** Compte les octets écrits, pour annoncer la taille de l'export. */
private class CountingOutputStream(sink: OutputStream) : FilterOutputStream(sink) {
    var written: Long = 0L
        private set

    override fun write(b: Int) {
        out.write(b)
        written++
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        out.write(b, off, len)
        written += len
    }
}

/** Le journal, sous le nom qu'il porte quand il voyage seul. */
private const val JOURNAL = "hexavore.json.gz"

private const val PHOTOS = "photos/"
private const val EXTENSION = ".jpg"

/** La signature d'un zip : « PK », et les deux octets d'un en-tête de fichier local. */
private val SIGNATURE = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

/** Ce qu'un identifiant doit valoir pour être accepté d'une archive. */
private val SAFE_NAME = Regex("[A-Za-z0-9_-]{1,64}")
