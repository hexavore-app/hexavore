package app.hexavore.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.GrowthArt
import app.hexavore.core.designsystem.component.NewsCarousel
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.opening.OpeningAnswer
import app.hexavore.domain.opening.OpeningMessage
import app.hexavore.domain.opening.OpeningTip
import app.hexavore.domain.opening.STORE_LISTING
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Joker
import app.hexavore.domain.progress.Vitality

/**
 * Le message de cette ouverture, dans une boîte. Toucher à côté vaut « J'ai compris » ou
 * « Plus tard », jamais un refus définitif. L'accueil dit quand il paraît ; le domaine
 * décide.
 */
@Composable
internal fun OpeningMessageHost(onConfigureAi: () -> Unit, viewModel: OpeningMessageViewModel = hiltViewModel()) {
    LifecycleStartEffect(viewModel) {
        viewModel.onStarted()
        onStopOrDispose { viewModel.onStopped() }
    }

    val message by viewModel.message.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    when (val shown = message) {
        null -> Unit
        is OpeningMessage.Tip -> TipDialog(
            tip = shown.tip,
            onAnswer = viewModel::onAnswer,
            onGetKey = {
                viewModel.onAnswer(OpeningAnswer.SEEN)
                onConfigureAi()
            },
        )

        OpeningMessage.Rating -> RatingDialog(
            onStar = {
                viewModel.onAnswer(OpeningAnswer.RATED)
                // Sans navigateur ni Play Store, la boite se referme quand meme.
                runCatching { uriHandler.openUri(STORE_LISTING) }
            },
            onAnswer = viewModel::onAnswer,
        )

        is OpeningMessage.JokerUsed -> JokerDialog(
            days = shown.frozen.size,
            onSeen = { viewModel.onAnswer(OpeningAnswer.SEEN) },
        )

        is OpeningMessage.GrowthChoice -> GrowthChoiceDialog(stage = shown.stage, onAnswer = viewModel::onAnswer)

        is OpeningMessage.News -> NewsCarousel(
            novelties = shown.novelties,
            stage = shown.stage,
            // Personne n'a encore choisi : la girouette tient lieu du choix.
            chosen = null,
            onChoose = { kind -> viewModel.onPick(kind.answer) },
            onClose = { viewModel.onAnswer(OpeningAnswer.SEEN) },
        )
    }
}

/**
 * Ce qui pousse : les deux, à l'étape atteinte, et l'on touche celui qu'on veut. Refermer
 * garde l'arbre, qui est déjà là ; le choix se refait dans l'apparence.
 */
@Composable
private fun GrowthChoiceDialog(stage: Int, onAnswer: (OpeningAnswer) -> Unit) {
    AlertDialog(
        onDismissRequest = { onAnswer(OpeningAnswer.SEEN) },
        title = { Text(stringResource(R.string.opening_growth_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(stringResource(R.string.opening_growth_body))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    GrowthOption(
                        kind = GrowthKind.PLANT,
                        stage = stage,
                        label = stringResource(R.string.opening_growth_plant),
                        onClick = { onAnswer(OpeningAnswer.GROWTH_PLANT) },
                        modifier = Modifier.weight(1f),
                    )
                    GrowthOption(
                        kind = GrowthKind.CRYSTAL,
                        stage = stage,
                        label = stringResource(R.string.opening_growth_crystal),
                        onClick = { onAnswer(OpeningAnswer.GROWTH_CRYSTAL) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        // Les deux cartes sont les reponses : pas de bouton en plus.
        confirmButton = {},
    )
}

/** Une carte qui se touche : le dessin, et son nom dessous. */
@Composable
private fun GrowthOption(kind: GrowthKind, stage: Int, label: String, onClick: () -> Unit, modifier: Modifier) {
    OutlinedCard(onClick = onClick, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            GrowthArt(
                kind = kind,
                stage = stage,
                vitality = Vitality.FLOURISHING,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            )
            Text(text = label, style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** Les jokers ont tenu la série : une nouvelle, une seule issue. */
@Composable
private fun JokerDialog(days: Int, onSeen: () -> Unit) {
    AlertDialog(
        onDismissRequest = onSeen,
        title = { Text(stringResource(R.string.opening_joker_title)) },
        text = { Text(pluralStringResource(R.plurals.opening_joker_body, days, days, Joker.EARNED_EVERY)) },
        confirmButton = { TextButton(onClick = onSeen) { Text(stringResource(R.string.opening_tip_done)) } },
    )
}

/**
 * Une astuce et ses deux issues, empilées. « Ne plus afficher d'astuces » éteint un
 * interrupteur de l'écran des notifications. L'astuce de la clé gratuite mène au guide.
 */
@Composable
private fun TipDialog(tip: OpeningTip, onAnswer: (OpeningAnswer) -> Unit, onGetKey: () -> Unit) {
    val leadsToKey = tip == OpeningTip.FREE_KEY

    AlertDialog(
        onDismissRequest = { onAnswer(OpeningAnswer.SEEN) },
        title = { Text(stringResource(tip.titleRes)) },
        text = { Text(stringResource(tip.bodyRes)) },
        confirmButton = {
            if (leadsToKey) {
                TextButton(onClick = onGetKey) { Text(stringResource(R.string.opening_tip_get_key)) }
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { onAnswer(OpeningAnswer.SEEN) }) {
                        Text(stringResource(R.string.opening_tip_done))
                    }
                    TextButton(onClick = { onAnswer(OpeningAnswer.NO_MORE_TIPS) }) {
                        Text(stringResource(R.string.opening_tip_stop))
                    }
                }
            }
        },
        dismissButton = if (leadsToKey) {
            {
                TextButton(onClick = { onAnswer(OpeningAnswer.SEEN) }) { Text(stringResource(R.string.opening_later)) }
            }
        } else {
            null
        },
    )
}

/**
 * La demande d'avis : chaque étoile ouvre la même fiche du Play Store (trier les avis selon
 * l'étoile est contraire aux consignes de Google). Les autres réponses, empilées : « Plus
 * tard » reviendra, les deux autres non.
 */
@Composable
private fun RatingDialog(onStar: () -> Unit, onAnswer: (OpeningAnswer) -> Unit) {
    AlertDialog(
        onDismissRequest = { onAnswer(OpeningAnswer.LATER) },
        title = { Text(stringResource(R.string.opening_rating_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(stringResource(R.string.opening_rating_body))
                Stars(onStar)
                Text(
                    text = stringResource(R.string.opening_rating_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = { onAnswer(OpeningAnswer.LATER) }) { Text(stringResource(R.string.opening_later)) }
                TextButton(onClick = { onAnswer(OpeningAnswer.ALREADY_RATED) }) {
                    Text(stringResource(R.string.opening_rating_already))
                }
                TextButton(onClick = { onAnswer(OpeningAnswer.NEVER) }) {
                    Text(stringResource(R.string.opening_rating_never))
                }
            }
        },
    )
}

/** Cinq étoiles de même poids : chacune dit son rang au lecteur d'écran, et toutes ouvrent la fiche. */
@Composable
private fun Stars(onStar: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        for (rank in 1..STAR_COUNT) {
            IconButton(onClick = onStar) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = pluralStringResource(R.plurals.opening_rating_star, rank, rank, STAR_COUNT),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private const val STAR_COUNT = 5

/**
 * Le titre et la phrase de chaque astuce, sans `else` : une nouvelle astuce ne compile pas
 * sans ses textes.
 */
private val OpeningTip.titleRes: Int
    get() = when (this) {
        OpeningTip.FREE_KEY -> R.string.opening_tip_free_key_title
        OpeningTip.QUARTER_SOURCES -> R.string.opening_tip_quarter_title
        OpeningTip.PHOTO_NOTE -> R.string.opening_tip_photo_note_title
        OpeningTip.DISH_MENU -> R.string.opening_tip_dish_menu_title
        OpeningTip.FAVOURITES -> R.string.opening_tip_favourites_title
        OpeningTip.CATCH_UP -> R.string.opening_tip_catch_up_title
        OpeningTip.SWIPE_DAYS -> R.string.opening_tip_swipe_title
        OpeningTip.ESTIMATES -> R.string.opening_tip_estimates_title
        OpeningTip.ACCENTS -> R.string.opening_tip_accents_title
        OpeningTip.BARCODE_OFFLINE -> R.string.opening_tip_barcode_title
        OpeningTip.WEIGH_IN -> R.string.opening_tip_weigh_in_title
        OpeningTip.REMINDERS -> R.string.opening_tip_reminders_title
        OpeningTip.BACKUP -> R.string.opening_tip_backup_title
    }

private val OpeningTip.bodyRes: Int
    get() = when (this) {
        OpeningTip.FREE_KEY -> R.string.opening_tip_free_key_body
        OpeningTip.QUARTER_SOURCES -> R.string.opening_tip_quarter_body
        OpeningTip.PHOTO_NOTE -> R.string.opening_tip_photo_note_body
        OpeningTip.DISH_MENU -> R.string.opening_tip_dish_menu_body
        OpeningTip.FAVOURITES -> R.string.opening_tip_favourites_body
        OpeningTip.CATCH_UP -> R.string.opening_tip_catch_up_body
        OpeningTip.SWIPE_DAYS -> R.string.opening_tip_swipe_body
        OpeningTip.ESTIMATES -> R.string.opening_tip_estimates_body
        OpeningTip.ACCENTS -> R.string.opening_tip_accents_body
        OpeningTip.BARCODE_OFFLINE -> R.string.opening_tip_barcode_body
        OpeningTip.WEIGH_IN -> R.string.opening_tip_weigh_in_body
        OpeningTip.REMINDERS -> R.string.opening_tip_reminders_body
        OpeningTip.BACKUP -> R.string.opening_tip_backup_body
    }

/** La réponse qui règle cette sorte de ce qui pousse. */
private val GrowthKind.answer: OpeningAnswer
    get() = when (this) {
        GrowthKind.PLANT -> OpeningAnswer.GROWTH_PLANT
        GrowthKind.CRYSTAL -> OpeningAnswer.GROWTH_CRYSTAL
    }
