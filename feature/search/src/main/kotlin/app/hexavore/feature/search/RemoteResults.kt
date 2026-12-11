package app.hexavore.feature.search

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource

/**
 * La ligne Open Food Facts, en bas des résultats (le local passe devant), et ce qu'elle
 * devient. Les clés distantes sont préfixées : leurs identifiants sont provisoires.
 */
internal fun LazyListScope.remoteSection(remote: RemoteSearch, actions: SearchActions) {
    when (remote) {
        RemoteSearch.Offered -> item {
            TextButton(
                onClick = actions.onSearchRemotely,
                modifier = Modifier.fillMaxWidth().testTag(SearchTestTags.REMOTE),
            ) {
                Text(stringResource(R.string.search_ask_open_food_facts))
            }
        }

        RemoteSearch.Searching -> item {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        is RemoteSearch.Results -> {
            item { RemoteHeading(remote.foods.isEmpty()) }
            items(remote.foods, key = { "off-" + it.id.value }) { FoodRow(it, actions) }
        }

        RemoteSearch.Unreachable -> {
            // Une phrase plutot qu'une ligne qui disparait : un portail captif se declare
            // connecte.
            item {
                Text(
                    text = stringResource(R.string.search_open_food_facts_offline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Et « Reessayer » : le service est indisponible par intermittence.
            item {
                TextButton(
                    onClick = actions.onSearchRemotely,
                    modifier = Modifier.fillMaxWidth().testTag(SearchTestTags.REMOTE),
                ) {
                    Text(stringResource(R.string.search_open_food_facts_retry))
                }
            }
        }
    }
}

@Composable
private fun RemoteHeading(empty: Boolean) {
    Text(
        text = stringResource(
            if (empty) R.string.search_open_food_facts_nothing else R.string.search_open_food_facts_results,
        ),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Rien ne correspond, et la phrase dit pourquoi : sans mot tapé, ce sont les pastilles. */
