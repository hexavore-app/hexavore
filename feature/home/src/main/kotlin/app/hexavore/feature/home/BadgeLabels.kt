package app.hexavore.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.hexavore.domain.progress.Badge

/**
 * Le nom d'un palier pour la célébration : une phrase par famille, plus les quatre
 * découvertes. Recopié de l'écran de progression : un `:feature` ne dépend pas d'un autre.
 */
@Composable
internal fun badgeLabel(badge: Badge): String = when (badge) {
    Badge.FIRST_SCAN -> stringResource(R.string.home_badge_first_scan)
    Badge.FIRST_PHOTO -> stringResource(R.string.home_badge_first_photo)
    Badge.FIRST_TEXT -> stringResource(R.string.home_badge_first_text)
    Badge.FIRST_FAVORITE -> stringResource(R.string.home_badge_first_favorite)
    else -> pluralStringResource(badge.family.label(), badge.threshold, badge.threshold)
}

/** Le libellé chiffré d'une famille, au pluriel. */
private fun Badge.Family.label(): Int = when (this) {
    Badge.Family.STREAK -> R.plurals.home_badge_streak
    Badge.Family.VOLUME -> R.plurals.home_badge_volume
    Badge.Family.PERFECT -> R.plurals.home_badge_perfect
    Badge.Family.DISCOVERY -> R.plurals.home_badge_streak
}
