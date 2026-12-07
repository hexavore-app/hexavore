package app.hexavore.core.media

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.content.ContextCompat as AndroidPermissions

/** Les deux façons d'obtenir une photo, et ce qu'il advient du fichier. */
@Immutable
class MealCapture(val shoot: () -> Unit, val pick: () -> Unit)

/**
 * La prise de photo et le choix en galerie, partagés par la capture et la validation.
 *
 * L'appareil photo du système, pas un aperçu CameraX. La permission `CAMERA` est demandée
 * quand même : le manifeste la déclare (pour le scan), et le système l'exige alors. Le
 * fichier pris est supprimé après lecture, dans un `finally` ; une image de galerie n'est
 * jamais supprimée. [onCameraRefused] est appelé quand Android ne redemandera plus.
 */
@Composable
fun rememberMealCapture(onJpeg: (ByteArray) -> Unit, onCameraRefused: () -> Unit): MealCapture {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val refused by rememberUpdatedState(onCameraRefused)

    // L'adresse ou l'appareil photo ecrira, nulle une fois le fichier lu. Sauvee : Android
    // tue souvent Hexavore pendant la prise de vue, et la photo etait perdue.
    var taken by rememberSaveable { mutableStateOf<Uri?>(null) }

    val reduce: (Uri) -> Unit = { uri ->
        scope.launch {
            val jpeg = withContext(Dispatchers.IO) {
                try {
                    reduceToJpeg(context, uri)
                } finally {
                    taken?.let { context.contentResolver.delete(it, null, null) }
                    taken = null
                }
            }
            jpeg?.let(onJpeg)
        }
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { captured ->
        taken?.let { if (captured) reduce(it) }
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked ->
        picked?.let(reduce)
    }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        when {
            granted -> taken?.let(takePicture::launch)
            // Android ne rouvrira plus sa boite.
            !context.mayAskCameraAgain() -> refused()
        }
    }

    return remember(context) {
        MealCapture(
            shoot = {
                val uri = photoUri(context, newPhotoFile(context))
                taken = uri
                if (context.hasCameraPermission()) {
                    takePicture.launch(uri)
                } else {
                    askCamera.launch(Manifest.permission.CAMERA)
                }
            },
            pick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )
    }
}

private fun Context.hasCameraPermission(): Boolean =
    AndroidPermissions.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/**
 * Android rouvrira-t-il sa boîte ? Lu après un refus, seul moment où la réponse est fiable.
 * Sans activité : non.
 */
private fun Context.mayAskCameraAgain(): Boolean =
    findActivity()?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA) }
        ?: false

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
