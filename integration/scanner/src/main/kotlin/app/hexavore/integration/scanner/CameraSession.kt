package app.hexavore.integration.scanner

import android.content.Context
import android.graphics.Bitmap
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import app.hexavore.domain.food.Barcode
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executors

/**
 * La caméra du scan. Une règle : elle tourne tant que rien n'est figé. Le `Bitmap` vit ici,
 * hors de `ScanViewModel`, qui reste testable sur la JVM.
 */
internal class CameraSession(
    private val context: Context,
    private val onBarcode: (Barcode) -> Unit,
    private val onFrame: (ByteArray) -> Unit,
) {
    /** La vue d'aperçu, gardée d'un scan à l'autre : la recréer retarderait la reprise. */
    val preview = PreviewView(context)

    /** La trame figée, ou `null` : la caméra est déliée exactement quand elle ne l'est pas. */
    var frozen: Bitmap? by mutableStateOf(null)
        private set

    // Un seul fil d'analyse, le seul qui touche l'anti-rebond.
    private val steady = SteadyBarcode()
    private val analysisThread = Executors.newSingleThreadExecutor()
    private val mainThread = ContextCompat.getMainExecutor(context)

    // Delier la camera et ecrire l'etat se font sur le fil principal.
    private val decoder = BarcodeAnalyzer(steady) { code, frame -> mainThread.execute { settle(code, frame) } }

    private val previewCase = Preview.Builder().build().apply { surfaceProvider = preview.surfaceProvider }

    private val analysisCase = ImageAnalysis
        .Builder()
        // Le scan lit le present.
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .build()
        .apply { setAnalyzer(analysisThread, decoder) }

    private var provider: ProcessCameraProvider? = null
    private var bound: Camera? = null
    private var torchOn = false
    private var released = false

    /**
     * Rouvre la lecture, aussi à la première composition. L'oubli de l'anti-rebond passe
     * par le fil d'analyse, avant la première image.
     */
    suspend fun resume(owner: LifecycleOwner) {
        frozen = null
        analysisThread.execute(steady::resume)

        val cameras = provider ?: ProcessCameraProvider.getInstance(context).await(context).also { provider = it }
        cameras.unbindAll()
        bound = cameras.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, previewCase, analysisCase)
        // La torche ne survit pas au deliage.
        bound?.cameraControl?.enableTorch(torchOn)
    }

    fun torch(on: Boolean) {
        torchOn = on
        bound?.cameraControl?.enableTorch(on)
    }

    /** Tout ce qui a été ouvert : la caméra et le fil d'analyse. */
    fun release() {
        released = true
        provider?.unbindAll()
        bound = null
        analysisCase.clearAnalyzer()
        analysisThread.shutdown()
    }

    /**
     * Un code confirmé et sa trame. Sans trame, rien ne se fige. Rien n'arrive après
     * [release]. La trame part aussi en JPEG.
     */
    private fun settle(code: Barcode, frame: Bitmap?) {
        if (released) return
        if (frame != null) {
            frozen = frame
            provider?.unbindAll()
            bound = null
            // L'encodage sur le fil d'analyse, libre a ce moment.
            analysisThread.execute { onFrame(frame.toJpeg()) }
        }
        onBarcode(code)
    }
}

/** L'attente du fournisseur, en suspension : `get()` bloquerait le fil principal. */
private suspend fun ListenableFuture<ProcessCameraProvider>.await(context: Context): ProcessCameraProvider =
    suspendCancellableCoroutine { continuation ->
        addListener({ continuation.resumeWith(runCatching { get() }) }, ContextCompat.getMainExecutor(context))
    }
