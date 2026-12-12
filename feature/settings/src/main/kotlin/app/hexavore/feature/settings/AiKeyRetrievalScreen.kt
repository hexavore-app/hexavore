package app.hexavore.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.NeonButton
import app.hexavore.core.designsystem.component.NeonButtonStyle
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.ai.AiProvider

/**
 * Comment obtenir une clé : un écran qui annonce la sortie de l'application, ce qu'il
 * faudra faire soi-même, combien de temps, et que c'est une seule fois. Des étapes courtes,
 * sans capture ni libellé de console dont on dépende.
 */
@Composable
internal fun AiKeyRetrievalRoute(provider: AiProvider, onClose: () -> Unit) {
    AiKeyRetrievalScreen(provider = provider, onClose = onClose)
}

@Composable
internal fun AiKeyRetrievalScreen(provider: AiProvider, onClose: () -> Unit) {
    val uriHandler = LocalUriHandler.current

    Scaffold(
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.ai_get_title),
                onClose = onClose,
                closeLabel = stringResource(R.string.ai_get_close),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        ) {
            LeavingNotice(provider)

            Steps(provider)

            Text(
                text = stringResource(R.string.ai_get_privacy, provider.displayName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Le bouton apres les explications. Il ouvre le site et referme l'ecran,
            // seulement si le site s'est ouvert : au retour, on tombe sur le champ ou
            // coller la cle.
            NeonButton(
                text = stringResource(R.string.ai_get_open, provider.displayName),
                onClick = { runCatching { uriHandler.openUri(provider.consoleUrl) }.onSuccess { onClose() } },
                modifier = Modifier.fillMaxWidth().testTag(SettingsTestTags.KEY_OPEN_SITE),
                style = NeonButtonStyle.FILLED,
            )

            NeonButton(
                text = stringResource(R.string.ai_get_back),
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().testTag(SettingsTestTags.KEY_BACK),
            )

            // De l'air sous le dernier bouton : il colle au bord bas et se manque.
            Spacer(modifier = Modifier.padding(bottom = Spacing.xl))
        }
    }
}

/**
 * Ce qui va se passer : une étape sur le site du fournisseur, puis le retour ici. Une
 * carte calme, pas une alerte : rien ne va mal, et un bandeau rouge faisait croire à une
 * erreur ou à un danger au moment où l'on voulait justement que la personne y aille.
 */
@Composable
private fun LeavingNotice(provider: AiProvider) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    // Le titre qui suit dit la meme chose.
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(NoticeIconSize),
                )
                Text(
                    text = stringResource(R.string.ai_get_warning_title, provider.displayName),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = Spacing.sm),
                )
            }
            Text(
                text = stringResource(R.string.ai_get_warning_body, provider.displayName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.ai_get_warning_once),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * Les quatre étapes. « Aucune carte bancaire » vient de [AiProvider.free] et disparaît avec
 * lui.
 */
@Composable
private fun Steps(provider: AiProvider) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                text = stringResource(R.string.ai_get_steps_title),
                style = MaterialTheme.typography.titleMedium,
            )
            // Les numeros viennent du rang.
            listOf(
                stringResource(R.string.ai_get_step_open, provider.displayName),
                if (provider.free) {
                    stringResource(R.string.ai_get_step_account_free)
                } else {
                    stringResource(R.string.ai_get_step_account)
                },
                stringResource(R.string.ai_get_step_create),
                stringResource(R.string.ai_get_step_paste),
            ).forEachIndexed { rang, texte -> Step(rang + 1, texte) }
            Text(
                text = stringResource(R.string.ai_get_step_copy_once),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Un numéro dans une pastille, et la phrase à côté. */
@Composable
private fun Step(number: Int, text: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .size(StepBadgeSize)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = Spacing.md),
        )
    }
}

private val NoticeIconSize: Dp = 28.dp

/** Assez pour qu'un chiffre y respire, assez peu pour que la phrase reste le sujet. */
private val StepBadgeSize: Dp = 28.dp
