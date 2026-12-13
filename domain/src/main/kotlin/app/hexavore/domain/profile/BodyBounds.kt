package app.hexavore.domain.profile

import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Ce qu'un corps peut mesurer, et les âges pour lesquels le calcul a un sens.
 *
 * Les bornes écartent les fautes de frappe (un zéro de trop, une taille en mètres), pas les
 * corps rares. Le poids se juge sur la taille par l'IMC, et l'écran l'annonce en kilos
 * (« pour 175 cm, entre 37 et 245 kg »), arrondis vers l'intérieur pour dire exactement ce
 * qui est accepté.
 */
object BodyBounds {
    /**
     * 18 à 100 ans : les formules sont celles d'un adulte qui ne grandit plus, et la
     * politique de confidentialité comme les conditions de Gemini s'arrêtent à 18 ans.
     */
    val AGES: IntRange = 18..100

    /** De 1 m à 2,50 m. Hors de là, une taille tapée en mètres, ou à un zéro près. */
    val HEIGHTS_CM: ClosedFloatingPointRange<Double> = 100.0..250.0

    /** Ce que pèse un adulte, quelle que soit sa taille. */
    val WEIGHTS_KG: ClosedFloatingPointRange<Double> = 25.0..350.0

    /**
     * L'IMC d'un corps qui existe : sous 12, la survie est en jeu ; au-delà de 80, des cas
     * isolés.
     */
    val BMI: ClosedFloatingPointRange<Double> = 12.0..80.0

    /** L'IMC sous lequel commence la maigreur, et sous lequel une perte n'est plus proposée. */
    const val LEAN_BMI = 18.5

    /** Les naissances acceptées ce jour-là, bornées au jour près. */
    fun birthDatesOn(today: LocalDate): ClosedRange<LocalDate> =
        today.minusYears(AGES.last + 1L).plusDays(1)..today.minusYears(AGES.first.toLong())

    /** Les poids plausibles pour cette taille, ou [WEIGHTS_KG] sans taille plausible. */
    fun weightsFor(heightCm: Double?): ClosedFloatingPointRange<Double> {
        val squared = heightCm?.takeIf { it in HEIGHTS_CM }?.squaredMetres() ?: return WEIGHTS_KG
        val lightest = maxOf(WEIGHTS_KG.start, ceil(BMI.start * squared))
        val heaviest = minOf(WEIGHTS_KG.endInclusive, floor(BMI.endInclusive * squared))
        return lightest..heaviest
    }

    /** Le poids le plus bas qu'une perte peut viser : un IMC de 18,5, au kilo supérieur. */
    fun leanWeightFor(heightCm: Double): Double =
        maxOf(ceil(LEAN_BMI * heightCm.squaredMetres()), weightsFor(heightCm).start)

    /** Le carré se prend avant la division, pour que 175 × 175 / 10 000 retombe juste. */
    private fun Double.squaredMetres(): Double = this * this / SQUARE_CM_PER_SQUARE_METRE

    private const val SQUARE_CM_PER_SQUARE_METRE = 10_000.0
}

/** Les trois mesures du corps qu'une saisie peut rendre invraisemblables. */
enum class BodyMeasure {
    BIRTH_DATE,
    HEIGHT,
    WEIGHT,
}

/**
 * La première mesure invraisemblable, ou `null`. Une mesure absente ne l'est pas. Ordre du
 * formulaire : le poids se juge sur la taille.
 */
fun implausibleMeasure(birthDate: LocalDate?, heightCm: Double?, weightKg: Double?, today: LocalDate): BodyMeasure? =
    when {
        birthDate != null && birthDate !in BodyBounds.birthDatesOn(today) -> BodyMeasure.BIRTH_DATE
        heightCm != null && heightCm !in BodyBounds.HEIGHTS_CM -> BodyMeasure.HEIGHT
        weightKg != null && weightKg !in BodyBounds.weightsFor(heightCm) -> BodyMeasure.WEIGHT
        else -> null
    }
