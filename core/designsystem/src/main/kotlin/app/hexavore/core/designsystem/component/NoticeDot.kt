package app.hexavore.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Le point qui dit « il y a quelque chose à faire ici ». Sans chiffre : une pastille
 * désigne une situation, pas une file. Sa position au coin de l'icône double la couleur, et
 * [label] le dit au lecteur d'écran.
 *
 * @param label ce qu'il y a à faire (« aucune intelligence artificielle configurée »),
 *   jamais « notification ».
 */
@Composable
fun NoticeDot(label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(DotSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.error)
            .semantics { contentDescription = label },
    )
}

/** Une icône et son point, qui déborde du coin pour ne pas rogner le glyphe. */
@Composable
fun WithNoticeDot(visible: Boolean, label: String, content: @Composable () -> Unit) {
    Box(contentAlignment = Alignment.TopEnd) {
        content()
        if (visible) {
            NoticeDot(label = label, modifier = Modifier.offset(x = DotOverhang, y = -DotOverhang))
        }
    }
}

/** Assez gros pour se voir à côté d'une icône, assez petit pour ne pas la cacher. */
private val DotSize: Dp = 8.dp

/** Ce dont le point sort du coin de l'icône, pour ne pas mordre dessus. */
private val DotOverhang: Dp = 2.dp
