package app.hexavore.feature.entry

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.CameraGlyph
import app.hexavore.core.designsystem.component.DishPhoto
import app.hexavore.core.designsystem.component.GalleryGlyph
import app.hexavore.core.designsystem.component.PhotoViewer
import app.hexavore.core.designsystem.component.PhotoViewerAction
import app.hexavore.core.designsystem.component.SheetHandle
import app.hexavore.core.designsystem.theme.Radius
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.diary.PhotoFile

/**
 * L'image du plat : la regarder, la remplacer, la retirer, en ajouter une.
 *
 * Appuyer sur l'image l'ouvre en grand, avec ses trois gestes dessous (pas d'icônes dans
 * une vignette de 132 dp, pas d'appui long invisible). Sans image, un cadre en pointillés
 * ouvre une feuille : prendre ou choisir. Rien n'est effacé avant l'enregistrement :
 * annuler rend le plat avec sa photo.
 */
@Composable
internal fun DraftPhoto(
    photo: PhotoFile?,
    /**
     * Combien de fois l'image a été choisie depuis l'ouverture. Le dépôt n'a qu'un
     * emplacement et [DishPhoto] mémorise le décodage par chemin : sans ce compteur, la
     * nouvelle photo ne s'afficherait pas.
     */
    revision: Int,
    onShoot: () -> Unit,
    onPick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var choosing by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf<Rect?>(null) }

    if (photo == null) {
        AddFrame(modifier) { choosing = true }
    } else {
        Thumbnail(photo, revision, modifier.onGloballyPositioned { origin = it.boundsInWindow() }) { viewing = true }
    }

    if (viewing && photo != null) {
        PhotoViewer(
            path = photo.path,
            contentDescription = stringResource(R.string.entry_photo_a11y),
            revision = revision,
            onDismiss = { viewing = false },
            origin = origin,
        ) {
            PhotoViewerAction(
                label = stringResource(R.string.entry_photo_shoot),
                onClick = {
                    viewing = false
                    onShoot()
                },
            ) { CameraGlyph(contentDescription = "") }
            PhotoViewerAction(
                label = stringResource(R.string.entry_photo_pick),
                onClick = {
                    viewing = false
                    onPick()
                },
            ) { GalleryGlyph(contentDescription = "") }
            PhotoViewerAction(
                label = stringResource(R.string.entry_photo_remove),
                destructive = true,
                onClick = {
                    viewing = false
                    onRemove()
                },
            ) { Icon(Icons.Filled.Delete, contentDescription = null) }
        }
    }

    if (choosing) {
        PhotoChoices(
            onDismiss = { choosing = false },
            onShoot = onShoot,
            onPick = onPick,
        )
    }
}

/** La photo, petite et carrée : un repère, le formulaire reste le sujet. */
@Composable
private fun Thumbnail(photo: PhotoFile, revision: Int, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .size(PhotoSize)
            .clip(RoundedCornerShape(Radius.card))
            // Le role est annonce a TalkBack.
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        DishPhoto(
            path = photo.path,
            revision = revision,
            contentDescription = stringResource(R.string.entry_photo_a11y),
            modifier = Modifier.size(PhotoSize),
        )
    }
}

/** Le cadre vide : des pointillés, un appareil photo, et ce qu'il propose. */
@Composable
private fun AddFrame(modifier: Modifier, onClick: () -> Unit) {
    val edge = MaterialTheme.colorScheme.outline

    Column(
        modifier = modifier
            .size(PhotoSize)
            .dashedFrame(edge)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Spacing.sm),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CameraGlyph(contentDescription = "")
        Text(
            text = stringResource(R.string.entry_photo_add),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.xs),
        )
    }
}

/**
 * Ajouter une image, dans une feuille du bas. Chaque choix referme la feuille avant
 * d'agir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoChoices(onDismiss: () -> Unit, onShoot: () -> Unit, onPick: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            SheetHandle(onClose = onDismiss)
            Choice(
                label = stringResource(R.string.entry_photo_shoot),
                onClick = {
                    onDismiss()
                    onShoot()
                },
            ) { CameraGlyph(contentDescription = "") }
            Choice(
                label = stringResource(R.string.entry_photo_pick),
                onClick = {
                    onDismiss()
                    onPick()
                },
            ) { GalleryGlyph(contentDescription = "") }
        }
    }
}

/** Une ligne de la feuille : son signe, son mot, et toute la largeur pour le doigt. */
@Composable
private fun Choice(label: String, onClick: () -> Unit, glyph: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.screenMargin, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        glyph()
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Le pointillé du cadre vide, redessiné ici plutôt que partagé. */
private fun Modifier.dashedFrame(color: Color): Modifier = drawBehind {
    val stroke = DashedStroke.toPx()
    val inset = stroke / 2f
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(Radius.card.toPx()),
        style = Stroke(
            width = stroke,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(DashOn.toPx(), DashOff.toPx())),
        ),
    )
}

/** Assez pour reconnaître le repas, assez peu pour que le formulaire reste le sujet. */
private val PhotoSize: Dp = 132.dp

private val DashedStroke: Dp = 1.5.dp
private val DashOn: Dp = 6.dp
private val DashOff: Dp = 4.dp
