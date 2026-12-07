package app.hexavore.domain.diary

/**
 * Par quel chemin un plat est entré au journal. Une source par plat, fixée à la création :
 * corriger une proposition de l'IA ne la fait pas passer pour une saisie manuelle.
 */
enum class EntrySource {
    /**
     * Composé par l'utilisateur, aliments cherchés ou tapés. Une base ancienne porte encore
     * `SEARCH`, relu comme celle-ci.
     */
    MANUAL,

    BARCODE,

    PHOTO_AI,

    TEXT_AI,

    FAVORITE,

    ;

    /**
     * `true` quand le contenu a été proposé par un modèle : l'interface le signale par un
     * contour pointillé.
     */
    val proposed: Boolean get() = this == PHOTO_AI || this == TEXT_AI
}
