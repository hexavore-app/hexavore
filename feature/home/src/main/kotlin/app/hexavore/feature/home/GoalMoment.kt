package app.hexavore.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.hexavore.core.designsystem.component.HexagonMoments
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.diary.DaySummary
import app.hexavore.domain.nutrition.Macro
import kotlinx.coroutines.flow.first

/** Ce qui vient d'être atteint dans la journée : des cibles, la journée parfaite. */
internal data class GoalMoment(val reached: Set<Macro>, val perfect: Boolean)

/**
 * Ce qui est atteint, en clés gardables : les cibles par leur nom, et la journée parfaite.
 * Une liste de textes : elle traverse l'état sauvegardé sans adaptateur.
 */
internal fun DaySummary.reachedKeys(): List<String> =
    inRange.map { it.name }.sorted() + listOfNotNull(PERFECT_KEY.takeIf { perfect })

/**
 * Ce qui n'avait pas encore été atteint ce jour-là. Une fois par journée : ce qui sort de sa
 * fourchette puis y revient ne luit pas deux fois.
 */
internal fun freshMoment(before: List<String>, now: List<String>): GoalMoment? {
    val fresh = now - before.toSet()
    if (fresh.isEmpty()) return null
    return GoalMoment(
        reached = Macro.entries.filter { it.name in fresh }.toSet(),
        perfect = PERFECT_KEY in fresh,
    )
}

/**
 * Joue sur l'hexagone ce qui vient d'être atteint : la lueur des quartiers, puis le trait
 * d'or si la journée devient parfaite. Après le halo, et rien au premier affichage d'une
 * journée : on fête un changement, pas un état. La célébration attend la fin
 * ([HaloState.settling]).
 */
@Composable
internal fun rememberHexagonMoments(summary: DaySummary, halo: HaloState): HexagonMoments {
    val moments = remember { HexagonMoments() }
    val motion = NeonTheme.motion
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Ce qui a deja ete atteint ce jour-la, garde a travers l'aller-retour vers la validation.
    val seen = rememberSaveable(summary.date) { mutableStateOf<List<String>?>(null) }
    val now = summary.reachedKeys()

    LaunchedEffect(summary.date, now) {
        val before = seen.value
        seen.value = (before.orEmpty() + now).distinct()
        val moment = before?.let { freshMoment(it, now) } ?: return@LaunchedEffect
        halo.settling = true
        try {
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
            snapshotFlow { halo.waiting || halo.time.isRunning }.first { !it }
            moments.play(moment.reached, moment.perfect, motion.quarterGlowMillis, motion.perfectTraceMillis)
        } finally {
            halo.settling = false
        }
    }
    return moments
}

private const val PERFECT_KEY = "PERFECT"
