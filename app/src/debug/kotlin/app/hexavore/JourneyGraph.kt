package app.hexavore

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

    /**
     * Le souvenir du tour, pour prouver que « Passer » l'a écrit ([TourViewModel] se
     * souvient dans le processus).
     */
    fun tour(): TourSettings
}
