package app.hexavore.core.media

/**
 * Ce que devient une image avant de partir : 1024 px sur le côté long, JPEG 80. Environ 150
 * Ko et quelques centaines de jetons, payés par l'utilisateur.
 */
const val LONG_SIDE_PX = 1024

/** JPEG 80 : au-delà, on paie des octets qu'aucun modèle ne regarde. */
const val JPEG_QUALITY = 80

/**
 * Le facteur d'échantillonnage du décodeur, pour ne jamais décoder un bitmap plein format
 * (48 Mo pour 12 mégapixels).
 *
 * Une puissance de deux (le décodeur arrondit en dessous), la plus grande qui laisse le
 * côté long au-dessus de [LONG_SIDE_PX], pour que la mise à l'échelle finale réduise.
 */
fun sampleSizeFor(width: Int, height: Int, target: Int = LONG_SIDE_PX): Int {
    var sample = 1
    var longSide = maxOf(width, height)
    while (longSide / 2 >= target) {
        longSide /= 2
        sample *= 2
    }
    return sample
}

/**
 * La taille finale, côté long ramené à [target], proportions gardées, sans agrandir. Le
 * côté court n'est jamais nul : un bitmap de hauteur nulle lève une exception.
 */
fun scaledSizeFor(width: Int, height: Int, target: Int = LONG_SIDE_PX): Pair<Int, Int> {
    val longSide = maxOf(width, height)
    if (longSide <= target || longSide == 0) return width to height

    val ratio = target.toDouble() / longSide
    return maxOf(1, Math.round(width * ratio).toInt()) to maxOf(1, Math.round(height * ratio).toInt())
}
