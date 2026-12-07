package app.hexavore.domain.nutrition

import kotlin.math.abs

/**
 * Les facteurs d'Atwater. Fibres à 2 kcal/g (règlement UE 1169/2011, comme CIQUAL et Open
 * Food Facts). L'alcool n'est pas modélisé : la fiche d'une boisson porte déjà ses
 * calories.
 */
const val KCAL_PER_GRAM_PROTEIN = 4.0

const val KCAL_PER_GRAM_CARB = 4.0

const val KCAL_PER_GRAM_FAT = 9.0

const val KCAL_PER_GRAM_FIBER = 2.0

/**
 * L'énergie que représentent les macros d'une ligne, **proposée** et jamais posée
 * d'office : l'utilisateur décide.
 */
data class EnergyProposal(
    /** L'énergie calculée, en kcal, pour la quantité de la ligne. */
    val kcal: Double,
    /**
     * `true` si les fibres manquaient : la valeur est minorée d'au plus 2 kcal par gramme,
     * et l'écran le dit.
     */
    val withoutFiber: Boolean,
)

/**
 * L'énergie des macros, ou `null` si une des trois exigées manque. Sans les sucres, inclus
 * dans les glucides ; les glucides de CIQUAL et d'Open Food Facts sont hors fibres. Des
 * fibres absentes valent zéro ici seulement.
 */
val NutrientValues.macroEnergy: Double?
    get() {
        val protein = protein
        val carbs = carbs
        val fat = fat
        return when {
            protein == null || carbs == null || fat == null -> null
            else ->
                KCAL_PER_GRAM_PROTEIN * protein +
                    KCAL_PER_GRAM_CARB * carbs +
                    KCAL_PER_GRAM_FAT * fat +
                    KCAL_PER_GRAM_FIBER * (fiber ?: 0.0)
        }
    }

/**
 * Le calcul à proposer, ou `null`.
 *
 * - Proposé quand l'énergie manque, ou quand elle contredit les macros (une correction des
 *   protéines laisse l'ancienne énergie).
 * - Pas proposé quand les fibres manquent et que l'énergie est là : l'écart peut n'être que
 *   les fibres.
 */
val NutrientValues.energyProposal: EnergyProposal?
    get() {
        val computed = macroEnergy ?: return null
        return EnergyProposal(kcal = computed, withoutFiber = fiber == null)
            .takeIf { proposable(computed) }
    }

/** Les trois situations, dans l'ordre où elles se posent. */
private fun NutrientValues.proposable(computed: Double): Boolean {
    val current = kcal
    return when {
        current == null -> true
        fiber == null -> false
        else -> significant(computed, current)
    }
}

/**
 * L'écart compte s'il dépasse un seuil relatif **et** un seuil absolu : 3 kcal sur une
 * tisane ou 50 sur 2 000 n'en sont pas. En deçà, c'est l'arrondi des champs.
 */
private fun significant(computed: Double, current: Double): Boolean {
    val gap = abs(computed - current)
    return gap >= MIN_ENERGY_GAP_KCAL && gap > RELATIVE_ENERGY_GAP * current
}

/** En deçà, l'écart ne vaut pas un geste. Une énergie absente vaut zéro, donc passe. */
private const val MIN_ENERGY_GAP_KCAL = 10.0

/** Et il doit peser cette part de ce qui est affiché. */
private const val RELATIVE_ENERGY_GAP = 0.10
