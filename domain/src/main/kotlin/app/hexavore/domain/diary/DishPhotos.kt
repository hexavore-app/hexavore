package app.hexavore.domain.diary

import kotlinx.coroutines.flow.Flow

/**
 * Les photos des plats : celle du brouillon en cours et celles des plats notés.
 *
 * Le port parle en chemins et non en octets : le décodeur d'Android lit un fichier à la
 * taille d'affichage. L'image du brouillon attend dans un fichier (elle survit à la mort du
 * processus) jusqu'à ce que [attach] la range. Rien n'est effacé à la suppression d'un
 * plat, qui peut s'annuler : [sweep] ramasse les orphelines au démarrage.
 */
interface DishPhotos {
    /** Les plats qui ont une photo, et où elle se trouve. */
    fun observeKept(): Flow<Map<DishId, PhotoFile>>

    /** La photo d'un plat, ou `null`. */
    suspend fun photoOf(dish: DishId): PhotoFile?

    /** L'image déposée par le brouillon en cours, ou `null`. */
    suspend fun staged(): PhotoFile?

    /** Dépose l'image du brouillon en cours, et remplace celle qui y était. */
    suspend fun stage(jpeg: ByteArray)

    /** Oublie l'image déposée. Sans effet s'il n'y en a pas. */
    suspend fun discardStaged()

    /** Range l'image déposée sous le nom du plat. Sans effet si rien n'est déposé. */
    suspend fun attach(dish: DishId)

    /** Retire la photo d'un plat. */
    suspend fun forget(dish: DishId)

    /** Retire toutes les photos, et l'image déposée avec. */
    suspend fun forgetAll()

    /**
     * Retire les photos dont le plat n'est pas dans [known]. Au démarrage seulement : plus
     * tôt, une suppression annulée ou une restauration perdrait ses images.
     */
    suspend fun sweep(known: Set<DishId>)

    /** Ce que les photos occupent, pour l'écran des réglages. */
    suspend fun weight(): PhotoWeight
}

/** Un chemin de fichier, construit seulement par l'adaptateur ; le domaine ne l'ouvre pas. */
@JvmInline
value class PhotoFile(val path: String)

/** Combien de photos, et combien elles pèsent. */
data class PhotoWeight(val count: Int, val bytes: Long) {
    companion object {
        val NOTHING = PhotoWeight(count = 0, bytes = 0L)
    }
}

/**
 * Garde-t-on les photos ? Oui par défaut : rien ne quitte le téléphone, mais l'utilisateur
 * garde son image.
 */
interface PhotoSettings {
    fun observeKeeping(): Flow<Boolean>

    suspend fun keeping(): Boolean

    suspend fun setKeeping(keep: Boolean)
}

/**
 * Les octets d'une photo, pour la faire sortir de l'application (le signalement d'une
 * proposition). Séparé de [DishPhotos], qui ne lit jamais les fichiers ; l'affichage passe
 * par le chemin.
 */
fun interface PhotoBytes {
    /** @return `null` si le fichier a disparu : le signalement part sans. */
    suspend fun of(photo: PhotoFile): ByteArray?
}
