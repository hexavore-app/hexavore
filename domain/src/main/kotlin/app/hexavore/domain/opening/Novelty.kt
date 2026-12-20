package app.hexavore.domain.opening

/**
 * Les nouveautés, chacune avec la version qui l'apporte (`versionCode` et nom court) : une
 * page de la girouette, dans l'ordre où elles se lisent. Une version sans entrée ici (une
 * version de corrections) se tait. Le texte vit à l'écran, derrière un `when` sans `else`.
 */
enum class Novelty(val version: Int, val release: String) {
    /** Ce qui pousse : la page est le choix entre l'arbre et le cristal. */
    GROWTH(VERSION_2_0_0, RELEASE_2_0_0),

    /** On dit à l'IA ce qu'elle a mal compris, elle refait ses lignes. */
    AI_REVISION(VERSION_2_0_0, RELEASE_2_0_0),

    /** Le reste, en une page : jokers et fêtes, photos en grand, changer de téléphone. */
    IMPROVEMENTS(VERSION_2_0_0, RELEASE_2_0_0),

    /** Les rappels savent ce qui se passe : pesée, retour, étape, ajustement. Éteints tant qu'on ne les allume pas. */
    REMINDERS(VERSION_2_1_0, RELEASE_2_1_0),

    /** La progression a un écran refait : le niveau, la prochaine étape, les paliers à récupérer. */
    PROGRESS(VERSION_2_1_0, RELEASE_2_1_0),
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

private const val VERSION_2_1_0 = 15

/** Le nom que l'écran donne à la version : « Nouveau dans la 2.0 ». */
private const val RELEASE_2_0_0 = "2.0"

private const val RELEASE_2_1_0 = "2.1"
