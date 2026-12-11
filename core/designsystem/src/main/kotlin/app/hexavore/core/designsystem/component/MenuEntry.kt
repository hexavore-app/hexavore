package app.hexavore.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

/**
 * Le rôle d'une entrée de menu (`DropdownMenuItem`), que Material ne donne pas : TalkBack
 * lisait « Supprimer » sans dire qu'un toucher l'exécute.
 */
fun Modifier.menuEntry(): Modifier = semantics { role = Role.Button }
