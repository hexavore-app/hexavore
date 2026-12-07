package app.hexavore.feature.home.tour

/**
 * Le tour se rejoue-t-il à chaque lancement ? `:app` décide selon la variante : la version
 * publiée reçoit [NEVER]. Un type plutôt qu'un `Boolean` injecté, qui se confondrait.
 */
class TourReplay(val always: Boolean) {
    companion object {
        /** Le défaut, et le seul que la variante publiée connaisse. */
        val NEVER = TourReplay(always = false)
    }
}
