package app.hexavore.core.uitesting

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.performSemanticsAction
import app.hexavore.core.designsystem.theme.NeonTheme

/** Le contenu sous le thème de l'application, sur son fond, en sombre comme par défaut. */
fun ComposeContentTestRule.setEcran(sombre: Boolean = true, content: @Composable () -> Unit) {
    setContent {
        NeonTheme(darkTheme = sombre) {
            Surface(color = MaterialTheme.colorScheme.background) { content() }
        }
    }
}

/** Les appels reçus par un rappel, pour juger qu'un geste l'a déclenché, et combien de fois. */
class Appels<T> {
    private val recus = mutableListOf<T>()

    val tous: List<T> get() = recus.toList()

    val dernier: T? get() = recus.lastOrNull()

    fun recoit(valeur: T) {
        recus += valeur
    }
}

/** Le décompte d'un rappel sans argument. */
class Compteur {
    var fois: Int = 0
        private set

    val rappel: () -> Unit = { fois++ }
}

/** La version d'Android que Robolectric simule pour les tests d'écrans. */
const val SDK_ROBOLECTRIC = 34

/** Un téléphone courant (Pixel 6) : sur l'écran par défaut de Robolectric, rien ne tient. */
const val TELEPHONE = "w411dp-h914dp-xxhdpi"

/**
 * Un appui par l'action que TalkBack déclenche, pour ce qui se pose en bas de fenêtre (une
 * barre d'actions, une feuille) ou passe dessous en défilant. Sous Robolectric, la fenêtre
 * n'a pas de barre de navigation : le toucher simulé n'arrive pas tout en bas, et
 * `performScrollTo` ne tient pas compte d'une barre qui flotte sur la liste. L'action suit
 * le même câblage.
 */
fun SemanticsNodeInteraction.activeEnBas(): SemanticsNodeInteraction = performSemanticsAction(SemanticsActions.OnClick)
