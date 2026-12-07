package app.hexavore.domain.opening

import java.time.Duration

/** Le rythme des messages à l'ouverture : des choix d'auteur, en constantes. */
object OpeningRules {
    /**
     * L'absence qui fait une ouverture : on revient dix fois pendant un repas, qui ne
     * compte que pour une.
     */
    val ABSENCE: Duration = Duration.ofMinutes(30)

    /**
     * La première ouverture qui peut porter un message : la première est celle de
     * l'onboarding, la deuxième celle où l'on essaie seul.
     */
    const val FIRST_MESSAGE: Int = 3

    /** Au moins quatre ouvertures entre deux messages, soit environ un par jour et demi. */
    const val SPACING: Int = 4

    /** « Plus tard » repousse la demande d'avis d'autant d'ouvertures : trois jours environ. */
    const val RATING_SNOOZE: Int = 10
}
