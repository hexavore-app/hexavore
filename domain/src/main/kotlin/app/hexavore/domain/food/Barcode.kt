package app.hexavore.domain.food

/**
 * Un code-barres sous sa forme canonique **EAN-13 ou EAN-8**.
 *
 * Le constructeur privé garantit que deux lectures du même produit donnent la même clé :
 * sinon le catalogue local ne retrouverait jamais le produit scanné, et le défaut ne se
 * verrait qu'en mode avion. UPC-A devient EAN-13 avec un zéro devant (même clé de
 * contrôle). UPC-E est refusé : lu comme un EAN-8, il désignerait un autre produit.
 */
@JvmInline
value class Barcode private constructor(val value: String) {
    companion object {
        /**
         * Le code lu, ou `null` si ce n'en est pas un (longueur ou clé de contrôle fausse).
         * Refuser plutôt que corriger : un code inventé rendrait « produit introuvable ».
         */
        fun of(raw: String): Barcode? {
            val digits = raw.trim()
            val canonical = when {
                !digits.all { it.isDigit() } -> null
                digits.length == EAN_8_LENGTH || digits.length == EAN_13_LENGTH -> digits
                digits.length == UPC_A_LENGTH -> "0$digits"
                else -> null
            }

            return canonical
                ?.takeIf { code -> checkDigitOf(code) == code.last() }
                ?.let { code -> Barcode(code) }
        }

        private const val EAN_8_LENGTH = 8
        private const val UPC_A_LENGTH = 12
        private const val EAN_13_LENGTH = 13

        private const val ODD_WEIGHT = 3
        private const val EVEN_WEIGHT = 1
        private const val MODULUS = 10

        /**
         * La clé de contrôle attendue. Les poids se comptent depuis la droite, donc valent
         * pour EAN-8 et EAN-13, et un zéro à gauche ne change rien.
         */
        private fun checkDigitOf(code: String): Char {
            val sum = code
                .dropLast(1)
                .reversed()
                .mapIndexed { rank, digit ->
                    digit.digitToInt() * if (rank % 2 == 0) ODD_WEIGHT else EVEN_WEIGHT
                }.sum()

            return '0' + (MODULUS - sum % MODULUS) % MODULUS
        }
    }
}
