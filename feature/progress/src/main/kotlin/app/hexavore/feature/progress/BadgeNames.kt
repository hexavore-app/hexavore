package app.hexavore.feature.progress

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.hexavore.domain.progress.Badge

/** Le nom d'un palier : chiffré depuis son seuil, ou celui de la découverte. */
@Composable
internal fun Badge.label(): String = if (family == Badge.Family.DISCOVERY) {
    stringResource(discoveryName())
} else {
    pluralStringResource(nameOf(), threshold, threshold)
}

/** Ce qui le débloque, en une phrase. */
@Composable
internal fun Badge.hintLabel(): String = if (family == Badge.Family.DISCOVERY) {
    stringResource(discoveryHint())
} else {
    pluralStringResource(hint(), threshold, threshold)
}

/** Le nom d'un palier chiffré : sa famille, et son seuil en paramètre. */
private fun Badge.nameOf(): Int = when (family) {
    Badge.Family.STREAK -> R.plurals.progress_name_streak
    Badge.Family.VOLUME -> R.plurals.progress_name_volume
    Badge.Family.PERFECT -> R.plurals.progress_name_perfect
    Badge.Family.DISCOVERY -> R.plurals.progress_name_streak
}

/** Ce qui reste à faire, une phrase par famille. */
private fun Badge.hint(): Int = when (family) {
    Badge.Family.STREAK -> R.plurals.progress_hint_streak
    Badge.Family.VOLUME -> R.plurals.progress_hint_volume
    Badge.Family.PERFECT -> R.plurals.progress_hint_perfect
    Badge.Family.DISCOVERY -> R.plurals.progress_hint_streak
}

/** Les quatre découvertes ont chacune leur nom : ce sont quatre gestes différents. */
private fun Badge.discoveryName(): Int = when (this) {
    Badge.FIRST_SCAN -> R.string.progress_name_first_scan
    Badge.FIRST_PHOTO -> R.string.progress_name_first_photo
    Badge.FIRST_TEXT -> R.string.progress_name_first_text
    else -> R.string.progress_name_first_favorite
}

/** Et sa phrase, qui dit le geste plutôt qu'un seuil. */
private fun Badge.discoveryHint(): Int = when (this) {
    Badge.FIRST_SCAN -> R.string.progress_hint_first_scan
    Badge.FIRST_PHOTO -> R.string.progress_hint_first_photo
    Badge.FIRST_TEXT -> R.string.progress_hint_first_text
    else -> R.string.progress_hint_first_favorite
}
