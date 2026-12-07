package app.hexavore.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.R
import app.hexavore.core.designsystem.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Le calendrier où choisir le jour d'une copie, partagé par la saisie et l'appui long de
 * l'accueil.
 *
 * Le titre dit ce qu'on attend et que l'original reste. Le jour d'origine est sélectionné,
 * ce qui permet aussi de dupliquer sur le même jour. Pas de jour à venir, compté depuis
 * **aujourd'hui**, pas depuis le plat.
 *
 * @param today le jour de l'horloge : la limite du calendrier.
 * @param source le jour du plat copié, sélectionné à l'ouverture.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CopyDateDialog(today: LocalDate, source: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val limite = remember(today) { today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = remember(source) { source.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() },
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis < limite
        },
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedDateMillis != null,
                onClick = { state.selectedDateMillis?.let { onPick(it.toLocalDate()) } },
            ) { Text(text = stringResource(R.string.ds_copy_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.ds_copy_cancel)) }
        },
    ) {
        DatePicker(state = state, title = { CopyTitle() })
    }
}

/**
 * Le titre et sa phrase. Pas en `headlineSmall`, qui poussait le calendrier contre les
 * initiales des jours. Il porte ses marges : la boîte ne lui en donne pas.
 */
@Composable
private fun CopyTitle() {
    Column(modifier = Modifier.padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.md)) {
        Text(
            text = stringResource(R.string.ds_copy_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.ds_copy_explain),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * En UTC : un jour du calendrier, pas un instant. Le fuseau local décalerait d'un jour à
 * l'ouest de Greenwich.
 */
private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
