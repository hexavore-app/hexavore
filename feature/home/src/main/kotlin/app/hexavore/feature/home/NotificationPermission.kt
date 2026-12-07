package app.hexavore.feature.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.reminder.ReminderSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * La permission de notifier, demandée une fois, pour qui n'a pas vu l'onboarding la poser.
 * Sans explication préalable. Sous Android 13, rien à demander, mais la demande est notée
 * faite, pour qu'une mise à jour du système ne la fasse pas surgir.
 */
@Composable
internal fun FirstRunNotificationRequest(viewModel: NotificationPermissionViewModel = hiltViewModel()) {
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    LaunchedEffect(pending) {
        if (!pending) return@LaunchedEffect
        viewModel.onAsked()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            request.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** Sait si la question reste à poser. `false` d'abord. */
@HiltViewModel
class NotificationPermissionViewModel @Inject constructor(private val settings: ReminderSettings) : ViewModel() {
    private val toAsk = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = toAsk.asStateFlow()

    init {
        viewModelScope.launch { toAsk.value = !settings.permissionAsked() }
    }

    /** Notée avant d'ouvrir la boîte : balayée sans réponse, elle a été posée. */
    fun onAsked() {
        toAsk.value = false
        viewModelScope.launch { settings.markPermissionAsked() }
    }
}
