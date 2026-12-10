package app.hexavore.feature.search

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.component.NeonChip
import app.hexavore.core.designsystem.component.NeonChipDivider
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.food.FoodCategory
import app.hexavore.domain.food.FoodFilter
import app.hexavore.domain.food.FoodTrait

/**
 * Le bandeau de pastilles : les deux qualités (rondes, avec icône, cumulées en ET), un
 * trait, puis les huit rayons (rectangles, cumulés en OU). Toujours à l'écran : c'est lui
 * qui défait un filtre qui ne rend rien.
 */
@Composable
internal fun FilterBand(filter: FoodFilter, actions: SearchActions, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TraitChip(FoodTrait.FAVORITE, R.string.search_tag_favorite, Icons.Filled.Favorite, filter, actions)
        TraitChip(FoodTrait.PERSONAL, R.string.search_tag_personal, Icons.Filled.Person, filter, actions)

        NeonChipDivider()

        FoodCategory.entries.forEach { category ->
            val label = stringResource(category.labelRes)
            NeonChip(
                label = label,
                selected = category in filter.categories,
                onClick = { actions.onToggleCategory(category) },
                contentDescription = stringResource(R.string.search_tag_category_a11y, label),
            )
        }
    }
}

@Composable
private fun TraitChip(trait: FoodTrait, labelRes: Int, icon: ImageVector, filter: FoodFilter, actions: SearchActions) {
    val label = stringResource(labelRes)
    NeonChip(
        label = label,
        selected = trait in filter.traits,
        onClick = { actions.onToggleTrait(trait) },
        leading = icon,
        contentDescription = stringResource(R.string.search_tag_trait_a11y, label),
    )
}

/** Les libellés des rayons, en ressources : `:domain` ne connaît pas Android. */
private val FoodCategory.labelRes: Int
    get() = when (this) {
        FoodCategory.FRUITS -> R.string.search_tag_fruits
        FoodCategory.LEGUMES -> R.string.search_tag_vegetables
        FoodCategory.FECULENTS -> R.string.search_tag_starches
        FoodCategory.VIANDES_POISSONS -> R.string.search_tag_meat_fish
        FoodCategory.PRODUITS_LAITIERS -> R.string.search_tag_dairy
        FoodCategory.BOISSONS -> R.string.search_tag_drinks
        FoodCategory.DESSERTS -> R.string.search_tag_desserts
        FoodCategory.SNACKS -> R.string.search_tag_snacks
    }
