package app.hexavore.data.diary

import android.content.Context
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.DishPhotos
import app.hexavore.domain.diary.PhotoBytes
import app.hexavore.domain.diary.PhotoFile
import app.hexavore.domain.diary.PhotoWeight
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Les photos des plats, dans un dossier de l'application.
 *
 * `filesDir` et non `cacheDir`, que le système vide quand le stockage manque. Le nom du
 * fichier est l'identifiant du plat : base et disque ne peuvent pas se désaccorder, et une
 * restauration retrouve ses photos. Un identifiant qui n'est pas un nom de fichier
 * (sauvegarde réparée à la main) n'a pas de photo : on n'écrit jamais hors du dossier.
 *
 * @see app.hexavore.domain.diary.DishPhotos
 */
@Singleton
// Deux ports sur le meme dossier, comme l'adaptateur porte une seule regle de chemin.
@Suppress("TooManyFunctions")
class DishPhotoFiles @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
) : DishPhotos,
    PhotoBytes {
    private val folder: File by lazy { File(context.filesDir, DIRECTORY) }

    // La carte est tenue en memoire : un systeme de fichiers ne notifie pas.
    private val kept = MutableStateFlow(emptyMap<DishId, PhotoFile>())

    /** Le dossier n'est lu qu'au premier abonnement, pas au démarrage. */
    override fun observeKept(): Flow<Map<DishId, PhotoFile>> =
        kept.onSubscription { withContext(dispatchers.io) { kept.value = folder.keptPhotos() } }

    override suspend fun photoOf(dish: DishId): PhotoFile? = withContext(dispatchers.io) {
        folder.photoOf(dish)?.takeIf { it.exists() }?.let { PhotoFile(it.path) }
    }

    override suspend fun staged(): PhotoFile? = withContext(dispatchers.io) {
        folder.draft().takeIf { it.exists() }?.let { PhotoFile(it.path) }
    }

    override suspend fun of(photo: PhotoFile): ByteArray? = withContext(dispatchers.io) {
        // Le chemin vient de ce port. Une lecture qui echoue rend null.
        runCatching { File(photo.path).takeIf { it.exists() }?.readBytes() }.getOrNull()
    }

    override suspend fun stage(jpeg: ByteArray) {
        withContext(dispatchers.io) {
            folder.mkdirs()
            folder.draft().writeBytes(jpeg)
        }
    }

    override suspend fun discardStaged() {
        withContext(dispatchers.io) { folder.draft().delete() }
    }

    /**
     * Le rangement est un renommage (même volume, atomique), la recopie un repli. Sans
     * dépôt, rien ne se passe.
     */
    override suspend fun attach(dish: DishId) {
        withContext(dispatchers.io) {
            val staged = folder.draft().takeIf { it.exists() } ?: return@withContext
            val destination = folder.photoOf(dish) ?: return@withContext

            destination.delete()
            if (!staged.renameTo(destination)) {
                staged.copyTo(destination, overwrite = true)
                staged.delete()
            }
            kept.value = folder.keptPhotos()
        }
    }

    override suspend fun forget(dish: DishId) {
        withContext(dispatchers.io) {
            folder.photoOf(dish)?.delete()
            kept.value = folder.keptPhotos()
        }
    }

    override suspend fun forgetAll() {
        withContext(dispatchers.io) {
            folder.listFiles()?.forEach { it.delete() }
            kept.value = folder.keptPhotos()
        }
    }

    override suspend fun sweep(known: Set<DishId>) {
        withContext(dispatchers.io) {
            val names = known.mapTo(mutableSetOf()) { it.value + EXTENSION }
            // Le brouillon n'est pas orphelin : il attend son plat.
            folder.photoFiles().filterNot { it.name in names }.forEach { it.delete() }
            kept.value = folder.keptPhotos()
        }
    }

    override suspend fun weight(): PhotoWeight = withContext(dispatchers.io) {
        val photos = folder.photoFiles()
        PhotoWeight(count = photos.size, bytes = photos.sumOf { it.length() })
    }
}

/** L'emplacement unique où un brouillon dépose son image, en attendant un identifiant. */
private fun File.draft(): File = File(this, DRAFT)

/**
 * Le fichier d'un plat, ou `null` si l'identifiant n'est pas un nom de fichier : la garde
 * contre un `..`.
 */
private fun File.photoOf(dish: DishId): File? =
    if (SAFE_NAME.matches(dish.value)) File(this, dish.value + EXTENSION) else null

/** Les photos rangées, le dépôt du brouillon exclu. */
private fun File.photoFiles(): List<File> =
    listFiles().orEmpty().filter { it.name != DRAFT && it.name.endsWith(EXTENSION) }

/** Ce que le dossier contient, relu après chaque écriture. */
private fun File.keptPhotos(): Map<DishId, PhotoFile> =
    photoFiles().associate { DishId(it.name.removeSuffix(EXTENSION)) to PhotoFile(it.path) }

private const val DIRECTORY = "plats"
private const val DRAFT = "brouillon.jpg"
private const val EXTENSION = ".jpg"

/** Ce qu'un identifiant doit valoir pour devenir un nom de fichier. */
private val SAFE_NAME = Regex("[A-Za-z0-9_-]{1,64}")
