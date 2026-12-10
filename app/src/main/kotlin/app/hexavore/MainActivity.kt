package app.hexavore

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.ScreenFrame
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.edgeToEdgeFollowing
import app.hexavore.core.designsystem.theme.systemIsDark
import dagger.hilt.android.AndroidEntryPoint

/**
 * L'unique activité. Le thème se lit ici, autour de tout. `AppCompatActivity` pour la
 * langue : sous Android 13, `setApplicationLocales` ne s'applique qu'à travers son délégué.
 * La langue est posée plus tôt, par [HexavoreApplication].
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val theme: ThemeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Avant la premiere image, le mode du systeme, celui du theme de fenetre.
        edgeToEdgeFollowing(darkTheme = systemIsDark())
        setContent {
            val mode by theme.mode.collectAsStateWithLifecycle()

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
                    HexavoreNavHost()
                }
            }
        }
    }
}
