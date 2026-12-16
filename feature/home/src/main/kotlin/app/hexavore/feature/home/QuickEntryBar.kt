package app.hexavore.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.CameraGlyph
import app.hexavore.core.designsystem.component.DraftTextField
import app.hexavore.core.designsystem.component.SlowAnalysisNote
import app.hexavore.core.designsystem.component.aiErrorMessage
import app.hexavore.core.designsystem.theme.Radius
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.feature.home.tour.TourAnchors
import app.hexavore.feature.home.tour.TourTarget
import app.hexavore.feature.home.tour.tourAnchorOrNot

/**
 * La barre d'ajout, en bas, sur toute la largeur. Par ordre de fréquence : le champ où l'on
 * écrit son repas, l'appareil photo, puis le « + » (scanner, chercher, rejouer un favori).
 * Le `Scaffold` lui réserve sa place.
 */
@Composable
internal fun QuickEntryBar(
    actions: HomeActions,
    aiConfigured: Boolean?,
    entry: QuickEntry,
    anchors: TourAnchors? = null,
) {
    val state = entry.state
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var explaining by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }

    // Le numero qui reconstruit le champ, donc le vide, a un envoi reussi seulement : un
    // echec garde la phrase.
    var round by rememberSaveable { mutableIntStateOf(0) }
    val keyboard = LocalSoftwareKeyboardController.current

    val focus = remember { FocusRequester() }
    // Demandee par un rappel : le champ prend la main, ou le menu s'ouvre sans cle.
    LaunchedEffect(entry.request.pending, aiConfigured) {
        if (!entry.request.pending || aiConfigured == null) return@LaunchedEffect
        if (aiConfigured) {
            runCatching { focus.requestFocus() }
            keyboard?.show()
        } else {
            menuOpen = true
        }
        entry.request.handled()
    }

    LaunchedEffect(state.proposed) {
        if (!state.proposed) return@LaunchedEffect
        text = ""
        round++
    }

    EntryLayers(
        actions = actions,
        menuOpen = menuOpen,
        explaining = explaining,
        onCloseMenu = { menuOpen = false },
        onStopExplaining = { explaining = false },
    )
    val onMore = { menuOpen = true }

    BarSurface {
        Analysis(state, entry.onCancel)
        Failure(state, entry.onDismissError, actions.onAddDish)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FieldSlot(
                aiConfigured = aiConfigured,
                round = round,
                text = text,
                analysing = state.analysing,
                onValueChange = { text = it },
                onSend = {
                    keyboard?.hide()
                    entry.onSend(text)
                },
                onExplain = { explaining = true },
                focus = focus,
                // Les ancres du tour guide.
                modifier = Modifier.weight(1f).tourAnchorOrNot(anchors, TourTarget.FIELD),
            )
            Box(modifier = Modifier.tourAnchorOrNot(anchors, TourTarget.CAMERA)) {
                ShootAction(aiConfigured = aiConfigured, onShoot = actions.onShoot, onExplain = { explaining = true })
            }
            Box(modifier = Modifier.tourAnchorOrNot(anchors, TourTarget.MORE)) {
                BarAction(onClick = onMore, available = true, tag = HomeTestTags.MORE) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = stringResource(R.string.home_more_ways))
                }
            }
        }
    }
}

/**
 * Le contenant de la barre. Il ignore le clavier (la fenêtre se rétrécit d'elle-même) et ne
 * réserve que la barre de navigation, moins le clavier.
 */
@Composable
private fun BarSurface(content: @Composable ColumnScope.() -> Unit) {
    // La barre de navigation lue brute : `windowInsetsPadding` tient compte de ce que les
    // parents ont consomme et rendait une hauteur de clavier de trop.
    val densite = LocalDensity.current
    val marge = with(densite) { WindowInsets.navigationBars.getBottom(densite).toDp() }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        // Carree en bas, arrondie en haut.
        shape = RoundedCornerShape(topStart = Radius.card, topEnd = Radius.card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = marge)
                .padding(horizontal = Spacing.md, vertical = Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            content = content,
        )
    }
}

/**
 * Ce qui se pose par-dessus la barre : la feuille du « + » et l'explication, qui se referme
 * avant d'emmener.
 */
@Composable
private fun EntryLayers(
    actions: HomeActions,
    menuOpen: Boolean,
    explaining: Boolean,
    onCloseMenu: () -> Unit,
    onStopExplaining: () -> Unit,
) {
    if (menuOpen) AddMenu(actions = actions, onDismiss = onCloseMenu)
    if (explaining) {
        AiUnavailableDialog(
            onConfigure = {
                onStopExplaining()
                actions.onConfigureAi()
            },
            onDismiss = onStopExplaining,
        )
    }
}

/**
 * Le champ, reconstruit à chaque envoi réussi pour se vider (il tient son texte), ou celui
 * qui explique.
 */
@Composable
private fun FieldSlot(
    aiConfigured: Boolean?,
    round: Int,
    text: String,
    analysing: Boolean,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onExplain: () -> Unit,
    focus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        // `== false` : tant qu'on ne sait pas, le champ normal.
        if (aiConfigured == false) {
            LockedField(onClick = onExplain)
        } else {
            key(round) {
                MealField(
                    initial = text,
                    analysing = analysing,
                    onValueChange = onValueChange,
                    onSend = onSend,
                    focus = focus,
                )
            }
        }
    }
}

/**
 * L'appareil photo, et sans clé : éteint, avec un cadenas (la couleur ne porte jamais seule
 * l'information).
 */
@Composable
private fun ShootAction(aiConfigured: Boolean?, onShoot: () -> Unit, onExplain: () -> Unit) {
    // Inconnu vaut disponible.
    val verrouille = aiConfigured == false

    BarAction(
        onClick = { if (verrouille) onExplain() else onShoot() },
        available = !verrouille,
        tag = HomeTestTags.SHOOT,
    ) {
        CameraGlyph(contentDescription = stringResource(R.string.home_shoot))
        if (verrouille) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                modifier = Modifier.size(LockedMark),
            )
        }
    }
}

/** Le champ et la touche « envoyer » du clavier, doublée d'un bouton. */
@Composable
private fun MealField(
    initial: String,
    analysing: Boolean,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    focus: FocusRequester,
) {
    var written by rememberSaveable { mutableStateOf(initial) }

    DraftTextField(
        initial = initial,
        onValueChange = {
            written = it
            onValueChange(it)
        },
        label = stringResource(R.string.home_describe_label),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        // Une ligne au repos, quatre au plus.
        maxLines = TEXT_LINES,
        imeAction = ImeAction.Send,
        onImeAction = onSend,
        // Compact : une invite, et 48 dp.
        compact = true,
        trailingIcon = {
            // Rien tant qu'il n'y a rien a envoyer.
            if (written.isNotBlank() && !analysing) {
                IconButton(onClick = onSend) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.home_send_description),
                    )
                }
            }
        },
    )
}

/**
 * Le champ sans clé d'IA : une invitation, pas une alarme. Il se touche et explique ce qui
 * manque ; le lecteur d'écran l'annonce indisponible.
 */
@Composable
private fun LockedField(onClick: () -> Unit) {
    val unavailable = stringResource(R.string.home_analyse_unavailable)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = FieldHeight)
            .clip(RoundedCornerShape(Radius.field))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(LockedBorder, MaterialTheme.colorScheme.primary, RoundedCornerShape(Radius.field))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = unavailable }
            .padding(horizontal = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Le cadenas double le contour.
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.home_describe_locked),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Un bouton de la barre, toujours tapable : plein quand il sert, éteint et marqué sans clé. */
@Composable
private fun BarAction(onClick: () -> Unit, available: Boolean, tag: String, content: @Composable () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(ActionSize).testTag(tag),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (available) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            },
            contentColor = if (available) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        ),
        content = { content() },
    )
}

/**
 * L'attente d'une phrase envoyée, sur une ligne au-dessus du champ : la journée reste
 * visible. L'annulation coupe la requête.
 */
@Composable
private fun Analysis(state: QuickEntryUiState, onCancel: () -> Unit) {
    if (!state.analysing) return

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(SpinnerSize))
        Text(
            // Le meme emplacement pour les trois phrases d'attente.
            text = stringResource(
                when {
                    state.estimating -> R.string.home_analysing_estimating
                    state.retrying -> R.string.home_analysing_busy
                    else -> R.string.home_analysing
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onCancel) { Text(stringResource(R.string.home_analyse_cancel)) }
    }
    // La meme note que l'ecran d'IA, sous la ligne d'attente.
    state.slow?.let { SlowAnalysisNote(it) }
}

/** L'échec : la phrase reste dans le champ, et la recherche est proposée. */
@Composable
private fun Failure(state: QuickEntryUiState, onDismiss: () -> Unit, onManual: () -> Unit) {
    val error = state.error ?: return

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = aiErrorMessage(error),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = {
                onDismiss()
                onManual()
            },
        ) {
            Text(stringResource(R.string.home_analyse_manual))
        }
    }
}

/** 48 dp, la cible tactile minimale : la barre est toujours à l'écran. */
private val ActionSize: Dp = 48.dp

/** La hauteur du champ compact : le faux champ a la même, pour que la barre ne saute pas. */
private val FieldHeight: Dp = 48.dp

/** Le contour du champ verrouille : assez epais pour se voir, assez fin pour n'etre pas une alarme. */
private val LockedBorder: Dp = 1.dp

/** Le cadenas pose sur le glyphe de l'appareil photo. */
private val LockedMark: Dp = 14.dp

/** Assez pour une phrase de repas, pas assez pour manger l'écran. */
private const val TEXT_LINES = 4

/** Plus petit que le standard : il partage une ligne avec du texte, pas un écran. */
private val SpinnerSize: Dp = 18.dp
