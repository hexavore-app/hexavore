package app.hexavore.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.food.Food
import app.hexavore.domain.nutrition.Macro
import kotlin.math.roundToInt

/**
 * Un résultat : nom, marque, calories pour 100 g. Une énergie inconnue s'affiche « — »,
 * jamais « 0 kcal ». Seule une fiche personnelle porte une corbeille.
 */
@Composable
internal fun FoodRow(food: Food, actions: SearchActions) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SearchTestTags.food(food.id))
            .clickable(role = Role.Button) { actions.onPick(food) }
            .padding(vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FoodNames(food, Modifier.weight(1f))
        Text(
            text = food.per100g.kcal
                ?.let { stringResource(R.string.search_kcal_per_100g, it.roundToInt()) }
                ?: stringResource(R.string.search_unknown_energy),
            style = MaterialTheme.typography.labelSmall,
            color = NeonTheme.macros[Macro.CALORIES].base,
        )
        IconButton(
            onClick = { actions.onToggleFavorite(food) },
            modifier = Modifier.testTag(SearchTestTags.pin(food.id)),
        ) {
            Icon(
                imageVector = if (food.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = stringResource(
                    if (food.favorite) R.string.search_unpin else R.string.search_pin,
                    food.displayName,
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (food.editable) {
            IconButton(
                onClick = { actions.onDelete(food) },
                modifier = Modifier.testTag(SearchTestTags.delete(food.id)),
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.search_delete, food.displayName),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Le nom, la mention « mon aliment » et la marque, l'un sous l'autre. */
@Composable
private fun FoodNames(food: Food, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(
            text = food.displayName,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (food.editable) {
            Text(
                text = stringResource(R.string.search_own_food),
                style = MaterialTheme.typography.labelSmall,
                color = NeonTheme.macros[Macro.PROTEIN].base,
            )
        }
        food.brand?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
