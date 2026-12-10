package app.hexavore.domain.progress

/**
 * Ce qui se débloque une fois et ne se reprend jamais.
 *
 * Trois familles : la régularité ([Family.STREAK]), le volume ([Family.VOLUME]) et la
 * justesse ([Family.PERFECT]). Un palier est daté à son déblocage et rangé : corriger un
 * vieux plat ne doit pas retirer un trophée. Quatre paliers de découverte s'obtiennent en
 * essayant un mode de saisie.
 */
enum class Badge(val family: Family, val threshold: Int) {
    /** Trois jours d'affilée : le premier seuil, et celui qui décide du reste. */
    STREAK_3(Family.STREAK, threshold = 3),
    STREAK_7(Family.STREAK, threshold = 7),
    STREAK_14(Family.STREAK, threshold = 14),
    STREAK_30(Family.STREAK, threshold = 30),
    STREAK_100(Family.STREAK, threshold = 100),
    STREAK_365(Family.STREAK, threshold = 365),

    /** Dix plats notés : atteint dans les premiers jours, et c'est le but. */
    DISHES_10(Family.VOLUME, threshold = 10),
    DISHES_50(Family.VOLUME, threshold = 50),
    DISHES_100(Family.VOLUME, threshold = 100),
    DISHES_500(Family.VOLUME, threshold = 500),

    /** Une journée dans sa fourchette. La première est la plus difficile. */
    PERFECT_1(Family.PERFECT, threshold = 1),
    PERFECT_3(Family.PERFECT, threshold = 3),
    PERFECT_7(Family.PERFECT, threshold = 7),
    PERFECT_30(Family.PERFECT, threshold = 30),

    /** Le premier code-barres scanné. */
    FIRST_SCAN(Family.DISCOVERY, threshold = 1),

    /** La première assiette photographiée. */
    FIRST_PHOTO(Family.DISCOVERY, threshold = 1),

    /** Le premier repas décrit en une phrase. */
    FIRST_TEXT(Family.DISCOVERY, threshold = 1),

    /** Le premier plat mis en favori. */
    FIRST_FAVORITE(Family.DISCOVERY, threshold = 1),
    ;

    /** Ce que rapporte ce palier : proportionnel au seuil, forfaitaire pour la découverte. */
    val reward: Int
        get() = when (family) {
            Family.DISCOVERY -> DISCOVERY_REWARD
            Family.STREAK -> threshold * STREAK_REWARD_PER_DAY
            Family.VOLUME -> threshold * VOLUME_REWARD_PER_DISH
            Family.PERFECT -> threshold * PERFECT_REWARD_PER_DAY
        }

    /** Les quatre sortes de paliers. */
    enum class Family { STREAK, VOLUME, PERFECT, DISCOVERY }

    private companion object {
        const val DISCOVERY_REWARD = 25
        const val STREAK_REWARD_PER_DAY = 10
        const val VOLUME_REWARD_PER_DISH = 2
        const val PERFECT_REWARD_PER_DAY = 20
    }
}

/**
 * Ce qu'on a fait, et que les paliers regardent. Chaque palier sait y lire ce qui le
 * concerne.
 */
data class Tally(
    val bestStreak: Int = 0,
    val dishes: Int = 0,
    /**
     * La plus longue suite de journées parfaites, pas leur total : c'est la suite qui est
     * difficile.
     */
    val bestPerfectStreak: Int = 0,
    /** Les modes déjà essayés au moins une fois. */
    val discovered: Set<Badge> = emptySet(),
) {
    /** Ce palier est-il atteint ? */
    fun reaches(badge: Badge): Boolean = when (badge.family) {
        Badge.Family.STREAK -> bestStreak >= badge.threshold
        Badge.Family.VOLUME -> dishes >= badge.threshold
        Badge.Family.PERFECT -> bestPerfectStreak >= badge.threshold
        Badge.Family.DISCOVERY -> badge in discovered
    }
}
