package app.hexavore.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import app.hexavore.core.designsystem.R
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.ai.AiProvider

/**
 * Qui fait attendre.
 *
 * @property provider le nom du fournisseur ; vide si la configuration est illisible
 *   (« L'IA »).
 * @property free vrai pour un palier gratuit, dont les demandes passent après celles qu'on
 *   paie.
 */
@Immutable
data class SlowAnalysis(val provider: String, val free: Boolean) {
    companion object {
        /** La note d'un fournisseur, ou celle d'une configuration qu'on n'a pas pu relire. */
        fun of(provider: AiProvider?): SlowAnalysis =
            SlowAnalysis(provider = provider?.displayName.orEmpty(), free = provider?.free == true)
    }
}

/**
 * La note qui paraît quand l'IA dépasse dix secondes : ça marche, l'analyse continue, et
 * pour une clé gratuite c'est le prix de la gratuité. Discrète, elle ne remplace ni
 * l'indicateur ni « Annuler ». Partagée par l'écran d'IA et la barre du bas, et annoncée
 * poliment au lecteur d'écran.
 */
@Composable
fun SlowAnalysisNote(slow: SlowAnalysis, modifier: Modifier = Modifier) {
    val name = slow.provider.ifBlank { stringResource(R.string.ds_ai_slow_unnamed) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            text = stringResource(if (slow.free) R.string.ds_ai_slow_free else R.string.ds_ai_slow_paid, name),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
        )
    }
}
