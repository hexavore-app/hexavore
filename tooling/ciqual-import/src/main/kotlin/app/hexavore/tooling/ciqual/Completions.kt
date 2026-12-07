package app.hexavore.tooling.ciqual

import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.nutrition.Macro

/** Un trou à combler : une fiche, son libellé, et la teneur que l'ANSES ne publie pas. */
internal data class Gap(val code: String, val name: String, val macro: Macro)

/** La langue du libellé montré au modèle : celle de la consigne d'[AnthropicCompleter]. */
internal val COMPLETION_LANGUAGE = ContentLanguage.FRENCH

/**
 * Qui estime une teneur manquante. Une interface, pour tester sans réseau ; on rattache par
 * couple code-macro.
 */
internal fun interface NutritionCompleter {
    /** @return les teneurs rendues, par couple. Les couples absents seront redemandés. */
    fun complete(gaps: List<Gap>): Map<Pair<String, Macro>, Double>
}

/**
 * La complétion, sans réseau. On ne demande que les trous, pas ce qui est déjà écrit (une
 * passe coupée reprend), et une complétion devenue inutile parce que l'ANSES publie la
 * mesure est retirée.
 */
internal class Completions(private val completer: NutritionCompleter, private val batchSize: Int = BATCH_SIZE) {
    /**
     * @param foods la table de l'ANSES.
     * @param known ce que le fichier porte déjà.
     * @param onBatch reçoit tout ce qui est acquis après chaque lot.
     */
    fun generate(
        foods: List<CiqualFood>,
        known: List<CiqualCompletion>,
        onBatch: (List<CiqualCompletion>) -> Unit = {},
    ): List<CiqualCompletion> {
        val settled = kept(foods, known).associateBy { it.code to it.macro }.toMutableMap()

        pending(foods, known).chunked(batchSize).forEach { batch ->
            completer
                .complete(batch)
                .mapNotNull { (key, value) -> accept(batch, key, value) }
                .forEach { settled[it.code to it.macro] = it }
            onBatch(settled.values.toList())
        }
        return settled.values.toList()
    }

    /**
     * Les complétions qui décrivent encore un trou ; les autres sont retirées ici, seule
     * tâche qui réécrit le fichier.
     */
    fun kept(foods: List<CiqualFood>, known: List<CiqualCompletion>): List<CiqualCompletion> {
        val table = foods.associateBy { it.code }
        return known.filter { table[it.code]?.get(it.macro.nutrient) == null }
    }

    /** Les trous restant à demander, avant de dépenser quoi que ce soit. */
    fun pending(foods: List<CiqualFood>, known: List<CiqualCompletion>): List<Gap> {
        val settled = kept(foods, known).mapTo(mutableSetOf()) { it.code to it.macro }
        return gaps(foods).filterNot { (it.code to it.macro) in settled }
    }

    /** Tous les trous de la table, dans l'ordre des fiches puis des six compteurs. */
    fun gaps(foods: List<CiqualFood>): List<Gap> = foods.flatMap { food ->
        Macro.entries
            .filter { food[it.nutrient] == null }
            .map { Gap(code = food.code, name = food.label(COMPLETION_LANGUAGE).name, macro = it) }
    }

    /**
     * La teneur si elle tient le contrat, `null` sinon (redemandée). Négative : écartée ;
     * zéro : accepté. Au-delà de 100 g pour 100 g (900 kcal pour l'énergie) : impossible.
     */
    private fun accept(batch: List<Gap>, key: Pair<String, Macro>, value: Double): CiqualCompletion? {
        val asked = batch.firstOrNull { it.code == key.first && it.macro == key.second } ?: return null
        val ceiling = if (asked.macro == Macro.CALORIES) MAX_KCAL_PER_100G else MAX_GRAMS_PER_100G
        return CiqualCompletion(asked.code, asked.macro, value).takeIf { value in 0.0..ceiling }
    }

    internal companion object {
        /**
         * Vingt trous par requête : un chiffre demande plus d'attention qu'un titre, et les
         * trous sont peu nombreux.
         */
        const val BATCH_SIZE = 20

        /** Cent grammes ne contiennent pas plus de cent grammes de quoi que ce soit. */
        const val MAX_GRAMS_PER_100G = 100.0

        /** Cent grammes d'huile pure valent 900 kcal ; au-delà, c'est une faute d'unité. */
        const val MAX_KCAL_PER_100G = 950.0
    }
}
