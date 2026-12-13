package app.hexavore.domain.opening

/**
 * Les nouveautés, chacune avec la version (`versionCode`) qui l'apporte : une page de la
 * girouette. Une version sans entrée ici (une version de corrections) se tait. Le texte
 * vit à l'écran, derrière un `when` sans `else`.
 */
enum class Novelty(val version: Int) {
    /** Un arbre-cabane ou une flèche de cristal grandit avec le niveau. */
    GROWTH(VERSION_2_0_0),

    /** Les jokers tiennent la série ; paliers et niveaux se fêtent. */
    JOKERS(VERSION_2_0_0),

    /** On dit à l'IA ce qu'elle a mal compris, elle refait ses lignes. */
    AI_REVISION(VERSION_2_0_0),

    /** La photo d'un plat s'ouvre en grand. */
    PHOTOS(VERSION_2_0_0),

    /** La sauvegarde d'Android emporte le journal vers un nouveau téléphone. */
    PHONE_SWITCH(VERSION_2_0_0),
    ;

    companion object {
        /**
         * Ce qu'apportent les versions après [seen], jusqu'à [installed] incluse, de la plus
         * ancienne à la plus récente.
         */
        fun between(seen: Int, installed: Int): List<Novelty> = entries.filter { it.version in (seen + 1)..installed }

        /** Les nouveautés de la dernière version qui en a : celles que les réglages remontrent. */
        fun latest(): List<Novelty> = entries.filter { it.version == entries.maxOf(Novelty::version) }
    }
}

private const val VERSION_2_0_0 = 14
