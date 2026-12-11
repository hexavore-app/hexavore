package app.hexavore.core.designsystem.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.DesignSystemTestTags
import app.hexavore.core.designsystem.theme.Spacing

/**
 * La barre du haut d'un écran modal : une croix, un titre, et de l'air au-dessus.
 *
 * `Scaffold` n'applique pas les encarts à son `topBar` : [statusBarsPadding] fait commencer
 * la barre sous l'horloge. La description de la croix est obligatoire, pour TalkBack.
 */
@Composable
fun ScreenTopBar(
    title: String,
    onClose: () -> Unit,
    /** Ce que le lecteur d'écran annonce sur la croix. Jamais `null` : une croix muette ne se ferme pas. */
    closeLabel: String,
    modifier: Modifier = Modifier,
    /** Ce qui vient après le titre, à droite. Vide par défaut. */
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            // Les encarts puis la marge, pour que l'air soit entre l'horloge et le titre.
            .statusBarsPadding()
            .padding(horizontal = Spacing.screenMargin, vertical = TopBarBreathing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose, modifier = Modifier.testTag(DesignSystemTestTags.CLOSE)) {
            Icon(Icons.Default.Close, contentDescription = closeLabel)
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = Spacing.xs),
        )
        actions()
    }
}

/** L'air autour du titre, en plus des encarts du système. */
private val TopBarBreathing: Dp = 12.dp
