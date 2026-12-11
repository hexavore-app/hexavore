package app.hexavore.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.appearance.DishDisplayStyle
import app.hexavore.domain.appearance.ThemeMode
import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.language.LanguageMode
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.progress.GrowthKind

/**
 * L'apparence : langue (en tête, pour qui ne sait pas lire l'écran), thème, ce qui pousse,
 * unités, style des plats. Des choix exclusifs : un interrupteur ne saurait pas dire « suivre le
 * système ».
 */
@Composable
internal fun AppearanceRoute(onClose: () -> Unit, viewModel: AppearanceViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AppearanceScreen(
        state = state,
        onLanguage = viewModel::onLanguage,
        onTheme = viewModel::onTheme,
        onUnits = viewModel::onUnits,
        onDishStyle = viewModel::onDishStyle,
        onGrowthKind = viewModel::onGrowthKind,
        onClose = onClose,
    )
}

@Composable
internal fun AppearanceScreen(
    state: AppearanceUiState,
    onLanguage: (LanguageMode) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onUnits: (UnitSystem) -> Unit,
    onDishStyle: (DishDisplayStyle) -> Unit,
    onGrowthKind: (GrowthKind) -> Unit,
    onClose: () -> Unit,
) {
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.appearance_title),
                onClose = onClose,
                closeLabel = stringResource(R.string.appearance_close),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Spacing.screenMargin)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        ) {
            // L'ordre des enumerations ; un choix sans libelle ne compile pas.
            ChoiceSection(
                titleRes = R.string.appearance_language_title,
                noteRes = R.string.appearance_language_note,
                options = LanguageMode.ALL,
                selected = state.language,
                labelOf = { it.labelRes },
                onSelect = onLanguage,
            )
            ChoiceSection(
                titleRes = R.string.appearance_theme_title,
                noteRes = R.string.appearance_theme_note,
                options = ThemeMode.entries,
                selected = state.theme,
                labelOf = { it.labelRes },
                onSelect = onTheme,
            )
            GrowthChoice(selected = state.growthKind, onSelect = onGrowthKind)
            ChoiceSection(
                titleRes = R.string.appearance_units_title,
                noteRes = R.string.appearance_units_note,
                options = UnitSystem.entries,
                selected = state.units,
                labelOf = { it.labelRes },
                onSelect = onUnits,
            )
            ChoiceSection(
                titleRes = R.string.appearance_dishes_title,
                noteRes = R.string.appearance_dishes_note,
                options = DishDisplayStyle.entries,
                selected = state.dishStyle,
                labelOf = { it.labelRes },
                onSelect = onDishStyle,
            )
        }
    }
}

/** Ce qui pousse avec la progression, à côté du thème : c'est un choix d'apparence. */
@Composable
private fun GrowthChoice(selected: GrowthKind, onSelect: (GrowthKind) -> Unit) {
    ChoiceSection(
        titleRes = R.string.appearance_growth_title,
        noteRes = R.string.appearance_growth_note,
        options = GrowthKind.entries,
        selected = selected,
        labelOf = { it.labelRes },
        onSelect = onSelect,
    )
}

/** Un réglage : son titre, ses choix exclusifs, et la phrase qui dit ce qu'il fait. */
@Composable
private fun <T> ChoiceSection(
    @StringRes titleRes: Int,
    @StringRes noteRes: Int,
    options: List<T>,
    selected: T,
    labelOf: (T) -> Int,
    onSelect: (T) -> Unit,
) {
    SectionTitle(stringResource(titleRes))

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.cardPadding).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            options.forEach { option ->
                ChoiceRow(
                    labelRes = labelOf(option),
                    selected = option == selected,
                    onSelect = { onSelect(option) },
                    tag = SettingsTestTags.choice(option),
                )
            }
        }
    }

    Body(stringResource(noteRes))
}

/** Une ligne à choix unique. Les deux réglages posent la même question, et la posent pareil. */
@Composable
private fun ChoiceRow(labelRes: Int, selected: Boolean, onSelect: () -> Unit, tag: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // `null` : la ligne entiere porte le geste.
        RadioButton(selected = selected, onClick = null)
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = Spacing.sm),
        )
    }
}

/**
 * Le libellé d'une langue, écrit dans cette langue (« English », « Français ») : on la
 * cherche justement sans lire celle affichée. Sans `else` : une langue sans nom ne compile
 * pas.
 */
private val LanguageMode.labelRes: Int
    get() = when (this) {
        LanguageMode.System -> R.string.appearance_language_system
        is LanguageMode.Chosen -> language.labelRes
    }

private val ContentLanguage.labelRes: Int
    get() = when (this) {
        ContentLanguage.ENGLISH -> R.string.appearance_language_en
        ContentLanguage.FRENCH -> R.string.appearance_language_fr
    }

/** Le libellé d'un thème, sans `else`. */
private val ThemeMode.labelRes: Int
    get() = when (this) {
        ThemeMode.LIGHT -> R.string.appearance_theme_light
        ThemeMode.DARK -> R.string.appearance_theme_dark
        ThemeMode.SYSTEM -> R.string.appearance_theme_system
    }

/** Le libellé de ce qui pousse, par la même table et pour la même raison. */
private val GrowthKind.labelRes: Int
    get() = when (this) {
        GrowthKind.PLANT -> R.string.appearance_growth_plant
        GrowthKind.CRYSTAL -> R.string.appearance_growth_crystal
    }

/** Le libellé d'un système d'unités, par la même table et pour la même raison. */
private val UnitSystem.labelRes: Int
    get() = when (this) {
        UnitSystem.METRIC -> R.string.appearance_units_metric
        UnitSystem.IMPERIAL -> R.string.appearance_units_imperial
    }

/** Le libellé d'un style d'affichage, par la même table et pour la même raison. */
private val DishDisplayStyle.labelRes: Int
    get() = when (this) {
        DishDisplayStyle.SIMPLE -> R.string.appearance_dishes_simple
        DishDisplayStyle.DETAILED -> R.string.appearance_dishes_detailed
    }
