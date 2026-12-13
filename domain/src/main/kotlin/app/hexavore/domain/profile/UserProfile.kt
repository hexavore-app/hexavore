package app.hexavore.domain.profile

import java.time.LocalDate
import java.time.Period
import java.util.Locale

/**
 * Le sexe, pour Mifflin-St Jeor. [UNSPECIFIED] prend la moyenne des deux formules (−78), et
 * l'écran le dit.
 */
enum class Sex(val bmrConstant: Double) {
    MALE(MALE_CONSTANT),
    FEMALE(FEMALE_CONSTANT),
    UNSPECIFIED((MALE_CONSTANT + FEMALE_CONSTANT) / 2),
}

private const val MALE_CONSTANT = 5.0
private const val FEMALE_CONSTANT = -161.0

/**
 * Ce que le **travail** demande au corps : c'est le socle, et il ne se devine pas depuis le
 * sport, qui s'y ajoute. Un maçon sans sport dépense plus qu'un cadre qui court. Le facteur
 * est une règle nutritionnelle, donc ici ; le libellé est à l'écran.
 */
enum class WorkActivity(val factor: Double) {
    /** Assis la majeure partie du temps : bureau, conduite, études. */
    DESK(DESK_FACTOR),

    /** Debout et en mouvement sans port de charge : vente, service, enseignement. */
    ON_FEET(ON_FEET_FACTOR),

    /** Effort physique soutenu : bâtiment, manutention, agriculture. */
    PHYSICAL(PHYSICAL_FACTOR),

    /**
     * Pas de métier à décrire : retraite, foyer, recherche d'emploi. La maison, les courses
     * et les trajets à pied font bouger plus qu'un bureau, moins qu'un métier debout : le
     * socle est entre les deux. Ce qui va au-delà passe par les séances.
     */
    AT_HOME(AT_HOME_FACTOR),
}

/**
 * Le sport, en séances par semaine (« trois fois » se répond sans se comparer). Plafonné à
 * [MAX_SESSIONS].
 *
 * L'exercice reste dans le multiplicateur, jamais ajouté au jour le jour : les montres
 * surévaluent la dépense de 20 à 90 %.
 */
@JvmInline
value class WeeklySessions(val count: Int) {
    init {
        require(count in 0..MAX_SESSIONS) { "Des séances hors de la plage : $count." }
    }

    companion object {
        /** Aucune séance : la valeur de départ, et celle de la plupart des gens. */
        val NONE = WeeklySessions(0)

        const val MAX_SESSIONS = 5
    }
}

/**
 * Travail et sport réunis : le travail donne le socle, chaque séance ajoute. Plafonné à
 * 1,90, hors de quoi Mifflin-St Jeor n'est plus validée.
 */
data class Activity(val work: WorkActivity, val sessions: WeeklySessions = WeeklySessions.NONE) {
    val factor: Double
        get() = (work.factor + sessions.count * PER_SESSION).coerceAtMost(MAX_FACTOR)

    companion object {
        /**
         * Le couple qui rend un ancien niveau d'activité unique, choisi pour que le facteur
         * bouge de moins de deux centièmes. Dans le domaine, pour que la base et la
         * sauvegarde le traduisent pareil.
         */
        fun ofLegacy(level: String): Activity = when (level) {
            "SEDENTARY" -> Activity(WorkActivity.DESK, WeeklySessions.NONE)
            "LIGHT" -> Activity(WorkActivity.DESK, WeeklySessions(LEGACY_LIGHT))
            "MODERATE" -> Activity(WorkActivity.ON_FEET, WeeklySessions(LEGACY_MODERATE))
            "ACTIVE" -> Activity(WorkActivity.PHYSICAL, WeeklySessions(LEGACY_ACTIVE))
            "VERY_ACTIVE" -> Activity(WorkActivity.PHYSICAL, WeeklySessions(WeeklySessions.MAX_SESSIONS))
            // Un nom inconnu : le socle le plus bas.
            else -> Activity(WorkActivity.DESK, WeeklySessions.NONE)
        }
    }
}

// Les trois socles et l'increment.
private const val DESK_FACTOR = 1.20
private const val ON_FEET_FACTOR = 1.40
private const val PHYSICAL_FACTOR = 1.60
private const val AT_HOME_FACTOR = 1.30

private const val LEGACY_LIGHT = 3
private const val LEGACY_MODERATE = 3
private const val LEGACY_ACTIVE = 2

/** Un vingtieme par seance : « debout, trois seances » retombe exactement sur 1,55. */
private const val PER_SESSION = 0.05

/** Au-dela, Mifflin-St Jeor sort du domaine ou elle a ete validee. */
private const val MAX_FACTOR = 1.90

/** Ce que l'affichage montre. Le stockage est **toujours** métrique. */
enum class UnitSystem {
    METRIC,
    IMPERIAL,
    ;

    companion object {
        /**
         * Le système de la région réglée sur l'appareil, lue sur sa première langue
         * (« en-US » donne les États-Unis). Impérial là où pieds, livres et onces sont la
         * règle : États-Unis, Liberia, Birmanie. Le Royaume-Uni reste métrique : ses
         * étiquettes sont en grammes, et l'application ne parle pas en stones.
         */
        fun ofRegion(systemLanguages: List<String>): UnitSystem {
            val region = systemLanguages.firstOrNull()?.let { Locale.forLanguageTag(it).country }
            return if (region in IMPERIAL_REGIONS) IMPERIAL else METRIC
        }

        private val IMPERIAL_REGIONS = setOf("US", "LR", "MM")
    }
}

/**
 * Qui utilise l'application, pour ce que le calcul en a besoin. La date de naissance est
 * stockée, jamais l'âge, qui se périme en silence. Le poids vit dans le journal de pesées.
 */
data class UserProfile(
    val birthDate: LocalDate,
    val sex: Sex,
    val heightCm: Double,
    /**
     * Le métier, et le sport qui s'y ajoute. Un profil plus ancien portait un niveau
     * unique, traduit à la relecture.
     */
    val activity: Activity,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
) {
    /** L'âge à une date donnée, celle d'une [app.hexavore.domain.time.Clock] injectée. */
    fun ageOn(date: LocalDate): Int = Period.between(birthDate, date).years
}
