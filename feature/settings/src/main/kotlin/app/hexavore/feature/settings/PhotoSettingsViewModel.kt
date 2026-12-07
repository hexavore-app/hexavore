package app.hexavore.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.diary.PhotoWeight
import app.hexavore.domain.usecase.ChoosePhotoKeeping
import app.hexavore.domain.usecase.ObservePhotoKeeping
import app.hexavore.domain.usecase.PurgeDishPhotos
import app.hexavore.domain.usecase.WeighDishPhotos
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Ce que l'écran des photos montre : le réglage, et ce que les fichiers pèsent. */
internal data class PhotoSettingsUiState(val keeping: Boolean = true, val weight: PhotoWeight = PhotoWeight.NOTHING)

/**
 * Garder les photos, et les effacer. Le poids est relu à l'ouverture et après chaque
 * effacement (un dossier ne notifie pas). Éteindre n'efface rien.
 */
@HiltViewModel
internal class PhotoSettingsViewModel @Inject constructor(
    observeKeeping: ObservePhotoKeeping,
    private val chooseKeeping: ChoosePhotoKeeping,
    private val weigh: WeighDishPhotos,
    private val purge: PurgeDishPhotos,
) : ViewModel() {
    private val weight = MutableStateFlow(PhotoWeight.NOTHING)

    val uiState: StateFlow<PhotoSettingsUiState> = observeKeeping()
        // Un fichier illisible retombe sur le defaut.
        .catch { emit(true) }
        .combine(weight) { keeping, weight -> PhotoSettingsUiState(keeping, weight) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
            initialValue = PhotoSettingsUiState(),
        )

    init {
        refresh()
    }

    fun onKeeping(keep: Boolean) {
        viewModelScope.launch { runCatching { chooseKeeping(keep) } }
    }

    /**
     * L'effacement confirmé. Le poids est recompté, pas remis à zéro : un effacement
     * partiel doit se voir.
     */
    fun onPurge() {
        viewModelScope.launch {
            runCatching { purge() }
            refresh()
        }
    }

    private fun refresh() {
        viewModelScope.launch { weight.value = weigh() }
    }
}

/** Assez pour traverser une rotation sans relire, trop peu pour ecouter un ecran quitte. */
private const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
