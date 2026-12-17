package app.hexavore.feature.home

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.hexavore.core.designsystem.component.AnchoredBubble
import app.hexavore.core.designsystem.component.MacroBar
import app.hexavore.core.designsystem.component.MacroHexagon
import app.hexavore.core.designsystem.component.MacroQuarter
import app.hexavore.core.designsystem.component.MacroUnit
import app.hexavore.core.designsystem.component.RollingNumber
import app.hexavore.core.designsystem.component.macroAnchor
import app.hexavore.core.designsystem.component.macroDialOrder
import app.hexavore.core.designsystem.theme.Motion
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.diary.DaySummary
import app.hexavore.domain.diary.MacroSources
import app.hexavore.domain.diary.sourcesOf
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.nutrition.Macro
import app.hexavore.feature.home.tour.TourAnchors
import app.hexavore.feature.home.tour.TourTarget
import app.hexavore.feature.home.tour.tourAnchorOrNot
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * La figure, le grand chiffre, les six barres, et la bulle posée dessus : la boîte les
 * porte tous parce que la bulle a besoin de la hauteur jusqu'aux barres. `figure` est dans
 * le repère de cette boîte.
 */
@Composable
internal fun MacroBlock(
    summary: DaySummary,
    goal: DailyGoal,
    focus: MacroFocus,
    halo: HaloState,
    drawn: Boolean,
    anchors: TourAnchors? = null,
) {
    var zone by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var figure by remember { mutableStateOf(Rect.Zero) }

    Box(modifier = Modifier.fillMaxWidth().onGloballyPositioned { zone = it }) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            RemainingBlock(
                summary = summary,
                dailyGoal = goal,
                focus = focus,
                halo = halo,
                drawn = drawn,
                onFigure = { coords -> figure = zone?.localBoundingBoxOf(coords) ?: Rect.Zero },
                anchors = anchors,
            )
            MacroBars(summary, goal, focus)
        }

        // `matchParentSize` : la bulle ne dimensionne pas la boite.
        focus.macro?.let { macro ->
            AnchoredBubble(
                anchorX = figure.macroAnchor(macro).x,
                below = figure.bottom,
                modifier = Modifier.matchParentSize(),
            ) {
                MacroSourcesBubble(
                    sources = summary.sourcesOf(macro, MacroSources.DETAILED),
                    total = summary.totals[macro],
                    goal = goal,
                )
            }
        }
    }
}

/**
 * L'hexagone, puis le restant en grand (sous la figure : au centre, il serait recouvert).
 * Un dépassement s'affiche en négatif, sans alerte. Un plat neuf y fait passer le halo.
 */
@Composable
private fun RemainingBlock(
    summary: DaySummary,
    dailyGoal: DailyGoal,
    focus: MacroFocus,
    halo: HaloState,
    drawn: Boolean,
    onFigure: (LayoutCoordinates) -> Unit,
    anchors: TourAnchors? = null,
) {
    val consumed = summary.totals[Macro.CALORIES].value
    val goal = dailyGoal.kcal
    val remaining = goal - consumed
    // `associateWith` est inline : `stringResource` y reste appelable.
    val actions = Macro.entries.associateWith {
        stringResource(R.string.home_sources_action, stringResource(it.labelRes))
    }

    // La ligne mange compte depuis zero avec le dessin de lancement, comme le chiffre.
    val eaten by animateIntAsState(
        targetValue = if (drawn) consumed.roundToInt() else 0,
        animationSpec = tween(NeonTheme.motion.goalCountMillis, easing = Motion.GaugeEasing),
        label = "calories mangees",
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // Les six lettres tiennent dans la zone de la figure.
        MacroHexagon(
            quarters = summary.quarters(dailyGoal, drawn),
            modifier = Modifier
                .onGloballyPositioned(onFigure)
                .tourAnchorOrNot(anchors, TourTarget.HEXAGON)
                // Après la mesure : la bulle s'ancre sur l'hexagone au repos, pas sur son battement.
                .newDishHalo(halo),
            // Le tour l'emporte sur le doigt pendant qu'il parle.
            selected = anchors?.spotlight ?: focus.macro,
            label = { actions.getValue(it) },
            onSelect = { focus.tapped(summary, it) },
            moments = rememberHexagonMoments(summary, halo),
        )
        // Le grand chiffre et ses deux legendes.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Chaque chiffre defile jusqu'au nouveau restant.
            RollingNumber(
                value = abs(remaining).roundToInt(),
                shown = drawn,
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag(HomeTestTags.REMAINING),
            )
            Text(
                text = stringResource(if (remaining < 0) R.string.home_over_label else R.string.home_remaining_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = pluralStringResource(R.plurals.home_consumed_of_goal, eaten, eaten, goal.roundToInt()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Les six quartiers. Un objectif nul donne un quartier vide. Avant le dessin de lancement
 * ([drawn] faux), tous sont vides : l'hexagone les fait pousser jusqu'à sa valeur.
 */
private fun DaySummary.quarters(goal: DailyGoal, drawn: Boolean): Map<Macro, MacroQuarter> =
    Macro.entries.associateWith { macro ->
        val target = goal[macro]
        MacroQuarter(ratio = if (drawn && target > 0.0) (totals[macro].value / target).toFloat() else 0f)
    }

@Composable
private fun MacroBars(summary: DaySummary, goal: DailyGoal, focus: MacroFocus) {
    // Le chemin visible vers les sources : une barre pleine largeur.
    val ouvrir = stringResource(R.string.home_sources_open)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        BAR_MACROS.forEach { macro ->
            MacroBar(
                macro = macro,
                label = stringResource(macro.labelRes),
                consumed = summary.totals[macro].value.toFloat(),
                goal = goal[macro].toFloat(),
                unit = MacroUnit.GRAM,
                // Muette quand la macro n'a rien a montrer.
                modifier = Modifier
                    .testTag(HomeTestTags.macroBar(macro))
                    .clickable(
                        enabled = !summary.sourcesOf(macro, MacroSources.DETAILED).isEmpty,
                        role = Role.Button,
                        onClickLabel = ouvrir,
                    ) { focus.tapped(summary, macro) },
            )
        }
    }
}

/**
 * Les cinq barres, dans l'ordre angulaire des quartiers. Les calories ont le quartier du
 * haut et le grand chiffre.
 */
private val BAR_MACROS =
    macroDialOrder.filterNot { it == Macro.CALORIES }
