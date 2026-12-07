package app.hexavore.domain.diary

import app.hexavore.domain.food.FoodServing
import app.hexavore.domain.profile.UnitSystem

/**
 * L'unité d'une quantité. Un type fermé et non une énumération : les portions nommées
 * viennent des fiches et portent leur poids.
 */
sealed interface QuantityUnit {
    /** Ce qui est écrit dans `food_entry.unit`, et affiché tel quel. */
    val code: String

    val gramsPerUnit: Double

    data object Gram : QuantityUnit {
        override val code: String = "g"
        override val gramsPerUnit: Double = 1.0
    }

    /**
     * Des millilitres, à 1 g/ml faute de densité dans CIQUAL (un litre de lait pèse 1,03
     * kg). Isolé ici pour qu'il n'y ait qu'un endroit à corriger.
     */
    data object Millilitre : QuantityUnit {
        override val code: String = "ml"
        override val gramsPerUnit: Double = DEFAULT_DENSITY
    }

    /**
     * Une once, unité de saisie comme une autre : ce qui est tapé est ce qui est
     * enregistré.
     */
    data object Ounce : QuantityUnit {
        override val code: String = "oz"
        override val gramsPerUnit: Double = GRAMS_PER_OUNCE
    }

    /** Une once liquide, à la même densité que le millilitre. */
    data object FluidOunce : QuantityUnit {
        override val code: String = "fl oz"
        override val gramsPerUnit: Double = MILLILITRES_PER_FLUID_OUNCE * DEFAULT_DENSITY
    }

    /**
     * Une portion nommée, avec son poids : il voyage avec l'unité pour qu'un plat se relise
     * sans sa fiche.
     */
    data class Serving(override val code: String, override val gramsPerUnit: Double) : QuantityUnit

    companion object {
        /**
         * Grammes et millilitres, ou onces et onces liquides, selon le réglage. L'unité
         * déjà portée par une ligne reste proposée (`DraftLine.units`).
         */
        fun universal(system: UnitSystem): List<QuantityUnit> = when (system) {
            UnitSystem.METRIC -> listOf(Gram, Millilitre)
            UnitSystem.IMPERIAL -> listOf(Ounce, FluidOunce)
        }

        /**
         * L'unité d'une ligne enregistrée. Un code inconnu est une portion, dont le poids
         * se retrouve par grammes / quantité ; une quantité nulle retombe sur des grammes.
         */
        fun of(code: String, grams: Double, quantity: Double): QuantityUnit = when {
            code == Gram.code -> Gram
            code == Millilitre.code -> Millilitre
            code == Ounce.code -> Ounce
            code == FluidOunce.code -> FluidOunce
            quantity > 0.0 -> Serving(code, grams / quantity)
            else -> Gram
        }

        fun of(serving: FoodServing): QuantityUnit = Serving(serving.label, serving.grams)
    }
}

private const val DEFAULT_DENSITY = 1.0

/** L'once avoirdupois, définition légale et non arrondie. */
private const val GRAMS_PER_OUNCE = 28.349523125

/** L'once liquide **américaine** : celle du Royaume-Uni vaut 28,4 ml, et ce n'est pas la même. */
private const val MILLILITRES_PER_FLUID_OUNCE = 29.5735295625
