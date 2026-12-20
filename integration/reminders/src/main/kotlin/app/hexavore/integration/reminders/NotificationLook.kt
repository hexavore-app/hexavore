package app.hexavore.integration.reminders

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import app.hexavore.domain.progress.GrowthKind

/**
 * L'icône, la teinte et les dessins d'étape, fournis par `:app` (le design system n'est pas
 * une dépendance de ce module). Un type, pour ne pas intervertir deux `Int`.
 */
class NotificationLook(
    /** Une silhouette blanche sur fond transparent : le système n'en garde que l'alpha. */
    @DrawableRes val icon: Int,
    /** La teinte posée sur l'icône et sur le nom de l'application. */
    @ColorRes val color: Int,
    /** Le dessin d'une étape (ce qui pousse, son numéro), pour la notification d'étape. */
    val stageArt: (GrowthKind, Int) -> Int,
)
