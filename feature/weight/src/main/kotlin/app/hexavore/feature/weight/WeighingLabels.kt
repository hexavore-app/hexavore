package app.hexavore.feature.weight

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.kilogramsToPounds
import app.hexavore.domain.usecase.TrendPoint
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Une pesée dite au lecteur d'écran, dans le système choisi : la même phrase pour la ligne
 * de la liste et le point de la courbe.
 */
@Composable
internal fun spokenWeighing(point: TrendPoint, units: UnitSystem): String = when (units) {
    UnitSystem.METRIC -> stringResource(
        R.string.weight_row_smoothed_a11y,
        point.date.longLabel(),
        point.weightKg,
        point.trendKg,
    )
    UnitSystem.IMPERIAL -> stringResource(
        R.string.weight_row_smoothed_a11y_pounds,
        point.date.longLabel(),
        kilogramsToPounds(point.weightKg),
        kilogramsToPounds(point.trendKg),
    )
}

/** Une pesée dans le système choisi ; la base garde des kilogrammes. */
@Composable
internal fun weightLabel(kilograms: Double, units: UnitSystem): String = when (units) {
    UnitSystem.METRIC -> stringResource(R.string.weight_kg, kilograms)
    UnitSystem.IMPERIAL -> stringResource(R.string.weight_pound, kilogramsToPounds(kilograms))
}

/** « lundi 10 août 2026 », dans la langue de l'appareil. */
internal fun LocalDate.longLabel(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
