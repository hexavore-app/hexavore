package app.hexavore

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.hexavore.core.designsystem.component.ScreenFrame
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.edgeToEdgeFollowing
import app.hexavore.core.designsystem.theme.systemIsDark
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.integration.reminders.ReminderIntents
import app.hexavore.integration.reminders.ReminderTap
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * L'unique activité. Le thème se lit ici, autour de tout. `AppCompatActivity` pour la
 * langue : sous Android 13, `setApplicationLocales` ne s'applique qu'à travers son délégué.
 * La langue est posée plus tôt, par [HexavoreApplication].
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val theme: ThemeViewModel by viewModels()

    @Inject
    lateinit var reminders: ReminderJournal

    /** Le bouton d'un rappel touché, en attente que la navigation s'en charge. */
    private val reminderTap = MutableStateFlow<ReminderTap?>(null)

    // `testTagsAsResourceId` est encore marque experimental.
    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Recreee (rotation, processus tue), elle a deja ete comptee.
        if (savedInstanceState == null) noteTouchedReminder(intent)
        // Avant la premiere image, le mode du systeme, celui du theme de fenetre.
        edgeToEdgeFollowing(darkTheme = systemIsDark())
        setContent {
            val mode by theme.mode.collectAsStateWithLifecycle()
            val tap by reminderTap.collectAsStateWithLifecycle()

            // « Suivre le systeme » est decide par le domaine.
            val dark = mode.isDark(isSystemInDarkTheme())

            // Les icones des barres suivent ce theme-ci.
            DisposableEffect(dark) {
                edgeToEdgeFollowing(dark)
                onDispose { }
            }

            NeonTheme(darkTheme = dark) {
                // L'encoche et la barre de navigation laterale, une fois pour tous.
                ScreenFrame {
                    // Les `testTag` deviennent des identifiants : UiAutomator les voit aussi.
                    Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
                        HexavoreNavHost(reminderTap = tap, onReminderTapHandled = { reminderTap.value = null })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        noteTouchedReminder(intent)
    }

    /**
     * Un rappel touché n'est pas ignoré : le journal le sait, et il ne se fera pas plus rare.
     * Son bouton passe à la navigation, et sa notification se retire.
     */
    private fun noteTouchedReminder(intent: Intent?) {
        val tap = ReminderIntents.touched(intent) ?: return
        ReminderIntents.dismiss(this, tap.reminder)
        lifecycleScope.launch { reminders.opened(tap.reminder) }
        reminderTap.value = tap
    }
}
