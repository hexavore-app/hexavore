package app.hexavore

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.hexavore.core.media.sweepCapturePhotos
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.language.LanguageSettings
import app.hexavore.domain.reminder.PostedReminders
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.ProgressReminders
import app.hexavore.domain.usecase.RescheduleReminders
import app.hexavore.domain.usecase.SweepDishPhotos
import app.hexavore.integration.reports.FileCrashReports
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Racine du graphe d'injection : chaque module lie ses adaptateurs, `:app` assemble. */
@HiltAndroidApp
class HexavoreApplication :
    Application(),
    Configuration.Provider {
    @Inject
    lateinit var dispatchers: DispatcherProvider

    @Inject
    lateinit var sweepPhotos: SweepDishPhotos

    @Inject
    lateinit var languages: LanguageSettings

    @Inject
    lateinit var reschedule: RescheduleReminders

    @Inject
    lateinit var progressReminders: ProgressReminders

    @Inject
    lateinit var posted: PostedReminders

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var crashes: FileCrashReports

    // L'instant du lancement, pour epargner la prise recente au balayage.
    @Inject
    lateinit var clock: Clock

    /**
     * La fabrique de travailleurs : sans elle, un `@HiltWorker` échoue faute de
     * dépendances.
     */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    /**
     * Écrit la trace du prochain plantage, puis rappelle le gestionnaire précédent : c'est
     * lui qui termine le processus. Posé avant tout le reste.
     */
    private fun catchCrashes() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            crashes.record(thread, error)
            previous?.uncaughtException(thread, error)
        }
    }

    /**
     * La langue est appliquée tout de suite, avant que la première activité résolve ses
     * ressources. Les balayages partent hors du fil principal : le cache de capture (sauf
     * la prise récente, qu'on vient peut-être rendre) et les photos de plats disparus.
     */
    override fun onCreate() {
        super.onCreate()
        catchCrashes()
        languages.restore()
        CoroutineScope(SupervisorJob() + dispatchers.io).launch {
            sweepCapturePhotos(this@HexavoreApplication, clock.now())
            sweepPhotos()
            // Les rappels se reposent a chaque lancement (un travail tue avant son heure ne
            // se replanifie pas). `REPLACE` rend cela gratuit.
            runCatching { reschedule() }
            // Base silencieuse : après la mise à jour, l'étape actuelle n'est pas annoncée.
            runCatching { progressReminders.settleBaseline() }
            // Ouvrir l'application rend caducs les rappels affiches.
            runCatching { posted.clear() }
        }
    }
}
