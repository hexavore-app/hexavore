package app.hexavore.integration.scanner

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream

/**
 * La trame lue, redressée (CameraX ne tourne pas la trame d'analyse) et réduite. `null` si
 * la conversion échoue.
 */
internal fun ImageProxy.capture(): Bitmap? = runCatching {
    val source = toBitmap()
    val reduction = frameScale(source.width, source.height, FRAME_MAX_SIDE)
    val transform = Matrix().apply {
        postScale(reduction, reduction)
        postRotate(imageInfo.rotationDegrees.toFloat())
    }
    Bitmap.createBitmap(source, 0, 0, source.width, source.height, transform, true)
}.getOrNull()

/**
 * Le facteur de réduction pour que le côté long tienne dans [maxSide], jamais supérieur à
 * 1.
 */
internal fun frameScale(width: Int, height: Int, maxSide: Int): Float =
    minOf(1f, maxSide.toFloat() / maxOf(width, height))

/** Le côté long maximal : un témoin, pas une image à examiner. */
private const val FRAME_MAX_SIDE = 720

/** La trame en JPEG, qualité 80, le format du reste du projet. */
internal fun Bitmap.toJpeg(): ByteArray = ByteArrayOutputStream().use { out ->
    compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
    out.toByteArray()
}

private const val JPEG_QUALITY = 80
