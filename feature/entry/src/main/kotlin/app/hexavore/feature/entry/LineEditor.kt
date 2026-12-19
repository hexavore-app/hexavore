package app.hexavore.feature.entry

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.profile.UnitSystem

/**
 * Une ligne du plat, repliée : son nom, sa quantité, ses calories et la part de ses macros.
 * Un appui ouvre le tiroir où on la modifie. Une ligne que la validation signale, et une
 * ligne neuve et vide, s'ouvrent seules : leurs champs sont dans le tiroir.
 */
@Composable
internal fun LineEditor(
    line: EntryFormLine,
    actions: EntryActions,
    units: UnitSystem,
    modifier: Modifier = Modifier,
    flagged: MissingField? = null,
) {
    var ouverte by rememberSaveable(line.id) {
        mutableStateOf(line.name.isBlank() && line.quantity.isBlank())
    }
    LaunchedEffect(flagged) {
        if (flagged != null) ouverte = true
    }

    Card(
        onClick = { ouverte = true },
        modifier = modifier
            .fillMaxWidth()
            .testTag(EntryTestTags.LINE)
            .semantics { role = Role.Button },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = flagged?.let { BorderStroke(FlaggedBorder, MaterialTheme.colorScheme.error) },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    text = line.name.ifBlank { stringResource(R.string.entry_field_name) },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (line.name.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (line.quantity.isNotBlank()) {
                    Text(text = "${line.quantity} ${line.unit.code}", style = MaterialTheme.typography.titleMedium)
                }
            }
            MacroBar(line)
            line.macros[Macro.CALORIES]?.toIntOrNull()?.let { kcal ->
                Text(
                    text = stringResource(R.string.entry_kcal, kcal),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (ouverte) LineSheet(line, actions, units, flagged) { ouverte = false }
}

/**
 * La part de chaque macro dans le poids de la ligne : protéines, glucides, lipides, fibres.
 * Les sucres sont dans les glucides, pas à côté. Décoratif : les nombres disent la même chose.
 */
@Composable
private fun MacroBar(line: EntryFormLine) {
    val parts = BAR_MACROS.map { macro -> macro to (line.macros[macro]?.toFloatOrNull() ?: 0f) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(BarHeight)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.outlineVariant)
            .clearAndSetSemantics {},
    ) {
        parts.filter { it.second > 0f }.forEach { (macro, grams) ->
            Box(Modifier.weight(grams).fillMaxHeight().background(NeonTheme.macros[macro].base))
        }
    }
}

private val BAR_MACROS = listOf(Macro.PROTEIN, Macro.CARBS, Macro.FAT, Macro.FIBER)
private val BarHeight: Dp = 6.dp
private val FlaggedBorder: Dp = 2.dp
