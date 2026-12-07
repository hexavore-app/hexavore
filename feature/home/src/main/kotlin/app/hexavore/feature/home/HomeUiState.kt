package app.hexavore.feature.home

import app.hexavore.domain.diary.DaySummary
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.PhotoFile

/** L'état de l'accueil, en un seul objet : chargement et contenu ne peuvent pas coexister. */
sealed interface HomeUiState {
    /** Premier rendu, avant la première émission du journal. */
    data object Loading : HomeUiState

    data class Content(
        val summary: DaySummary,
        /** Les photos de tous les plats. Vide sans lecture ou sans photos gardées. */
        val photos: Map<DishId, PhotoFile> = emptyMap(),
    ) : HomeUiState

    /** La lecture du journal a échoué : un seul geste, réessayer. Jamais une journée vide. */
    data object Error : HomeUiState
}
