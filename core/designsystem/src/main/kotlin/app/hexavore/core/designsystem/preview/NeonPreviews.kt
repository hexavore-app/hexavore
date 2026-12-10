package app.hexavore.core.designsystem.preview

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview

/**
 * Les trois aperçus de tout composant qui affiche du texte. Le troisième révèle les
 * hauteurs fixes et les libellés tronqués.
 */
@Preview(name = "Sombre", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Clair", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Police 200 %", uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 2f)
annotation class NeonPreviews
