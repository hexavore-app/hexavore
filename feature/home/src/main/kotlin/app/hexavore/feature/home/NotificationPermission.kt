package app.hexavore.feature.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.hexavore.core.designsystem.component.NotificationRationaleDialog
import app.hexavore.domain.reminder.ReminderSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * La permission de notifier, demandée une fois, pour qui n'a pas vu l'onboarding la poser
 * (un nouveau téléphone restauré, une mise à jour). La même explication que l'onboarding
 * d'abord, puis la boîte d'Android. Sous Android 13, ou déjà accordée, rien à demander, mais
 * la demande est notée faite, pour qu'une mise à jour du système ne la fasse pas surgir.
 */
@Composable
internal fun FirstRunNotificationRequest(viewModel: NotificationPermissionViewModel = hiltViewModel()) {
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val context = LocalContext.current
    val toExplain = pending &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

    LaunchedEffect(pending, toExplain) {
        if (pending && !toExplain) viewModel.onAsked()
    }

    if (toExplain) {
        NotificationRationaleDialog(
            onAccept = {
                viewModel.onAsked()
                request.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            onDecline = viewModel::onAsked,
            // Balayee sans reponse, elle a ete posee.
            onDismiss = viewModel::onAsked,
        )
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
