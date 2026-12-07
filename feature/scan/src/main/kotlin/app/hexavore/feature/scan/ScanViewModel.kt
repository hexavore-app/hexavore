package app.hexavore.feature.scan

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.ProductLookup
import app.hexavore.domain.usecase.LookupBarcode
import app.hexavore.domain.usecase.StageDishPhoto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Ce que le scan montre. La permission n'y est pas : elle demanderait un `Context`. */
@Immutable
internal sealed interface ScanUiState {
    /** L'aperçu tourne, rien n'a encore été lu. */
    data object Scanning : ScanUiState

    /**
     * Le code est lu, on cherche. L'aperçu se fige sur la trame lue, en surimpression, sans
     * dialogue.
     */
    data object Looking : ScanUiState

    /** Trouvé. L'écran se referme sur la validation ; c'est la route qui l'emmène. */
    data class Found(val food: FoodId) : ScanUiState

    /** Open Food Facts a répondu et ne connaît pas ce code. */
    data class Unknown(val code: Barcode) : ScanUiState

    /** On n'a pas pu demander. Distinct d'[Unknown], qui affirme une absence. */
    data class Unreachable(val code: Barcode) : ScanUiState
}

/**
 * Le scan entre la caméra et le catalogue : il reçoit un [Barcode] confirmé, et le cas
 * d'usage décide de l'ordre (catalogue, puis service). Testable sur la JVM.
 */
@HiltViewModel
internal class ScanViewModel @Inject constructor(
    private val lookupBarcode: LookupBarcode,
    private val stagePhoto: StageDishPhoto,
) : ViewModel() {
    private val state = MutableStateFlow<ScanUiState>(ScanUiState.Scanning)
    val uiState: StateFlow<ScanUiState> = state.asStateFlow()

    /**
     * Un compteur qui rouvre la lecture : un booléen remis à la même valeur ne relancerait
     * rien, et le même produit ne se rescannerait pas.
     */
    private val resumes = MutableStateFlow(0)
    val resumeKey: StateFlow<Int> = resumes.asStateFlow()

    /**
     * Un code confirmé par deux lectures. Ignoré si une recherche est en cours ou finie :
     * la garde tient même si le décodeur change.
     */
    fun onBarcode(code: Barcode) {
        if (state.value != ScanUiState.Scanning) return

        state.value = ScanUiState.Looking
        viewModelScope.launch {
            state.value = when (val found = runCatching { lookupBarcode(code) }.getOrNull()) {
                is ProductLookup.Found -> ScanUiState.Found(found.food.id)
                ProductLookup.Unknown -> ScanUiState.Unknown(code)
                // `null` (catalogue illisible) aboutit ici : creer la fiche reste le geste
                // utile.
                else -> ScanUiState.Unreachable(code)
            }
        }
    }

    /** La trame lue, en JPEG (testable sur la JVM). Le dépôt décide de la garder. */
    fun onFrame(jpeg: ByteArray) {
        viewModelScope.launch { runCatching { stagePhoto(jpeg) } }
    }

    /** Après que l'écran a fini avec un code : on revise. */
    fun onResume() {
        state.value = ScanUiState.Scanning
        resumes.value += 1
    }
}
