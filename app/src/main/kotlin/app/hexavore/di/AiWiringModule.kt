package app.hexavore.di

import android.util.Log
import app.hexavore.BuildConfig
import app.hexavore.domain.ai.FoodRecognizer
import app.hexavore.domain.ai.InMemoryPendingProposal
import app.hexavore.domain.ai.PendingProposal
import app.hexavore.domain.usecase.AnalyseMeal
import app.hexavore.domain.usecase.ResolveRecognition
import app.hexavore.domain.usecase.ReviseMeal
import app.hexavore.domain.usecase.StageDishPhoto
import app.hexavore.integration.ai.NetworkLog
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Ce que l'IA attend de l'application, et qu'aucun module ne sait seul. */
@Module
@InstallIn(SingletonComponent::class)
internal object AiWiringModule {
    /**
     * Le dépôt d'une proposition, en un seul exemplaire : deux dépôts, et la validation
     * lirait le vide.
     */
    @Provides
    @Singleton
    fun pendingProposal(): PendingProposal = InMemoryPendingProposal()

    /** L'analyse, partagée par l'écran d'IA et la barre du bas. */
    @Provides
    fun analyseMeal(
        recognizer: FoodRecognizer,
        pending: PendingProposal,
        stagePhoto: StageDishPhoto,
        resolve: ResolveRecognition,
    ): AnalyseMeal = AnalyseMeal(recognizer, pending, stagePhoto, resolve)

    /** La reprise d'une proposition, depuis l'écran de validation. */
    @Provides
    fun reviseMeal(recognizer: FoodRecognizer, resolve: ResolveRecognition): ReviseMeal =
        ReviseMeal(recognizer, resolve)

    /** Le journal réseau, en `debug` seulement ; une release reçoit `NetworkLog.Silent`. */
    @Provides
    @Singleton
    fun networkLog(): NetworkLog = if (BuildConfig.DEBUG) NetworkLog { Log.d(NETWORK_TAG, it) } else NetworkLog.Silent
}

private const val NETWORK_TAG = "HexavoreNet"
