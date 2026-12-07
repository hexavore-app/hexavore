package app.hexavore.domain.notice

import kotlinx.coroutines.flow.Flow

/**
 * Ce que l'application a remarqué et qui mérite une pastille.
 *
 * Une pastille désigne quelque chose **à faire** et s'éteint quand la situation change (clé
 * branchée, pesée notée, repas rattrapé) ; aucune ne se rejette. Rien ne sort de
 * l'application : ni notification, ni travail de fond. Chacune s'éteint séparément
 * ([NoticeSettings]).
 */
enum class Notice {
    /**
     * Aucun fournisseur d'IA ne sert : les deux boutons sont grisés, et rien ne dit qu'il
     * suffit d'une clé.
     */
    AI_NOT_CONFIGURED,

    /**
     * Le dernier appel d'analyse a été refusé pour la clé (expirée ou révoquée), ce qu'on
     * prendrait sinon pour une panne.
     */
    AI_KEY_REJECTED,

    /**
     * Aucune pesée depuis [WEIGHT_SILENCE_DAYS] jours : l'adaptation hebdomadaire n'a plus
     * rien sur quoi s'appuyer.
     */
    WEIGHT_STALE,

    /**
     * Hier n'a aucune ligne **et l'avant-veille en avait** : un oubli suppose une habitude.
     * Posée sur la journée concernée, là où l'on agit.
     */
    YESTERDAY_EMPTY,
}

/** Sept jours, la fenêtre de la moyenne mobile : plus tôt, le calcul n'en a pas besoin. */
const val WEIGHT_SILENCE_DAYS = 7L

/** Lesquelles sont allumées. Toutes par défaut. */
interface NoticeSettings {
    fun observe(): Flow<Set<Notice>>

    suspend fun setEnabled(notice: Notice, enabled: Boolean)
}

/**
 * Le souvenir d'une clé refusée. Effacé par une analyse réussie ou une clé enregistrée ;
 * rien à rejeter à la main.
 */
interface KeyRejection {
    fun observe(): Flow<Boolean>

    /** Le fournisseur vient de refuser la clé. */
    suspend fun note()

    /** Une analyse a abouti, ou une clé neuve vient d'être donnée. */
    suspend fun clear()
}
