package app.hexavore.core.designsystem.component

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * La photo d'un plat, décodée à la taille où on la regarde (`inSampleSize`, taille donnée
 * par [BoxWithConstraints]). Rien ne s'affiche si la lecture échoue : la photo est un
 * accessoire.
 *
 * @param path ce que `DishPhotos` a rendu.
 * @param revision change quand le contenu change sous le même chemin (le dépôt n'a qu'un
 *   emplacement). Zéro pour les photos rangées.
 * @see app.hexavore.domain.diary.DishPhotos
 */
@Composable
fun DishPhoto(
    path: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    revision: Int = 0,
    contentScale: ContentScale = ContentScale.Crop,
) {
    BoxWithConstraints(modifier) {
        val target = longestSide(constraints)
        // Cle sur fichier, taille et revision : une vignette recyclee ne montre pas l'image
        // precedente.
        var image by remember(path, target, revision) { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(path, target, revision) {
            image = withContext(Dispatchers.IO) { decodeAtMost(path, target) }
        }

        image?.let {
            Image(
                bitmap = it,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Le plus long côté accordé, en pixels. Une contrainte infinie retombe sur la taille
 * pleine.
 */
private fun longestSide(constraints: Constraints): Int {
    val sides = listOfNotNull(
        constraints.maxWidth.takeIf { constraints.hasBoundedWidth },
        constraints.maxHeight.takeIf { constraints.hasBoundedHeight },
    )
    return sides.maxOrNull()?.takeIf { it > 0 } ?: FULL_SIZE
}

/**
 * Deux passes : mesurer sans décoder, puis décoder en sautant des pixels. `null` sur un
 * fichier absent ou illisible.
 */
private fun decodeAtMost(path: String, maxSide: Int): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)

    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(maxOf(bounds.outWidth, bounds.outHeight), maxSide)
    }
    BitmapFactory.decodeFile(path, options)?.asImageBitmap()
}.getOrNull()

/**
 * La puissance de deux (seules acceptées par `BitmapFactory`) qui garde l'image au moins à
 * [target].
 */
private fun sampleSizeFor(source: Int, target: Int): Int {
    var sample = 1
    while (source / (sample * 2) >= target) sample *= 2
    return sample
}

/** Ce qu'on décode quand la mise en page ne borne rien : le côté long d'une photo gardée. */
private const val FULL_SIZE = 1024
