package app.hexavore.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Duration
import java.time.Instant

/**
 * Où atterrit une photo prise : le cache de l'application, jamais la galerie. Un seul nom
 * réutilisé, puisqu'une seule prise peut être en vol.
 */
fun newPhotoFile(context: Context): File = File(photoCache(context), PHOTO_FILE)

/**
 * Une adresse `FileProvider` (un `file://` lève `FileUriExposedException`), d'autorité
 * dérivée de l'`applicationId`.
 */
fun photoUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, context.packageName + FILE_PROVIDER_SUFFIX, file)

/**
 * Balaie ce qu'un processus tué a laissé dans le cache, **sauf une prise en cours** (moins
 * de [CAPTURE_GRACE]) : le lancement qui suit la prise de vue effaçait la photo avant qu'on
 * la lise.
 *
 * @param now l'instant du lancement, lu par l'appelant sur l'horloge du domaine.
 */
fun sweepCapturePhotos(context: Context, now: Instant) {
    runCatching {
        photoCache(context).listFiles()
            ?.filter { abandonedCapture(Instant.ofEpochMilli(it.lastModified()), now) }
            ?.forEach { it.delete() }
    }
}

/** Une prise est abandonnée quand plus personne ne peut l'attendre : au-delà de [CAPTURE_GRACE]. */
internal fun abandonedCapture(writtenAt: Instant, now: Instant): Boolean =
    Duration.between(writtenAt, now) > CAPTURE_GRACE

/**
 * Large exprès : un résidu épargné ne coûte rien, une photo effacée est un repas à
 * reprendre.
 */
internal val CAPTURE_GRACE: Duration = Duration.ofHours(1)

private fun photoCache(context: Context): File = File(context.cacheDir, PHOTO_DIRECTORY).apply { mkdirs() }

/**
 * Le JPEG réduit, ou `null` si l'image est illisible. Mesurer, décoder en sautant des
 * pixels ([sampleSizeFor]), puis réduire et compresser. L'orientation EXIF est appliquée.
 */
fun reduceToJpeg(context: Context, uri: Uri): ByteArray? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight)
    }
    val decoded = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, options)
    } ?: return null

    val rotated = decoded.uprightened(context, uri)
    val (width, height) = scaledSizeFor(rotated.width, rotated.height)
    val scaled = Bitmap.createScaledBitmap(rotated, width, height, true)

    ByteArrayOutputStream().use { out ->
        scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        out.toByteArray()
    }
}.getOrNull()

/** L'image remise d'aplomb, d'après ce que l'étiquette EXIF déclare. */
private fun Bitmap.uprightened(context: Context, uri: Uri): Bitmap {
    val orientation = context.contentResolver.openInputStream(uri)?.use {
        ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } ?: ExifInterface.ORIENTATION_NORMAL

    val degrees = rotationFor(orientation)
    if (degrees == 0f) return this

    val matrix = android.graphics.Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

/**
 * Les trois rotations d'EXIF qui existent en pratique (pas les miroirs).
 * `android.media.ExifInterface` suffit depuis l'API 24.
 */
fun rotationFor(orientation: Int): Float = when (orientation) {
    ExifInterface.ORIENTATION_ROTATE_90 -> DEGREES_90
    ExifInterface.ORIENTATION_ROTATE_180 -> DEGREES_180
    ExifInterface.ORIENTATION_ROTATE_270 -> DEGREES_270
    else -> 0f
}

private const val DEGREES_90 = 90f
private const val DEGREES_180 = 180f
private const val DEGREES_270 = 270f
private const val PHOTO_DIRECTORY = "capture"
private const val PHOTO_FILE = "repas.jpg"
private const val FILE_PROVIDER_SUFFIX = ".capture"
