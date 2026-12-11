package app.hexavore

import app.hexavore.domain.ai.AiCredentials
import app.hexavore.domain.backup.SnapshotStore
import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.profile.Profiles
import app.hexavore.domain.time.Clock
import app.hexavore.domain.tour.TourSettings
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Un point d'entrée Hilt sur le graphe réel, pour écrire un profil sans passer par les
 * écrans.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface JourneyGraph {
    fun profiles(): Profiles

    fun goals(): Goals

    fun ids(): IdGenerator

    fun clock(): Clock

    /** Pour poser une clé d'IA sans passer par l'écran des clés, qui a son propre test. */
    fun aiCredentials(): AiCredentials

    /** Pour vérifier qu'un repas analysé a bien été **écrit**, et pas seulement affiché. */
    fun diary(): DiaryRepository

    /**
     * Le souvenir du tour, pour prouver que « Passer » l'a écrit ([TourViewModel] se
     * souvient dans le processus).
     */
    fun tour(): TourSettings

    /** Tout ce que la sauvegarde emporte, pour comparer avant l'export et après l'import. */
    fun snapshots(): SnapshotStore
}
