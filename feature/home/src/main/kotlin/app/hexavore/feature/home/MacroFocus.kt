package app.hexavore.feature.home

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.hexavore.domain.diary.DaySummary
import app.hexavore.domain.diary.MacroSources
import app.hexavore.domain.diary.sourcesOf
import app.hexavore.domain.nutrition.Macro
import java.time.LocalDate

/**
 * Le quartier dont la bulle dit les sources. Le triangle et la barre ouvrent la même
 * bulle : la barre est la porte visible.
 */
@Stable
internal class MacroFocus {
    var macro: Macro? by mutableStateOf(null)
        private set

    /** Ce qu'un appui sur un quartier ou une barre change. La règle est dans [focusAfterTap]. */
    fun tapped(summary: DaySummary, on: Macro?) {
        macro = summary.focusAfterTap(macro, on)
    }

    /** Ce qu'un appui ailleurs fait, et ce que fait un changement de jour. */
    fun clear() {
        macro = null
    }
}

@Composable
internal fun rememberMacroFocus(): MacroFocus = remember { MacroFocus() }

/**
 * Le quartier regardé. Un changement de jour le referme et remonte la page (pas à la
 * première composition ni après une rotation) ; une ouverture ramène la figure sous les
 * yeux.
 */
@Composable
internal fun rememberDayFocus(day: LocalDate?, scroll: ScrollState): MacroFocus {
    val focus = rememberMacroFocus()
    val shown = remember { mutableStateOf(day) }

    LaunchedEffect(day) {
        focus.clear()
        if (shown.value != day) {
            shown.value = day
            scroll.scrollTo(0)
        }
    }
    LaunchedEffect(focus.macro) { if (focus.macro != null) scroll.animateScrollTo(0) }

    return focus
}

/**
 * Le quartier montré après un appui : hors figure, on referme ; un quartier sans rien à
 * montrer ne répond pas ; le même referme ; un autre remplace. « Rien à montrer » n'est pas
 * zéro : une valeur inconnue a beaucoup à dire ([MacroSources]).
 */
internal fun DaySummary.focusAfterTap(current: Macro?, tapped: Macro?): Macro? = when {
    tapped == null -> null
    sourcesOf(tapped, MacroSources.DETAILED).isEmpty -> current
    tapped == current -> null
    else -> tapped
}
