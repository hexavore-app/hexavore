package app.hexavore.feature.entry

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.KeyboardType
import app.hexavore.core.designsystem.component.DraftTextField
import app.hexavore.core.designsystem.component.WholeNumberField
import app.hexavore.core.designsystem.component.isNumberField
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.profile.UnitSystem
import kotlin.math.roundToInt

/**
 * Le tiroir d'une ligne : ses champs, les propositions de l'IA et l'énergie déduite des
 * macros. Il se ferme au glissement, au retour arrière, ou par « Fermer ».
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun LineSheet(
    line: EntryFormLine,
    actions: EntryActions,
    units: UnitSystem,
    flagged: MissingField?,
    onClose: () -> Unit,
) {
    // Une feuille est une autre fenetre : le drapeau de la racine de l'activite ne la couvre
    // pas, et les tests ne retrouvent plus ses champs par leur testTag.
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.semantics { testTagsAsResourceId = true },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md)
                .padding(bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            // Toute la ligne revit quand elle change d'aliment. La cle des macros reste
            // interieure, pour ne pas deplacer le curseur de la quantite.
            key(line.substitutions) {
                NameRow(line, actions, flagged == MissingField.NAME)
                SuggestionRow(line, actions)
                QuantityRow(line, actions, units, flagged == MissingField.QUANTITY)
                MacroGrid(line, actions, flagged == MissingField.CALORIES)
                // Sous la grille : la proposition se deduit de plusieurs valeurs.
                EnergyProposalRow(line, actions)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClose) { Text(stringResource(R.string.entry_line_close)) }
            }
        }
    }
}

/**
 * Les six valeurs, toutes visibles, deux par ligne, dans l'ordre de l'hexagone (la position
 * sert de second canal en cas de daltonisme).
 */
@Composable
private fun MacroGrid(line: EntryFormLine, actions: EntryActions, flagged: Boolean = false) {
    MACRO_PAIRS.forEach { pair ->
        key(pair.first()) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                pair.forEach { macro ->
                    key(macro) {
                        MacroField(
                            line = line,
                            macro = macro,
                            actions = actions,
                            modifier = Modifier.weight(1f),
                            isError = flagged && macro == Macro.CALORIES,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Le nom et la corbeille : le balayage seul serait introuvable et hors de portée du lecteur
 * d'écran.
 */
@Composable
private fun NameRow(line: EntryFormLine, actions: EntryActions, flagged: Boolean = false) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DraftTextField(
            initial = line.name,
            onValueChange = { actions.onLineEdit(line.id, LineEdit.Name(it)) },
            label = stringResource(R.string.entry_field_name),
            modifier = Modifier.weight(1f),
            // Deux lignes : un libelle de l'ANSES depasse la largeur du champ.
            maxLines = NAME_LINES,
            isError = flagged,
        )
        IconButton(onClick = {
            actions.onRemoveLine(line.id)
        }, modifier = Modifier.testTag(EntryTestTags.REMOVE_LINE)) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.entry_remove_line_a11y, line.name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    OriginalLabel(line)
}

/**
 * Le libellé publié par l'ANSES sous le champ, quand un titre court l'a remplacé : il
 * distingue les préparations. Absent si le nom a été retouché.
 */
@Composable
private fun OriginalLabel(line: EntryFormLine) {
    val original = line.food?.name ?: return
    if (original == line.name) return

    Text(
        text = original,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Ce que le modèle a proposé, et les alternatives, au cas où (la ligne est déjà remplie
 * avec le meilleur candidat). La confiance et l'origine de la quantité s'affichent
 * séparément.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuggestionRow(line: EntryFormLine, actions: EntryActions) {
    val suggestion = line.suggestion ?: return
    val confidence = (suggestion.confidence * PERCENT).roundToInt()

    // Trois affirmations distinctes, assemblees.
    val marques = listOfNotNull(
        stringResource(
            if (suggestion.unsure) R.string.entry_suggestion_unsure else R.string.entry_suggestion,
            confidence,
        ),
        stringResource(R.string.entry_suggestion_quantity).takeIf { suggestion.estimated },
        stringResource(R.string.entry_suggestion_macros).takeIf { suggestion.estimatedMacros },
    )

    // Un doute du modele se voit en couleur et en mots.
    Text(
        text = marques.joinToString(separator = MARK_SEPARATOR),
        style = MaterialTheme.typography.labelSmall,
        color = if (suggestion.unsure) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (suggestion.alternatives.isEmpty()) return

    Text(
        text = stringResource(R.string.entry_alternatives),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        suggestion.alternatives.forEach { food ->
            key(food.id.value) {
                FilterChip(
                    selected = false,
                    onClick = { actions.onLineEdit(line.id, LineEdit.Substitute(food)) },
                    label = { Text(text = food.name, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
    }
}

/**
 * La quantité et son unité : grammes, millilitres et portions de la fiche, sur plusieurs
 * lignes si besoin.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuantityRow(line: EntryFormLine, actions: EntryActions, units: UnitSystem, flagged: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        DraftTextField(
            initial = line.quantity,
            onValueChange = { actions.onLineEdit(line.id, LineEdit.Quantity(it)) },
            label = stringResource(R.string.entry_field_quantity),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(EntryTestTags.QUANTITY),
            keyboardType = KeyboardType.Decimal,
            isError = flagged,
            accept = String::isNumberField,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            line.units(units).forEach { unit ->
                FilterChip(
                    selected = line.chose(unit),
                    onClick = { actions.onLineEdit(line.id, LineEdit.Measurement(unit)) },
                    label = { Text(unit.code) },
                )
            }
        }
    }
}

/** Le champ d'une macro, libellé à sa teinte et à son nom. */
@Composable
private fun MacroField(
    line: EntryFormLine,
    macro: Macro,
    actions: EntryActions,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    // Cle de revision : un recalcul reconstruit le champ, une frappe non.
    key(line.revision) {
        MacroTextField(line, macro, actions, modifier, isError)
    }
}

@Composable
private fun MacroTextField(
    line: EntryFormLine,
    macro: Macro,
    actions: EntryActions,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    // Des entiers. Le champ dit pourquoi il refuse la virgule.
    WholeNumberField(
        initial = line.macros[macro].orEmpty(),
        onValueChange = { actions.onLineEdit(line.id, LineEdit.MacroValue(macro, it)) },
        label = stringResource(macro.fieldRes),
        modifier = modifier,
        labelColor = NeonTheme.macros[macro].base,
        isError = isError,
        // Pointille : la valeur vient d'un modele, champ par champ.
        estimated = macro in line.estimated,
    )
}

/** Les six valeurs par paires, dans l'ordre angulaire de l'hexagone. */
private val MACRO_PAIRS = listOf(
    listOf(Macro.CALORIES, Macro.PROTEIN),
    listOf(Macro.FIBER, Macro.CARBS),
    listOf(Macro.SUGARS, Macro.FAT),
)

private val Macro.fieldRes: Int
    @StringRes get() = when (this) {
        Macro.CALORIES -> R.string.entry_field_calories
        Macro.PROTEIN -> R.string.entry_field_protein
        Macro.CARBS -> R.string.entry_field_carbs
        Macro.SUGARS -> R.string.entry_field_sugars
        Macro.FAT -> R.string.entry_field_fat
        Macro.FIBER -> R.string.entry_field_fiber
    }

/** La confiance s'affiche en pourcentage : « 0,9 » ne se lit pas. */
/** Deux lignes : une troisième pousserait les valeurs hors de l'écran. */
internal const val NAME_LINES = 2

private const val PERCENT = 100

/** Ce qui separe les marques d une ligne proposee. */
private const val MARK_SEPARATOR = " · "
