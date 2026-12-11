package app.hexavore.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import app.hexavore.core.designsystem.component.BarcodeGlyph
import app.hexavore.core.designsystem.component.SheetHandle
import app.hexavore.core.designsystem.theme.Spacing

/**
 * Les trois autres façons d'ajouter, sous le « + », chacune avec son nom et ce qu'elle
 * fait. Chaque entrée referme la feuille avant de naviguer : sinon elle revient au retour.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun AddMenu(actions: HomeActions, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = Spacing.lg),
        ) {
            SheetHandle(onClose = onDismiss)
            MenuEntry(
                title = stringResource(R.string.home_scan),
                subtitle = stringResource(R.string.home_scan_hint),
                tag = HomeTestTags.ADD_SCAN,
                onClick = {
                    onDismiss()
                    actions.onScan()
                },
            ) { BarcodeGlyph(contentDescription = "") }

            MenuEntry(
                title = stringResource(R.string.home_add_by_hand),
                subtitle = stringResource(R.string.home_add_by_hand_hint),
                tag = HomeTestTags.ADD_BY_HAND,
                onClick = {
                    onDismiss()
                    actions.onAddDish()
                },
            ) { Icon(imageVector = Icons.Filled.Search, contentDescription = null) }

            MenuEntry(
                title = stringResource(R.string.home_open_favorites),
                subtitle = stringResource(R.string.home_open_favorites_hint),
                tag = HomeTestTags.ADD_FAVORITES,
                onClick = {
                    onDismiss()
                    actions.onOpenFavorites()
                },
            ) { Icon(imageVector = Icons.Filled.Star, contentDescription = null) }
        }
    }
}

/** Une entrée : la ligne entière est la cible, et le lecteur d'écran n'entend qu'une phrase. */
@Composable
private fun MenuEntry(title: String, subtitle: String, tag: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.xl, vertical = Spacing.lg)
            .clearAndSetSemantics {
                contentDescription = "$title. $subtitle"
                role = Role.Button
            },
        horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Pas de clé : ce qui manque, et un bouton vers la section d'IA des réglages. */
@Composable
internal fun AiUnavailableDialog(onConfigure: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_ai_title)) },
        text = { Text(stringResource(R.string.home_ai_explanation)) },
        confirmButton = {
            TextButton(onClick = onConfigure, modifier = Modifier.testTag(HomeTestTags.AI_CONFIGURE)) {
                Text(stringResource(R.string.home_ai_configure))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.home_ai_later)) } },
    )
}
