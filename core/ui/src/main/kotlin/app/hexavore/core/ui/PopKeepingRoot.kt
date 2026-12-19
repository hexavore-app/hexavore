package app.hexavore.core.ui

import androidx.navigation.NavController

/**
 * Ferme l'écran courant sans jamais retirer la racine. `popBackStack()` sans argument la retire
 * quand elle est seule, et l'écran reste vide : un second appui pendant la sortie d'un écran y mène.
 */
fun NavController.popKeepingRoot(): Boolean = previousBackStackEntry != null && popBackStack()
