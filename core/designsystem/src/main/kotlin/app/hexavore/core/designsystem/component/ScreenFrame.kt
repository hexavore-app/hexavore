package app.hexavore.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Le cadre de tous les écrans : leur fond, et leurs **côtés** tenus à l'écart de l'encoche
 * et d'une barre de navigation latérale (en paysage).
 *
 * La marge consomme ces encarts : `Scaffold` et les autres marges ne les comptent pas deux
 * fois. Haut et bas restent à chaque écran. Le fond est peint sous la marge, pour suivre le
 * thème de l'application.
 */
@Composable
fun ScreenFrame(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        content()
    }
}
