package app.hexavore.domain.opening

import java.time.LocalDate

/**
 * Ce que l'accueil peut dire en s'ouvrant : les nouveautés d'une mise à jour, une astuce, la
 * demande d'avis, une nouvelle de la progression. Un message se
 * lit une fois et se ferme, au contraire d'une pastille. Le `when` exhaustif de l'écran
 * exige un texte pour toute nouvelle sorte.
 */
sealed interface OpeningMessage {
    /** Une astuce du catalogue, montrée une fois. */
    data class Tip(val tip: OpeningTip) : OpeningMessage

    /**
     * La demande d'avis : cinq étoiles, et la fiche du Play Store derrière chacune.
     * L'application ne trie pas les notes (contraire aux consignes de Google).
     */
    data object Rating : OpeningMessage

    /**
     * Des jokers ont gelé ces jours vides depuis la dernière annonce : la série tient. Dit à
     * l'ouverture qui suit, sans attendre le tour des messages.
     */
    data class JokerUsed(val frozen: Set<LocalDate>) : OpeningMessage

    /**
     * Ce qui pousse : un arbre ou un cristal, proposé une fois, chacun à l'[stage] atteinte.
     * Refermer garde l'arbre ; le choix se refait dans l'apparence.
     */
    data class GrowthChoice(val stage: Int) : OpeningMessage

    /**
     * La girouette : les nouveautés des versions installées depuis la dernière ouverture, une
     * page chacune, dans l'ordre. Dite à la première ouverture tranquille après la mise à
     * jour, hors du rythme des messages, et seule ce jour-là. Si elle porte [Novelty.GROWTH],
     * elle tient lieu de [GrowthChoice], montré à l'[stage] atteinte.
     */
    data class News(val novelties: List<Novelty>, val stage: Int = 0) : OpeningMessage
}

/**
 * La fiche Play Store de la version publiée, en `https` : le Play Store l'intercepte, sinon
 * le navigateur l'ouvre. Seule adresse, pour la demande d'avis et l'écran de contact.
 */
const val STORE_LISTING: String = "https://play.google.com/store/apps/details?id=app.hexavore"

/**
 * Les astuces, du plus utile au plus anecdotique. Chacune ne paraît qu'une fois ; celle qui
 * ne s'applique pas passe son tour sans être perdue. Le texte vit à l'écran, derrière un
 * `when` sans `else`.
 */
enum class OpeningTip(val audience: TipAudience = TipAudience.EVERYONE) {
    /** Pas encore de clé : la phrase et la photo sont à deux minutes, gratuitement. */
    FREE_KEY(TipAudience.WITHOUT_KEY),

    /** Un quartier de l'hexagone dit ce qui l'a rempli. */
    QUARTER_SOURCES,

    /** Sous une photo, un mot précise l'assiette. */
    PHOTO_NOTE(TipAudience.WITH_KEY),

    /** L'appui long sur un plat : copier, mettre en favori, supprimer. */
    DISH_MENU,

    /** Un plat habituel se rejoue depuis les favoris. */
    FAVOURITES,

    /** Un jour du calendrier rattrape un repas oublié. */
    CATCH_UP,

    /** Un balayage de côté change de jour. */
    SWIPE_DAYS,

    /** Ce que l'IA a estimé se signale sur la ligne. */
    ESTIMATES(TipAudience.WITH_KEY),

    /** La recherche ignore les accents. */
    ACCENTS,

    /** Un produit scanné une fois reste disponible sans réseau. */
    BARCODE_OFFLINE,

    /** Une pesée par semaine fait la tendance, et l'ajustement. */
    WEIGH_IN,

    /** Un rappel prévient quand un repas manque. */
    REMINDERS,

    /** Tout s'exporte dans un fichier. */
    BACKUP,
}

/** À qui une astuce s'adresse. */
enum class TipAudience {
    EVERYONE,

    /** Ce qui ne sert qu'avec une clé : la photo, l'estimation. */
    WITH_KEY,

    /** Ce qui ne sert qu'à qui n'en a pas encore. */
    WITHOUT_KEY,
    ;

    fun includes(aiConfigured: Boolean): Boolean = when (this) {
        EVERYONE -> true
        WITH_KEY -> aiConfigured
        WITHOUT_KEY -> !aiConfigured
    }
}

/**
 * Ce qu'on a répondu. Une étoile touchée, « J'ai déjà noté » et « Ne plus demander »
 * closent la demande d'avis pour de bon.
 */
enum class OpeningAnswer {
    /** L'astuce est lue, ou la boîte refermée. */
    SEEN,

    /** « Ne plus afficher d'astuces ». Se rallume dans les réglages. */
    NO_MORE_TIPS,

    /** Une étoile touchée : la fiche du Play Store s'est ouverte. */
    RATED,

    /** « J'ai déjà noté ». */
    ALREADY_RATED,

    /** « Ne plus demander ». */
    NEVER,

    /** « Plus tard », ou la demande d'avis refermée sans réponse. */
    LATER,

    /** L'arbre choisi parmi ce qui pousse. */
    GROWTH_PLANT,

    /** Le cristal choisi parmi ce qui pousse. */
    GROWTH_CRYSTAL,
}
