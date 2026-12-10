package app.hexavore.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import app.hexavore.core.designsystem.R
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.centimetresToFeetAndInches
import app.hexavore.domain.profile.feetAndInchesToCentimetres
import app.hexavore.domain.profile.kilogramsToPounds
import app.hexavore.domain.profile.poundsToKilograms
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Le poids, saisi dans le système choisi et **rangé en métrique**. Partagé par le profil,
 * l'onboarding et le journal de poids.
 *
 * Le champ est non contrôlé : il ne rend une valeur qu'après une frappe, donc un profil
 * ouvert puis refermé garde son chiffre exact. [problem] dit sous le champ ce qui ne va
 * pas.
 */
@Composable
fun BodyWeightField(
    kilograms: Double?,
    units: UnitSystem,
    label: String,
    onKilograms: (Double?) -> Unit,
    modifier: Modifier = Modifier,
    problem: FieldProblem? = null,
) {
    val imperial = units == UnitSystem.IMPERIAL

    Checked(problem = problem, modifier = modifier) { flagged ->
        NumberField(
            value = kilograms?.let { if (imperial) kilogramsToPounds(it).rounded() else it },
            label = measureLabel(label, if (imperial) R.string.ds_unit_pound else R.string.ds_unit_kg),
            onValueChange = { saisi -> onKilograms(saisi?.let { if (imperial) poundsToKilograms(it) else it }) },
            modifier = Modifier,
            isError = flagged,
        )
    }
}

/** La taille : un champ en métrique, deux (pieds, pouces) en impérial. */
@Composable
fun HeightFields(
    centimetres: Double?,
    units: UnitSystem,
    label: String,
    onCentimetres: (Double?) -> Unit,
    modifier: Modifier = Modifier,
    problem: FieldProblem? = null,
) {
    Checked(problem = problem, modifier = modifier) { flagged ->
        if (units == UnitSystem.METRIC) {
            NumberField(
                value = centimetres,
                label = measureLabel(label, R.string.ds_unit_cm),
                onValueChange = onCentimetres,
                modifier = Modifier,
                isError = flagged,
            )
        } else {
            FeetAndInchesFields(centimetres, label, onCentimetres, flagged)
        }
    }
}

/** Les deux champs de l'impérial, qui se relisent ensemble. */
@Composable
private fun FeetAndInchesFields(
    centimetres: Double?,
    label: String,
    onCentimetres: (Double?) -> Unit,
    flagged: Boolean,
) {
    val taille = centimetres?.let { centimetresToFeetAndInches(it) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        NumberField(
            value = taille?.feet?.toDouble(),
            label = measureLabel(label, R.string.ds_unit_feet),
            onValueChange = { pieds -> onCentimetres(joined(pieds, taille?.inches?.toDouble())) },
            modifier = Modifier.weight(1f),
            isError = flagged,
        )
        NumberField(
            value = taille?.inches?.toDouble(),
            label = measureLabel(label, R.string.ds_unit_inches),
            onValueChange = { pouces -> onCentimetres(joined(taille?.feet?.toDouble(), pouces)) },
            modifier = Modifier.weight(1f),
            isError = flagged,
        )
    }
}

/**
 * Ce qu'un champ de mesure a à dire de sa valeur.
 *
 * @property settled `true` si aucune frappe de plus ne fera rentrer la valeur (« 999 ») :
 *   le message se dit aussitôt. Sinon (« 17 » avant « 175 »), il attend la sortie du champ.
 */
@Immutable
data class FieldProblem(val text: String, val settled: Boolean)

/**
 * Un champ et son problème, dit selon [FieldProblem.settled]. Le focus se lit sur la
 * colonne : passer des pieds aux pouces n'est pas quitter la taille.
 */
@Composable
private fun Checked(problem: FieldProblem?, modifier: Modifier, field: @Composable (flagged: Boolean) -> Unit) {
    var typing by remember { mutableStateOf(false) }
    val shown = problem?.takeIf { it.settled || !typing }

    Column(modifier = modifier.fillMaxWidth().onFocusChanged { typing = it.hasFocus }) {
        field(shown != null)
        shown?.let {
            Text(
                text = it.text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = Spacing.md, top = Spacing.xs),
            )
        }
    }
}

/** « Poids actuel » et « kg » deviennent « Poids actuel (kg) ». L'écran dit quoi, le composant dit en quoi. */
@Composable
private fun measureLabel(label: String, unitRes: Int): String =
    stringResource(R.string.ds_measure_label, label, stringResource(unitRes))

/** Les deux vides : `null`. Un seul vide vaut zéro (« 5 pieds »). */
private fun joined(feet: Double?, inches: Double?): Double? = when {
    feet == null && inches == null -> null
    else -> feetAndInchesToCentimetres(feet?.roundToInt() ?: 0, inches?.roundToInt() ?: 0)
}

/**
 * Un champ numérique qui refuse une frappe non numérique (nettoyer déplacerait le curseur).
 * Garde son texte à travers la mort du processus ([fieldText]) : « 64, » ne revient pas
 * « 64 ».
 */
@Composable
private fun NumberField(
    value: Double?,
    label: String,
    onValueChange: (Double?) -> Unit,
    modifier: Modifier,
    isError: Boolean,
) {
    var typed by rememberSaveable { mutableStateOf<String?>(null) }

    DraftTextField(
        initial = fieldText(typed, value),
        onValueChange = { text ->
            typed = text
            onValueChange(text.toDecimalOrNull())
        },
        label = label,
        keyboardType = KeyboardType.Decimal,
        accept = { it.isNumberField() },
        modifier = modifier.fillMaxWidth(),
        isError = isError,
    )
}

/** Un dixième d'unité : 0,1 lb pèse 45 g, ce qui est déjà sous le bruit d'une balance. */
private fun Double.rounded(): Double = (this * TENTHS).roundToInt() / TENTHS

/**
 * Le texte tapé s'il dit encore la valeur gardée, sinon la valeur dans la langue de
 * l'application. La valeur fait foi.
 */
fun fieldText(typed: String?, value: Double?, locale: Locale = Locale.getDefault()): String =
    if (typed != null && typed.toDecimalOrNull() == value) typed else value?.asDecimalText(locale = locale).orEmpty()

private const val TENTHS = 10.0
