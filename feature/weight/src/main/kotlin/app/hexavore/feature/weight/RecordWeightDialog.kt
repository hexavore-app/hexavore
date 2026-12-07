package app.hexavore.feature.weight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.component.BodyWeightField
import app.hexavore.core.designsystem.component.NeonDateField
import app.hexavore.core.designsystem.component.weightProblem
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.profile.BodyBounds
import app.hexavore.domain.profile.UnitSystem
import java.time.LocalDate

/**
 * Ajouter une pesée : aujourd'hui par défaut, le dernier poids proposé, aucune date future.
 * Un poids invraisemblable pour la taille se dit sous le champ et éteint le bouton. Le
 * champ est non contrôlé : un `Double` effacerait la virgule de « 82, ».
 */
@Composable
internal fun RecordWeightDialog(
    today: LocalDate,
    initialKg: Double?,
    units: UnitSystem,
    heightCm: Double?,
    onConfirm: (LocalDate, Double) -> Unit,
    onDismiss: () -> Unit,
) {
    // Gardes avec l'ecran.
    var epochDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val date = LocalDate.ofEpochDay(epochDay)
    // Tape dans le systeme choisi, garde en kilogrammes.
    var weightKg by rememberSaveable { mutableStateOf(initialKg) }
    val accepted = weightKg?.takeIf { it in BodyBounds.weightsFor(heightCm) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.weight_add_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                BodyWeightField(
                    // Le poids garde, relu seulement a la premiere composition.
                    kilograms = weightKg,
                    units = units,
                    label = stringResource(R.string.weight_field),
                    onKilograms = { weightKg = it },
                    problem = weightProblem(weightKg, heightCm, units),
                )
                NeonDateField(
                    value = date,
                    onValueChange = { epochDay = it.toEpochDay() },
                    label = stringResource(R.string.weight_date_field),
                    yearRange = (today.year - JOURNAL_YEARS)..today.year,
                    latest = today,
                )
            }
        },
        confirmButton = {
            // Desactive, avec la phrase qui dit pourquoi.
            TextButton(onClick = { accepted?.let { onConfirm(date, it) } }, enabled = accepted != null) {
                Text(stringResource(R.string.weight_add_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.weight_add_cancel)) }
        },
    )
}

/** Dix ans de journal : au-delà, la grille des années n'aide plus à retrouver un jour. */
private const val JOURNAL_YEARS = 10
