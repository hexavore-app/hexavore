package app.hexavore.feature.onboarding

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.component.NeonChip
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.profile.WeeklySessions

/** Le nombre de séances, en pastilles sur une ligne. La dernière vaut « 5 et plus ». */
@Composable
internal fun SessionPicker(selected: WeeklySessions, onPick: (WeeklySessions) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        SESSION_CHOICES.forEach { count ->
            val label = if (count == WeeklySessions.MAX_SESSIONS) {
                stringResource(R.string.onboarding_sessions_max, count)
            } else {
                count.toString()
            }
            NeonChip(
                label = label,
                selected = count == selected.count,
                onClick = { onPick(WeeklySessions(count)) },
            )
        }
    }
}

/** Les six reponses possibles, listees une fois : une plage parcourue est une boucle deguisee. */
private val SESSION_CHOICES = (0..WeeklySessions.MAX_SESSIONS).toList()
