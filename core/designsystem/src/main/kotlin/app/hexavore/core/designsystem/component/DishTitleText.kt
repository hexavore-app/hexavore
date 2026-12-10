package app.hexavore.core.designsystem.component

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.R
import app.hexavore.domain.diary.DishTitle
import app.hexavore.domain.diary.MealMoment

/**
 * Le nom d'un moment, partagé par la liste, la validation et la boîte des favoris. Le
 * domaine ne rend que [MealMoment] et un rang.
 */
@Composable
fun momentLabel(moment: MealMoment): String = stringResource(moment.labelRes)

/** Le titre d'un plat, rang compris à partir du deuxième (« Déjeuner 2 »). */
@Composable
fun dishTitleText(title: DishTitle): String = when (title) {
    is DishTitle.Named -> title.text
    is DishTitle.Moment -> when {
        title.rank <= 1 -> momentLabel(title.moment)
        else -> stringResource(R.string.ds_dish_title_ranked, momentLabel(title.moment), title.rank)
    }
}

private val MealMoment.labelRes: Int
    @StringRes get() = when (this) {
        MealMoment.BREAKFAST -> R.string.ds_moment_breakfast
        MealMoment.LUNCH -> R.string.ds_moment_lunch
        MealMoment.SNACK -> R.string.ds_moment_snack
        MealMoment.DINNER -> R.string.ds_moment_dinner
    }
