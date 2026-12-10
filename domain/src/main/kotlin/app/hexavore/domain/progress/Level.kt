package app.hexavore.domain.progress

import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Ce que rapporte chaque chose, et ce que coûte chaque niveau.
 *
 * Chaque point correspond à un acte réel ; rien pour avoir ouvert l'application. Le plat
 * rapporte le moins, la journée parfaite le plus, dans l'ordre de l'effort. Dérivés du
 * journal, les points sont rangés comme un plancher ([ProgressStore]) : corriger une
 * vieille erreur ne fait pas perdre un niveau.
 */
object Points {
    /** Un plat noté, quel que soit le mode de saisie, dans la limite de [DISHES_PER_DAY]. */
    const val PER_DISH = 10

    /** Les plats du jour qui rapportent : découper un repas en dix ne paie pas. */
    const val DISHES_PER_DAY = 3

    /** Une journée close ayant reçu au moins un plat. */
    const val PER_LOGGED_DAY = 30

    /** Une journée close et parfaite, **en plus** de la journée notée. */
    const val PER_PERFECT_DAY = 100
}

/**
 * Le niveau, et où l'on en est dedans. Les niveaux s'écartent (100 points du 1 au 2, 900 du
 * 9 au 10) : les premiers vont vite.
 */
data class Level(val number: Int, val pointsInto: Int, val pointsToNext: Int) {
    /** Où l'on en est dans le niveau courant, dans `[0, 1]`. Pour une jauge. */
    val fraction: Float get() = if (pointsToNext <= 0) 1f else pointsInto.toFloat() / pointsToNext

    companion object {
        /**
         * Le niveau que valent ces points. Le seuil du niveau `n` vaut `50 × n × (n − 1)`,
         * inversé plutôt que parcouru en boucle.
         */
        fun of(points: Long): Level {
            val safe = points.coerceAtLeast(0)
            // Le plus grand n dont le seuil ne depasse pas p.
            val number = floor((1 + sqrt(1 + QUADRATIC * safe / STEP)) / HALVES).toInt().coerceAtLeast(1)
            val floorPoints = thresholdOf(number)
            return Level(
                number = number,
                pointsInto = (safe - floorPoints).toInt(),
                pointsToNext = (thresholdOf(number + 1) - floorPoints).toInt(),
            )
        }

        /** Les points qu'il faut avoir accumulés pour être de ce niveau. */
        fun thresholdOf(number: Int): Long = STEP.toLong() * number * (number - 1) / HALVES.toInt()

        /** Ce que coûte le premier niveau, et de combien chaque suivant s'alourdit. */
        private const val STEP = 100

        /** Les deux constantes de la résolution : `n = (1 + √(1 + 8p/pas)) / 2`. */
        private const val QUADRATIC = 8.0
        private const val HALVES = 2.0
    }
}
