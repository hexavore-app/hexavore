package app.hexavore.core.designsystem.component

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Les vibrations légères : valider, scanner, cocher, franchir une pesée. Passées par la vue,
 * elles suivent le réglage « retour tactile » du système, qui les coupe.
 */
@Stable
class Haptics internal constructor(private val view: View) {
    /** Un geste abouti : un code lu, un plat validé. */
    fun confirm() {
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            },
        )
    }

    /** Un cran : une case cochée, un interrupteur, un point franchi. */
    fun tick() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}
