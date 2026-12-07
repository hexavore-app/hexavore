package app.hexavore.gallery

import androidx.lifecycle.ViewModel
import app.hexavore.domain.time.Clock
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject

/**
 * L'horloge de la galerie : une injection cassée se voit à l'ouverture. Une valeur simple,
 * rien n'est asynchrone.
 */
@HiltViewModel
class GalleryViewModel @Inject constructor(clock: Clock) : ViewModel() {
    /** Le jour courant, lu par le port et jamais par `LocalDate.now()`. */
    val today: LocalDate = clock.today()
}
