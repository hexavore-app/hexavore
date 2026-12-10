package app.hexavore.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import app.hexavore.core.designsystem.R
import app.hexavore.domain.profile.BodyBounds
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Un champ de date qui se choisit, jamais qui se tape, affiché au format local.
 *
 * Lecture seule, recouvert d'une surface qui reçoit l'appui : `OutlinedTextField` en
 * `readOnly` ne relaie pas les clics, et désactivé il se grise. La sémantique annonce un
 * bouton.
 *
 * @param yearRange les années proposées.
 * @param earliest la date la plus ancienne permise, au jour près.
 * @param opening le mois d'ouverture tant que rien n'est choisi.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeonDateField(
    value: LocalDate?,
    onValueChange: (LocalDate) -> Unit,
    label: String,
    yearRange: IntRange,
    modifier: Modifier = Modifier,
    latest: LocalDate? = null,
    earliest: LocalDate? = null,
    opening: LocalDate? = null,
) {
    var picking by remember { mutableStateOf(false) }
    val formatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG) }
    val shown = value?.format(formatter).orEmpty()
    val description = if (value == null) label else "$label : $shown"

    Box(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = description
            role = Role.Button
            onClick(label = null) {
                picking = true
                true
            }
        },
    ) {
        OutlinedTextField(
            value = shown,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(text = label, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingIcon = { Icon(imageVector = Icons.Filled.DateRange, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
        )
        // La surface qui recoit reellement le tap. Sans elle, il faut viser l'icone.
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { picking = true },
        )
    }

    if (picking) {
        DatePicker(
            initial = value,
            opening = opening,
            yearRange = yearRange,
            allowed = Allowed(earliest = earliest, latest = latest),
            onDismiss = { picking = false },
            onPicked = {
                picking = false
                onValueChange(it)
            },
        )
    }
}

/** Les deux bornes au jour près, l'une ou l'autre facultative. */
private data class Allowed(val earliest: LocalDate?, val latest: LocalDate?) {
    operator fun contains(date: LocalDate): Boolean =
        (earliest == null || date >= earliest) && (latest == null || date <= latest)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePicker(
    initial: LocalDate?,
    opening: LocalDate?,
    yearRange: IntRange,
    allowed: Allowed,
    onDismiss: () -> Unit,
    onPicked: (LocalDate) -> Unit,
) {
    // Material leve une exception sur un etat initial hors de ses annees : une date hors
    // bornes s'ouvre sans selection.
    val selected = initial?.takeIf { it.year in yearRange && it in allowed }
    val shown = (selected ?: opening)?.takeIf { it.year in yearRange }

    val state = rememberDatePickerState(
        initialSelectedDateMillis = selected?.toUtcMillis(),
        initialDisplayedMonthMillis = shown?.toUtcMillis(),
        yearRange = yearRange,
        selectableDates = object : SelectableDates {
            // La borne est portee par le selecteur.
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis.toLocalDate() in allowed

            override fun isSelectableYear(year: Int): Boolean = year in yearRange
        },
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let { onPicked(it.toLocalDate()) } },
                enabled = state.selectedDateMillis != null,
            ) {
                Text(stringResource(R.string.ds_date_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.ds_date_cancel)) }
        },
    ) {
        DatePicker(state = state)
    }
}

/**
 * La date de naissance, bornée par [BodyBounds] et ouverte trente ans en arrière (sinon sur
 * la dernière année permise, l'âge le moins probable). Rien n'est présélectionné.
 */
@Composable
fun BirthDateField(
    value: LocalDate?,
    onValueChange: (LocalDate) -> Unit,
    label: String,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val allowed = BodyBounds.birthDatesOn(today)

    NeonDateField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        yearRange = allowed.start.year..allowed.endInclusive.year,
        modifier = modifier,
        latest = allowed.endInclusive,
        earliest = allowed.start,
        opening = today.minusYears(OPENING_AGE),
    )
}

/** L'âge sur lequel s'ouvre le calendrier d'une naissance, en années. */
private const val OPENING_AGE = 30L

/**
 * Le sélecteur raisonne en UTC : le fuseau local décalerait d'un jour à l'ouest de
 * Greenwich.
 */
private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
