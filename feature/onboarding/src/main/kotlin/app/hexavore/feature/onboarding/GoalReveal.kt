package app.hexavore.feature.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.hexavore.core.designsystem.component.MacroQuarter
import app.hexavore.core.designsystem.theme.Motion
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.nutrition.Macro

/**
 * Les objectifs qui se forment, une fois : l'hexagone se dessine jusqu'à ses six cibles, et
 * les valeurs comptent depuis zéro. Pas au retour d'une rotation ; sans animation, tout est
 * là. [counted] va de 0 à 1.
 */
internal class GoalReveal(val quarters: Map<Macro, MacroQuarter>, private val count: State<Float>) {
    val counted: Float get() = count.value
}

@Composable
internal fun rememberGoalReveal(): GoalReveal {
    val millis = NeonTheme.motion.goalCountMillis
    var shown by rememberSaveable { mutableStateOf(millis == 0) }
    val count = remember { Animatable(if (shown) 1f else 0f) }
    // L'hexagone anime lui-meme son passage de zero a ses cibles.
    var drawn by remember { mutableStateOf(if (shown) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (shown) return@LaunchedEffect
        drawn = 1f
        count.animateTo(1f, tween(millis, easing = Motion.GaugeEasing))
        shown = true
    }
    return GoalReveal(Macro.entries.associateWith { MacroQuarter(drawn) }, count.asState())
}
