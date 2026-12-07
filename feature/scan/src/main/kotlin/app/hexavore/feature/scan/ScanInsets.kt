package app.hexavore.feature.scan

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import app.hexavore.core.designsystem.theme.Spacing

/**
 * Sous la barre d'état et à l'écart du bord. L'aperçu va jusqu'aux bords ; ce qui est posé
 * dessus prend les encarts de sa barre seulement.
 */
internal fun Modifier.belowStatusBar(): Modifier = statusBarsPadding().padding(Spacing.md)

/** Au-dessus de la barre de geste, pour ce qui se pose en bas de l'aperçu. */
internal fun Modifier.aboveNavigationBar(): Modifier = navigationBarsPadding()
