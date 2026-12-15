package app.hexavore.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.MacroHexagon
import app.hexavore.core.designsystem.component.MacroQuarter
import app.hexavore.core.designsystem.component.rememberHaptics
import app.hexavore.core.designsystem.theme.Radius
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.nutrition.Macro
import app.hexavore.core.designsystem.R as DesignStrings

/**
 * **1. Accueil.** L'hexagone, le titre et la phrase centrés, puis l'avertissement dans une
 * carte pleine largeur. Les valeurs de la figure sont un échantillon.
 */
@Composable
internal fun WelcomeStep(answers: OnboardingAnswers, onAnswers: (OnboardingAnswers) -> Unit, onRestore: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.md),
    ) {
        MacroHexagon(quarters = SAMPLE_DAY)

        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.onboarding_welcome_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(R.string.onboarding_welcome_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        DisclaimerCard(
            accepted = answers.disclaimerAccepted,
            onAccepted = { onAnswers(answers.copy(disclaimerAccepted = it)) },
        )

        // Un nouveau telephone : retrouver son journal, sans tout remplir d'abord.
        TextButton(onClick = onRestore, modifier = Modifier.testTag(OnboardingTestTags.RESTORE)) {
            Text(stringResource(R.string.onboarding_restore))
        }
    }
}

/**
 * L'avertissement dans une carte qui se coche entière : TalkBack annonce une seule case,
 * avertissement compris. Cochée, le contour change de couleur et d'épaisseur.
 */
@Composable
private fun DisclaimerCard(accepted: Boolean, onAccepted: (Boolean) -> Unit) {
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(Radius.card)
    val ink = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = if (accepted) AcceptedEdge else RestingEdge,
                color = if (accepted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = shape,
            )
            .testTag(OnboardingTestTags.DISCLAIMER)
            .toggleable(value = accepted, role = Role.Checkbox) {
                haptics.tick()
                onAccepted(it)
            }
            .padding(Spacing.cardPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            // Muette : le paragraphe dit tout.
            Icon(imageVector = Icons.Filled.Info, contentDescription = null, tint = ink)
            Text(
                text = stringResource(DesignStrings.string.ds_medical_disclaimer),
                style = MaterialTheme.typography.bodyMedium,
                color = ink,
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // `onCheckedChange = null` : la carte porte le clic.
            Checkbox(checked = accepted, onCheckedChange = null)
            Text(
                text = stringResource(R.string.onboarding_disclaimer_accept),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** Le contour d'une carte au repos : assez pour la détacher du fond, pas plus. */
private val RestingEdge: Dp = 1.dp

/** Celui d'un accord donné : plus épais, pour que la carte entière le dise. */
private val AcceptedEdge: Dp = 2.dp

/** Une journée d'exemple, inégale, pour que la figure ressemble à des compteurs. */
private val SAMPLE_DAY = mapOf(
    Macro.CALORIES to MacroQuarter(0.61f),
    Macro.PROTEIN to MacroQuarter(0.78f),
    Macro.FIBER to MacroQuarter(0.34f),
    Macro.CARBS to MacroQuarter(0.72f),
    Macro.SUGARS to MacroQuarter(0.45f),
    Macro.FAT to MacroQuarter(0.55f),
)
