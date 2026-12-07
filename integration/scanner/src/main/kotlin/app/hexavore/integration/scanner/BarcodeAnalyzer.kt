package app.hexavore.integration.scanner

import android.graphics.Bitmap
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import app.hexavore.domain.food.Barcode
import zxingcpp.BarcodeReader

/**
 * Le décodeur sur le flux de la caméra. zxing-cpp plutôt que ML Kit, qui envoyait des
 * diagnostics à Google. Trois formats alimentaires seulement ; pas d'UPC-E, que huit
 * chiffres confondent avec un EAN-8. Tout se passe sur le fil d'analyse ; seul le résultat
 * en sort par [deliver].
 */
internal class BarcodeAnalyzer(private val steady: SteadyBarcode, private val deliver: (Barcode, Bitmap?) -> Unit) :
    ImageAnalysis.Analyzer {
    private val reader = BarcodeReader(foodFormats())

    // L'image doit etre refermee, sinon l'apercu se fige.
    override fun analyze(image: ImageProxy) = image.use(::confirm)

    /**
     * La confirmation, et la capture de la trame, une fois par scan, sur l'image qui a
     * porté l'accord.
     */
    private fun confirm(image: ImageProxy) {
        val settled = reader.read(image).firstNotNullOfOrNull { it.text?.let(steady::read) } ?: return
        deliver(settled, image.capture())
    }
}

/**
 * Les trois symbologies, avec `tryRotate` (un paquet de travers) et `tryHarder` (un code
 * abîmé). Une fonction : les options sont modifiables.
 */
private fun foodFormats() = BarcodeReader.Options(
    formats = setOf(BarcodeReader.Format.EAN_13, BarcodeReader.Format.EAN_8, BarcodeReader.Format.UPC_A),
    tryHarder = true,
    tryRotate = true,
)
