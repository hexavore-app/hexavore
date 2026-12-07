package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.DishPhotos
import app.hexavore.domain.diary.PhotoFile
import app.hexavore.domain.diary.PhotoSettings
import app.hexavore.domain.diary.PhotoWeight
import kotlinx.coroutines.flow.Flow

/**
 * Dépose l'image d'une analyse ou d'un scan, si l'utilisateur garde ses photos ; sinon vide
 * le dépôt. Seul endroit qui consulte le réglage.
 */
class StageDishPhoto(private val photos: DishPhotos, private val settings: PhotoSettings) {
    /**
     * @param jpeg `null` quand le repas a été décrit : le dépôt est vidé, il n'a qu'un
     *   emplacement.
     */
    suspend operator fun invoke(jpeg: ByteArray?) {
        if (jpeg != null && settings.keeping()) photos.stage(jpeg) else photos.discardStaged()
    }
}

/**
 * L'image que l'écran de validation montre : celle du dépôt pour une proposition ou un
 * scan, celle du plat rouvert sinon. Les autres origines vident le dépôt, qu'une analyse
 * abandonnée aurait laissé plein.
 */
class OpenDraftPhoto(private val photos: DishPhotos) {
    suspend operator fun invoke(origin: DraftOrigin): PhotoFile? {
        if (origin == DraftOrigin.Proposed || origin is DraftOrigin.Scanned) return photos.staged()

        photos.discardStaged()
        return (origin as? DraftOrigin.Dish)?.let { photos.photoOf(it.id) }
    }
}

/**
 * L'image d'un brouillon rendu après la mort du processus, si le dépôt ou le plat la
 * portent encore. Ne passe pas par [OpenDraftPhoto], qui viderait le dépôt.
 */
class KeptDraftPhoto(private val photos: DishPhotos) {
    suspend operator fun invoke(kept: PhotoFile, dish: DishId?): PhotoFile? =
        listOfNotNull(photos.staged(), dish?.let { photos.photoOf(it) }).firstOrNull { it == kept }
}

/**
 * Dépose l'image que l'utilisateur vient de **choisir** pour ce plat, sans consulter le
 * réglage : il dit « n'en garde pas automatiquement », pas « refuse celles que je te
 * donne ». Va au dépôt ; [AttachDishPhoto] la range à l'enregistrement.
 *
 * @return où lire l'image déposée, ou `null` si le dépôt a échoué.
 */
class ChooseDishPhoto(private val photos: DishPhotos) {
    suspend operator fun invoke(jpeg: ByteArray): PhotoFile? {
        photos.stage(jpeg)
        return photos.staged()
    }
}

/**
 * Range l'image du brouillon avec le plat qui vient d'être enregistré.
 *
 * @param keep faux si l'image a été retirée à l'écran : la photo du plat part. Vrai garde
 *   celle qui était là ou range la nouvelle (le rangement écrase).
 */
class AttachDishPhoto(private val photos: DishPhotos) {
    suspend operator fun invoke(dish: DishId, keep: Boolean) {
        if (keep) {
            photos.attach(dish)
        } else {
            photos.discardStaged()
            photos.forget(dish)
        }
    }
}

/** Les plats qui ont une photo, pour l'accueil. */
class ObserveDishPhotos(private val photos: DishPhotos) {
    operator fun invoke(): Flow<Map<DishId, PhotoFile>> = photos.observeKept()
}

/**
 * Retire les photos dont le plat n'existe plus, au démarrage seulement (après l'annulation
 * possible d'une suppression ou d'une restauration). L'échec est avalé : c'est du ménage.
 */
class SweepDishPhotos(private val photos: DishPhotos, private val diary: DiaryRepository) {
    suspend operator fun invoke() {
        runCatching { photos.sweep(diary.dishIds()) }
    }
}

/** Ce que les photos occupent, pour l'écran qui propose de les effacer. */
class WeighDishPhotos(private val photos: DishPhotos) {
    suspend operator fun invoke(): PhotoWeight = runCatching { photos.weight() }.getOrDefault(PhotoWeight.NOTHING)
}

/**
 * Efface toutes les photos. Distinct d'éteindre le réglage, qui arrête seulement d'en
 * garder.
 */
class PurgeDishPhotos(private val photos: DishPhotos) {
    suspend operator fun invoke() = photos.forgetAll()
}

/** Le réglage, tel que l'écran des photos le montre et le change. */
class ObservePhotoKeeping(private val settings: PhotoSettings) {
    operator fun invoke(): Flow<Boolean> = settings.observeKeeping()
}

/** Garder les photos, ou ne plus en garder. Celles qui sont là ne bougent pas. */
class ChoosePhotoKeeping(private val settings: PhotoSettings, private val photos: DishPhotos) {
    suspend operator fun invoke(keep: Boolean) {
        settings.setKeeping(keep)
        // Eteindre vide le depot.
        if (!keep) photos.discardStaged()
    }
}
