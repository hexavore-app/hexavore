package app.hexavore.feature.scan

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.NeonButton
import app.hexavore.core.designsystem.component.ScrimSurface
import app.hexavore.core.designsystem.component.rememberHaptics
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Radius
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.FoodId
import app.hexavore.integration.scanner.BarcodeCamera
import kotlinx.coroutines.delay
import androidx.core.content.ContextCompat as AndroidPermissions

/**
 * Le scan : on vise, on attend, rien trouvé, ou caméra refusée. Chaque échec propose de
 * créer la fiche à la main avec son code. Seul [ScanViewModel] (et `SteadyBarcode`) se
 * teste sans appareil.
 */
@Composable
internal fun ScanRoute(
    onProduct: (FoodId) -> Unit,
    onCreateFood: (Barcode) -> Unit,
    onSearchByName: () -> Unit,
    onClose: () -> Unit,
    viewModel: ScanViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val resumeKey by viewModel.resumeKey.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val flash = NeonTheme.motion.scanFlashMillis

    // Le produit trouve fait quitter l'ecran : une navigation, pas un etat. L'eclair passe
    // d'abord.
    LaunchedEffect(state) {
        val found = state as? ScanUiState.Found ?: return@LaunchedEffect
        haptics.confirm()
        delay(flash.toLong())
        onProduct(found.food)
    }

    ScanScreen(
        state = state,
        resumeKey = resumeKey,
        actions = remember(viewModel, onCreateFood, onSearchByName, onClose) {
            ScanActions(
                onBarcode = viewModel::onBarcode,
                onFrame = viewModel::onFrame,
                onRetry = viewModel::onResume,
                onCreateFood = onCreateFood,
                onSearchByName = onSearchByName,
                onClose = onClose,
            )
        },
    )
}

/** Ce que l'écran de scan peut faire, réuni. */
@Immutable
internal data class ScanActions(
    val onBarcode: (Barcode) -> Unit,
    /** La trame sur laquelle le code a été lu, en JPEG. */
    val onFrame: (ByteArray) -> Unit,
    val onRetry: () -> Unit,
    val onCreateFood: (Barcode) -> Unit,
    val onSearchByName: () -> Unit,
    val onClose: () -> Unit,
)

@Composable
internal fun ScanScreen(state: ScanUiState, resumeKey: Int, actions: ScanActions) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            AndroidPermissions.checkSelfPermission(context, Manifest.permission.CAMERA) == PERMISSION_GRANTED,
        )
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }

    // Demandee a l'ouverture : sans camera, l'ecran n'a aucun contenu.
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    Box(Modifier.fillMaxSize()) {
        if (granted) {
            BarcodeCamera(
                onBarcode = actions.onBarcode,
                modifier = Modifier.fillMaxSize(),
                onFrame = actions.onFrame,
                resumeKey = resumeKey,
            )
            Viewfinder(
                state = state,
                onRetry = actions.onRetry,
                onCreateFood = actions.onCreateFood,
                onSearchByName = actions.onSearchByName,
            )
            // Un voile sous le bouton : un libelle pose sur un rayon eclaire ne se lit pas.
            ScrimSurface(modifier = Modifier.align(Alignment.TopStart).belowStatusBar(), shape = Radius.pill) {
                CloseButton(actions.onClose)
            }
        } else {
            PermissionRefused(onAsk = { context.openAppSettings() })
            // Pas de camera derriere, pas de voile.
            CloseButton(actions.onClose, Modifier.align(Alignment.TopStart).belowStatusBar())
        }
    }
}

@Composable
private fun CloseButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClose, modifier = modifier.testTag(ScanTestTags.CLOSE)) {
        Text(stringResource(R.string.scan_close))
    }
}

/**
 * Ce qui se pose sur l'aperçu, jamais à sa place. Après la lecture, l'aperçu est la trame
 * figée posée par `BarcodeCamera`, jusqu'à la reprise.
 */
@Composable
internal fun BoxScope.Viewfinder(
    state: ScanUiState,
    onRetry: () -> Unit,
    onCreateFood: (Barcode) -> Unit,
    onSearchByName: () -> Unit,
) {
    when (state) {
        ScanUiState.Scanning -> {
            SightLine()
            Hint(stringResource(R.string.scan_hint), Modifier.testTag(ScanTestTags.HINT))
        }
        ScanUiState.Looking -> Overlay(Modifier.testTag(ScanTestTags.LOOKING)) {
            CircularProgressIndicator()
            Text(stringResource(R.string.scan_looking), style = MaterialTheme.typography.bodyMedium)
        }

        is ScanUiState.Unknown -> Outcome(
            title = stringResource(R.string.scan_unknown_title),
            body = stringResource(R.string.scan_unknown_body, state.code.value),
            code = state.code,
            onRetry = onRetry,
            onCreateFood = onCreateFood,
            onSearchByName = onSearchByName,
        )

        is ScanUiState.Unreachable -> Outcome(
            title = stringResource(R.string.scan_offline_title),
            body = stringResource(R.string.scan_offline_body, state.code.value),
            code = state.code,
            onRetry = onRetry,
            onCreateFood = onCreateFood,
            onSearchByName = onSearchByName,
        )

        // Trouve : l'eclair, le temps que la route emmene ailleurs.
        is ScanUiState.Found -> FoundFlash()
    }
}

/**
 * Les trois issues quand le produit n'est pas là, « Créer cet aliment » d'abord : la fiche
 * gardera le code.
 */
@Composable
private fun BoxScope.Outcome(
    title: String,
    body: String,
    code: Barcode,
    onRetry: () -> Unit,
    onCreateFood: (Barcode) -> Unit,
    onSearchByName: () -> Unit,
) {
    Overlay(Modifier.testTag(ScanTestTags.OUTCOME)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Text(text = body, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        NeonButton(
            text = stringResource(R.string.scan_create),
            onClick = { onCreateFood(code) },
            modifier = Modifier.testTag(ScanTestTags.CREATE),
        )
        TextButton(onClick = onSearchByName, modifier = Modifier.testTag(ScanTestTags.SEARCH_BY_NAME)) {
            Text(stringResource(R.string.scan_search_by_name))
        }
        TextButton(onClick = onRetry, modifier = Modifier.testTag(ScanTestTags.RETRY)) {
            Text(stringResource(R.string.scan_retry))
        }
    }
}

@Composable
private fun PermissionRefused(onAsk: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().testTag(ScanTestTags.PERMISSION).safeDrawingPadding().padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.scan_permission_title), style = MaterialTheme.typography.titleMedium)
        Text(
            text = stringResource(R.string.scan_permission_body),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        NeonButton(text = stringResource(R.string.scan_permission_settings), onClick = onAsk)
    }
}

@Composable
private fun BoxScope.Hint(text: String, modifier: Modifier = Modifier) {
    ScrimSurface(
        modifier = modifier
            .align(Alignment.BottomCenter)
            .aboveNavigationBar()
            .padding(Spacing.lg),
        shape = RoundedCornerShape(Radius.field),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
        )
    }
}

@Composable
private fun BoxScope.Overlay(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    ScrimSurface(
        modifier = modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth(),
        // Coins hauts arrondis : une feuille posee sur l'image.
        shape = RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet),
    ) {
        // Le panneau descend sous la barre de geste ; son contenu s'arrete au-dessus.
        Column(
            modifier = Modifier.aboveNavigationBar().padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    }
}

/**
 * Une permission refusée deux fois ne se redemande plus : seuls les réglages de
 * l'application restent.
 */
private fun android.content.Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

private const val PERMISSION_GRANTED = android.content.pm.PackageManager.PERMISSION_GRANTED
