package app.hexavore.core.designsystem.theme

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import androidx.core.view.WindowCompat

/**
 * Le contenu passe sous les barres du système, et leurs icônes suivent le thème de
 * l'**application** (forcé, il peut différer du système).
 *
 * Les couleurs des barres sont dans `Theme.Hexavore` : `setStatusBarColor`,
 * `setNavigationBarColor` et `SHORT_EDGES` sont obsolètes depuis Android 15, et le Play
 * Store les relève.
 */
fun Activity.edgeToEdgeFollowing(darkTheme: Boolean) {
    // Android 15 l'impose a qui vise l'API 35 ; avant lui, c'est cet appel qui le fait.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
    }
    WindowCompat.getInsetsController(window, window.decorView).run {
        isAppearanceLightStatusBars = !darkTheme
        // Sous l'API 29, la barre de navigation garde son voile sombre
        // (values/system_bars.xml).
        isAppearanceLightNavigationBars = !darkTheme && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    }
}

/** Le mode du système, seul connu au lancement : celui du thème de fenêtre. */
fun Activity.systemIsDark(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
