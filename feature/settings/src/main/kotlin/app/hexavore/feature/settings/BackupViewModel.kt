package app.hexavore.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.time.Clock
import app.hexavore.domain.tour.TourSettings
import app.hexavore.domain.usecase.EraseEverything
import app.hexavore.domain.usecase.ExportArchive
import app.hexavore.domain.usecase.RestoreArchive
import app.hexavore.domain.usecase.RestoreOutcome
import app.hexavore.domain.usecase.UndoRestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * Exporter, restaurer, tout effacer, avec des flux (ni `Uri` ni tableaux : une année de
 * photos ne tient pas en mémoire). Le journal est capturé avant l'ouverture du document.
 */
@HiltViewModel
internal class BackupViewModel @Inject constructor(
    private val exportArchive: ExportArchive,
    private val restoreArchive: RestoreArchive,
    private val undoRestore: UndoRestore,
    private val eraseEverything: EraseEverything,
    private val clock: Clock,
    private val tour: TourSettings,
) : ViewModel() {
    private val state = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = state.asStateFlow()

    init {
        viewModelScope.launch {
            val undoSince = undoSince()
            state.update { it.copy(undoSince = undoSince) }
        }
    }

    /** Le nom proposé au sélecteur, calculé sur l'horloge du domaine et non sur `now()`. */
    fun proposedName(): String = backupFileName(clock.today())

    /** Écrit l'archive dans le document que [open] ouvre, ou `null` s'il n'a pas pu l'être. */
    fun onExport(open: () -> OutputStream?) = working {
        // La capture d'abord ; les photos sont lues a l'ecriture.
        val pending = exportArchive()
        val sink = open() ?: return@working BackupMessage.ExportFailed
        runCatching { sink.use { pending.writeTo(it) } }
            .fold({ BackupMessage.Exported(it) }, { BackupMessage.ExportFailed })
    }

    fun onImport(open: () -> InputStream?) = working {
        // Un document qui ne s'ouvre pas se rattrape comme un fichier illisible.
        val source = open() ?: return@working BackupMessage.Unreadable
        when (val outcome = source.use { restoreArchive(it) }) {
            is RestoreOutcome.Restored -> {
                // Restaurer, c'est revenir : pas de visite guidee, ni ses plats d'exemple
                // meles au vrai journal. Un souvenir non ecrit ne gache pas la restauration.
                runCatching { tour.markSeen() }
                BackupMessage.Restored(outcome.entryCount)
            }
            is RestoreOutcome.TooRecent -> BackupMessage.TooRecent(outcome.formatVersion)
            RestoreOutcome.Unreadable -> BackupMessage.Unreadable
            RestoreOutcome.Failed -> BackupMessage.RestoreFailed
        }
    }

    /**
     * Remet le journal d'avant la dernière restauration.
     */
    fun onUndoRestore() = working {
        when (val outcome = undoRestore()) {
            is RestoreOutcome.Restored -> BackupMessage.Undone(outcome.entryCount)
            is RestoreOutcome.TooRecent -> BackupMessage.TooRecent(outcome.formatVersion)
            RestoreOutcome.Unreadable -> BackupMessage.Unreadable
            RestoreOutcome.Failed -> BackupMessage.RestoreFailed
        }
    }

    fun onErase() = working {
        eraseEverything()
        BackupMessage.Erased
    }

    /** Le compte rendu a été lu ; il ne doit pas réapparaître à la rotation de l'écran. */
    fun onMessageShown() = state.update { it.copy(message = null) }

    /**
     * Un seul travail à la fois ; un second geste, qui ne peut venir que d'une course, est
     * ignoré.
     */
    private fun working(block: suspend () -> BackupMessage) {
        if (state.value.busy) return
        state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val message = block()
            // Relue apres chaque geste.
            val undoSince = undoSince()
            state.update { it.copy(busy = false, message = message, undoSince = undoSince) }
        }
    }

    /** L'heure de la copie de sécurité, dans le fuseau de l'horloge du domaine. */
    private suspend fun undoSince(): LocalDateTime? = undoRestore.available()?.atZone(clock.zone())?.toLocalDateTime()
}
