package app.hexavore.core.common.di

import app.hexavore.core.common.ai.PendingKeyAcceptance
import app.hexavore.core.common.ai.RecentExchanges
import app.hexavore.core.common.concurrency.DefaultDispatcherProvider
import app.hexavore.core.common.diary.CurrentSelectedDay
import app.hexavore.core.common.diary.PendingNewDishNews
import app.hexavore.core.common.identity.UuidGenerator
import app.hexavore.core.common.language.SystemLocales
import app.hexavore.core.common.time.SystemClock
import app.hexavore.domain.ai.AiExchangeLog
import app.hexavore.domain.ai.KeyAcceptance
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.diary.NewDishNews
import app.hexavore.domain.diary.SelectedDay
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.language.SystemLanguages
import app.hexavore.domain.time.Clock
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Les ports de plateforme et les états d'application en mémoire (jour regardé, échanges,
 * clé acceptée), sans stockage. Un test remplace ce module entier.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class CommonModule {
    @Binds
    @Singleton
    abstract fun clock(implementation: SystemClock): Clock

    @Binds
    abstract fun selectedDay(implementation: CurrentSelectedDay): SelectedDay

    /**
     * En mémoire seulement : un journal de mise au point qui survit à la session n'est
     * jamais effacé.
     */
    @Binds
    @Singleton
    abstract fun exchangeLog(implementation: RecentExchanges): AiExchangeLog

    /** Singleton : la nouvelle survit à l'écran qui l'écrit et se referme aussitôt. */
    @Binds
    @Singleton
    abstract fun keyAcceptance(implementation: PendingKeyAcceptance): KeyAcceptance

    /** Singleton, pour la même raison : l'écran de validation se referme aussitôt écrit. */
    @Binds
    @Singleton
    abstract fun newDishNews(implementation: PendingNewDishNews): NewDishNews

    @Binds
    @Singleton
    abstract fun systemLanguages(implementation: SystemLocales): SystemLanguages

    @Binds
    @Singleton
    abstract fun dispatcherProvider(implementation: DefaultDispatcherProvider): DispatcherProvider

    @Binds
    @Singleton
    abstract fun idGenerator(implementation: UuidGenerator): IdGenerator
}
