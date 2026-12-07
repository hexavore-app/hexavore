package app.hexavore.di

import app.hexavore.data.profile.RoomProfileStore
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.profile.Profiles
import app.hexavore.domain.profile.WeightLog
import app.hexavore.domain.usecase.ChooseUnitSystem
import app.hexavore.domain.usecase.ObserveHeight
import app.hexavore.domain.usecase.ObserveUnitSystem
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Le profil, le poids et les objectifs : trois ports, un adaptateur. */
@Module
@InstallIn(SingletonComponent::class)
object ProfileModule {
    @Provides
    fun profiles(store: RoomProfileStore): Profiles = store

    @Provides
    fun weightLog(store: RoomProfileStore): WeightLog = store

    @Provides
    fun goals(store: RoomProfileStore): Goals = store

    /** Le systeme d'unites : une colonne du profil, qui voyage dans la sauvegarde. */
    @Provides
    fun observeUnitSystem(profiles: Profiles): ObserveUnitSystem = ObserveUnitSystem(profiles)

    @Provides
    fun chooseUnitSystem(profiles: Profiles): ChooseUnitSystem = ChooseUnitSystem(profiles)

    /** La taille, sur laquelle le journal juge une pesee avant de l ecrire. */
    @Provides
    fun observeHeight(profiles: Profiles): ObserveHeight = ObserveHeight(profiles)
}
