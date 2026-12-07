package app.hexavore.domain.goal

import app.hexavore.domain.nutrition.KCAL_PER_GRAM_CARB
import app.hexavore.domain.nutrition.KCAL_PER_GRAM_FAT
import app.hexavore.domain.nutrition.KCAL_PER_GRAM_FIBER
import app.hexavore.domain.nutrition.KCAL_PER_GRAM_PROTEIN
import kotlin.math.roundToInt

/** Ce que l'utilisateur cherche à faire. Trois cartes à l'onboarding.
 *
 */
enum class GoalStrategy(
    /** Protéines en g par kg de poids **cible**. */
    val proteinPerKg: Double,
    /** Lipides en fraction des calories. */
    val fatRatio: Double,
) {
    /** Préserve la masse maigre quand l'apport énergétique est bas. */
    LOSE(proteinPerKg = 1.8, fatRatio = 0.25),

    /** Couvre largement les besoins d'un adulte actif. */
    MAINTAIN(proteinPerKg = 1.6, fatRatio = 0.30),

    /** Optimum pour la synthèse protéique musculaire. */
    GAIN(proteinPerKg = 2.0, fatRatio = 0.30),
}

/**
 * Les six chiffres, et ce que le calcul a dû concéder. [carbsBelowMinimum] : l'objectif est
 * trop bas pour 100 g de glucides, et l'écran le dit.
 */
data class MacroDistribution(val goal: DailyGoal, val carbsBelowMinimum: Boolean)

/**
 * La répartition des six compteurs depuis un budget calorique.
 *
 * Protéines d'abord, puis lipides, puis fibres (2 kcal/g, comptées à part des glucides), et
 * les glucides en solde. Les grammes sont entiers et le solde se calcule sur eux, pour
 * retomber sur ce qui est affiché.
 */
object MacroDistributionPolicy {
    /**
     * @param currentWeightKg pour le plancher de lipides.
     * @param targetWeightKg pour les protéines, sans quoi un surpoids important donnerait
     *   un objectif irréaliste.
     */
    fun distribute(
        kcal: Double,
        strategy: GoalStrategy,
        currentWeightKg: Double,
        targetWeightKg: Double,
    ): MacroDistribution {
        val fiber = fiber(kcal)
        var protein = protein(strategy, targetWeightKg)
        var fat = fat(kcal, strategy, currentWeightKg)
        var carbs = solde(kcal, protein, fat, fiber)

        if (carbs < MINIMUM_CARBS) {
            // Les lipides cedent d'abord jusqu'a leur plancher, puis les proteines jusqu'a
            // 1,4 g/kg. Jamais les fibres.
            fat = fatFloor(currentWeightKg)
            carbs = solde(kcal, protein, fat, fiber)
        }
        if (carbs < MINIMUM_CARBS) {
            protein = (REBALANCED_PROTEIN_PER_KG * targetWeightKg).roundToInt().toDouble()
            carbs = solde(kcal, protein, fat, fiber)
        }

        return MacroDistribution(
            goal = DailyGoal(
                kcal = kcal,
                protein = protein,
                carbs = carbs,
                sugars = sugars(kcal),
                fat = fat,
                fiber = fiber,
            ),
            carbsBelowMinimum = carbs < MINIMUM_CARBS,
        )
    }

    /** Bornée à 0,8 g/kg — l'apport de sécurité — et à 2,5, au-delà desquels rien n'est démontré. */
    private fun protein(strategy: GoalStrategy, targetWeightKg: Double): Double =
        (strategy.proteinPerKg.coerceIn(MIN_PROTEIN_PER_KG, MAX_PROTEIN_PER_KG) * targetWeightKg)
            .roundToInt()
            .toDouble()

    /**
     * Le pourcentage des calories, sauf si le plancher de 0,6 g/kg est plus haut (vitamines
     * liposolubles, hormones).
     */
    private fun fat(kcal: Double, strategy: GoalStrategy, currentWeightKg: Double): Double =
        maxOf(kcal * strategy.fatRatio / KCAL_PER_GRAM_FAT, fatFloor(currentWeightKg)).roundToInt().toDouble()

    private fun fatFloor(currentWeightKg: Double): Double = MIN_FAT_PER_KG * currentWeightKg

    /** 14 g pour 1 000 kcal, repère de l'Institute of Medicine, entre 25 et 50 g. */
    private fun fiber(kcal: Double): Double = (FIBER_PER_1000_KCAL * kcal / KCAL_PER_MILLE)
        .coerceIn(MIN_FIBER_G, MAX_FIBER_G)
        .roundToInt()
        .toDouble()

    /**
     * Plafond de 10 % des calories, repère de l'OMS pour les sucres libres, appliqué aux
     * sucres totaux faute de donnée : plus strict, et l'infobulle le dit.
     */
    private fun sugars(kcal: Double): Double = (kcal * MAX_SUGAR_RATIO / KCAL_PER_GRAM_CARB).roundToInt().toDouble()

    private fun solde(kcal: Double, protein: Double, fat: Double, fiber: Double): Double = (
        (kcal - KCAL_PER_GRAM_PROTEIN * protein - KCAL_PER_GRAM_FAT * fat - KCAL_PER_GRAM_FIBER * fiber) /
            KCAL_PER_GRAM_CARB
        ).roundToInt().toDouble()

    private const val MIN_PROTEIN_PER_KG = 0.8
    private const val MAX_PROTEIN_PER_KG = 2.5
    private const val REBALANCED_PROTEIN_PER_KG = 1.4

    private const val MIN_FAT_PER_KG = 0.6

    private const val FIBER_PER_1000_KCAL = 14.0
    private const val KCAL_PER_MILLE = 1_000.0
    private const val MIN_FIBER_G = 25.0
    private const val MAX_FIBER_G = 50.0

    private const val MAX_SUGAR_RATIO = 0.10
    private const val MINIMUM_CARBS = 100.0
}
