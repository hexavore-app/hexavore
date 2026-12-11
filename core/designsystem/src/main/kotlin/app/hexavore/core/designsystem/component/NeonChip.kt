package app.hexavore.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.preview.NeonPreviews
import app.hexavore.core.designsystem.preview.PreviewSurface
import app.hexavore.core.designsystem.theme.Spacing

/**
 * Une pastille de filtre. La forme dit la famille : [leading] ronde avec icône pour les
 * qualités (ET), rectangle de texte pour les rayons (OU). Pas de lueur : le néon est pour
 * ce qui porte un chiffre.
 */
@Composable
fun NeonChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null,
    contentDescription: String = label,
) {
    val accent = MaterialTheme.colorScheme.primary
    val ink = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(if (leading == null) ChipRadius else RoundChipRadius)

    Row(
        modifier = modifier
            // 48 dp au toucher, 40 dp au dessin.
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = TouchTarget)
            .background(if (selected) accent.copy(alpha = SELECTED_FILL_ALPHA) else Color.Transparent, shape)
            .border(if (selected) SelectedBorder else RestingBorder, ink.copy(alpha = borderAlpha(selected)), shape)
            .selectable(
                selected = selected,
                role = Role.Checkbox,
                onClick = onClick,
            )
            // La famille se voit ; la phrase la dit a TalkBack.
            .semantics { this.contentDescription = contentDescription }
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.let {
            Icon(
                imageVector = it,
                // Le libelle suffit a TalkBack.
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(IconSize),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = ink,
        )
    }
}

/** Un trait vertical entre les deux familles : un espace se lirait comme du hasard. */
@Composable
fun NeonChipDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(horizontal = Spacing.xs)
            .size(width = DividerWidth, height = DividerHeight)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DIVIDER_ALPHA)),
    )
}

private val ChipRadius: Dp = 8.dp
private val RoundChipRadius: Dp = 20.dp
private val IconSize: Dp = 16.dp

/** La hauteur dessinée ; la cible, elle, fait 48 dp. */
private val TouchTarget: Dp = 40.dp
private val SelectedBorder: Dp = 1.5.dp
private val RestingBorder: Dp = 1.dp
private val DividerWidth: Dp = 1.dp
private val DividerHeight: Dp = 24.dp

private const val SELECTED_FILL_ALPHA = 0.16f
private const val RESTING_BORDER_ALPHA = 0.35f
private const val DIVIDER_ALPHA = 0.3f

private fun borderAlpha(selected: Boolean) = if (selected) 1f else RESTING_BORDER_ALPHA

// --- Aperçus -----------------------------------------------------------------

@NeonPreviews
@Composable
private fun NeonChipPreview() {
    PreviewSurface {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NeonChip(label = "Favori", selected = true, onClick = {}, leading = Icons.Filled.Favorite)
            NeonChip(label = "Mon aliment", selected = false, onClick = {}, leading = Icons.Filled.Person)
            NeonChipDivider()
            NeonChip(label = "Fruits", selected = true, onClick = {})
            NeonChip(label = "Legumes", selected = false, onClick = {})
        }
    }
}
