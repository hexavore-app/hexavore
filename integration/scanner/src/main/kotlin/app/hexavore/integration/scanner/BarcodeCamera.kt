package app.hexavore.integration.scanner

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.hexavore.domain.food.Barcode

/**
 * L'aperçu caméra et son décodage : une surface, pas un port. À la confirmation, la caméra
 * est déliée et la trame lue se fige à sa place ; [onFrame] la rend en JPEG. [onBarcode]
 * n'est appelé qu'une fois ; [resumeKey], un compteur, rouvre la lecture (rescanner le même
 * produit doit marcher).
 */
@Composable
fun BarcodeCamera(
    onBarcode: (Barcode) -> Unit,
    modifier: Modifier = Modifier,
    onFrame: (ByteArray) -> Unit = {},
    torchOn: Boolean = false,
    resumeKey: Int = 0,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    // Sans quoi l'analyseur garderait la premiere lambda.
    val latest by rememberUpdatedState(onBarcode)
    val latestFrame by rememberUpdatedState(onFrame)
    val session = remember(context) { CameraSession(context, { latest(it) }, { latestFrame(it) }) }

    LaunchedEffect(session, resumeKey) { session.resume(lifecycleOwner) }
    LaunchedEffect(session, torchOn) { session.torch(torchOn) }
    DisposableEffect(session) { onDispose { session.release() } }

    Box(modifier) {
        AndroidView(factory = { session.preview }, modifier = Modifier.fillMaxSize())
        // Par-dessus : l'apercu garde sa surface pour la reprise.
        session.frozen?.let { FrozenFrame(it) }
    }
}

@Composable
private fun FrozenFrame(frame: Bitmap) {
    Image(
        bitmap = frame.asImageBitmap(),
        // Decorative : l'issue est annoncee par la surimpression.
        contentDescription = null,
        // Le meme cadrage que `PreviewView`.
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
    )
}
