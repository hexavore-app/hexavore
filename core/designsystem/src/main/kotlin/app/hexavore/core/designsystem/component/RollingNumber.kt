package app.hexavore.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import app.hexavore.core.designsystem.theme.Motion
import app.hexavore.core.designsystem.theme.NeonTheme
import kotlin.math.roundToInt

/**
 * Un nombre positif dont chaque chiffre défile jusqu'à sa nouvelle valeur, les unités
 * d'abord, au lieu de sauter. Chiffres tabulaires : rien ne bouge autour. Dit d'un bloc au
 * lecteur d'écran. Un chiffre qui apparaît ou disparaît à gauche le fait sans défiler.
 * Avec [shown] faux, il affiche 0 ; dès qu'il devient vrai, il compte jusqu'à [value], puis
 * défile comme d'habitude.
 */
@Composable
fun RollingNumber(value: Int, style: TextStyle, color: Color, modifier: Modifier = Modifier, shown: Boolean = true) {
    val durationMillis = NeonTheme.motion.goalCountMillis
    val counted = remember { Animatable(if (shown) value.toFloat() else 0f) }
    var counting by remember { mutableStateOf(!shown) }
    val target by rememberUpdatedState(value)
    LaunchedEffect(shown) {
        if (!shown) return@LaunchedEffect
        counting = true
        counted.animateTo(target.toFloat(), tween(durationMillis, easing = Motion.GaugeEasing))
        counting = false
    }
    val tabular = remember(style) { style.copy(fontFeatureSettings = TABULAR) }
    if (counting) {
        Text(
            text = counted.value.roundToInt().toString(),
            style = tabular,
            color = color,
            modifier = modifier.clearAndSetSemantics { this.text = AnnotatedString(value.toString()) },
        )
    } else {
        RollingDigits(value, style, color, modifier)
    }
}

/** Le défilement chiffre par chiffre, sans le compte du lancement. */
@Composable
private fun RollingDigits(value: Int, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val text = value.toString()
    val motion = NeonTheme.motion
    val tabular = remember(style) { style.copy(fontFeatureSettings = TABULAR) }
    // Le sens du defilement : vers le haut quand le nombre monte.
    val previous = remember { mutableIntStateOf(value) }
    val rising = value >= previous.intValue
    SideEffect { previous.intValue = value }

    Row(modifier = modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }) {
        text.forEachIndexed { index, _ ->
            // Une place par rang depuis la droite : les unites restent les unites.
            val rank = text.length - 1 - index
            key(rank) {
                AnimatedContent(
                    targetState = text[index],
                    transitionSpec = {
                        val spec = tween<IntOffset>(
                            durationMillis = motion.gaugeValueMillis,
                            delayMillis = rank * motion.contentStaggerMillis,
                        )
                        val enter = slideInVertically(spec) { if (rising) it else -it }
                        val exit = slideOutVertically(spec) { if (rising) -it else it }
                        (enter togetherWith exit).using(SizeTransform(clip = true))
                    },
                    label = "chiffre",
                ) { digit ->
                    Text(text = digit.toString(), style = tabular, color = color)
                }
            }
        }
    }
}

/** Les chiffres de même largeur, dans les polices qui le permettent. */
private const val TABULAR = "tnum"
