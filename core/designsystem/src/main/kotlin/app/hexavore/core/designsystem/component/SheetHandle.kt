package app.hexavore.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import app.hexavore.core.designsystem.R

/**
 * La poignée d'une feuille, posée en tête de son contenu avec `dragHandle = null`. Celle de
 * Material se ferme au toucher sans rôle : TalkBack ne disait pas que c'est un bouton.
 * Même dessin ; la feuille se glisse toujours par n'importe où.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetHandle(onClose: () -> Unit) {
    val fermer = stringResource(R.string.ds_sheet_close)
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(role = Role.Button, onClick = onClose)
                .clearAndSetSemantics { contentDescription = fermer },
            contentAlignment = Alignment.Center,
        ) {
            BottomSheetDefaults.DragHandle()
        }
    }
}
