package app.hexavore.core.designsystem

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.math.hypot

/**
 * L'icône de lancement, que `tooling/icone/dessiner.py` écrit : elle tient dans les 66 dp
 * garantis sur 108, ses six tranches ouvrent le fichier, et la variante thématique les
 * reprend. Les fichiers sont lus comme du texte.
 */
class LauncherIconTest {
    @Test
    fun `tout le dessin tient dans le disque garanti visible`() {
        val debordements = corners(FOREGROUND)
            .map { hypot(it.first - CENTRE, it.second - CENTRE) }
            .filter { it > SAFE_RADIUS }

        assertTrue(debordements.isEmpty(), "des points sortent du disque de 66 : $debordements")
    }

    @Test
    fun `les six tranches ouvrent le fichier, chacune un triangle`() {
        val tranches = pathData(FOREGROUND).take(SLICES)

        assertEquals(List(SLICES) { TRIANGLE }, tranches.map { trace -> points(trace).size })
    }

    @Test
    fun `la variante monochrome perce les memes six tranches`() {
        val contours = pathData(MONOCHROME).map { it.substringBefore(" Z") + " Z" }

        assertEquals(
            pathData(FOREGROUND).take(SLICES),
            contours,
            "l'icône thématique ne découpe plus les mêmes tranches que l'icône colorée",
        )
    }
}

/** Les tracés d'un vecteur, dans l'ordre du fichier. */
private fun pathData(drawable: String): List<String> = Regex("""android:pathData="([^"]+)"""")
    .findAll(read("src/main/res/drawable/$drawable"))
    .map { it.groupValues[1] }
    .toList()

/** Les points d'un tracé, sans se soucier de la commande qui les porte : le générateur n'écrit que des absolus. */
private fun points(trace: String): List<Pair<Float, Float>> = Regex("""(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)""")
    .findAll(trace)
    .map { it.groupValues[1].toFloat() to it.groupValues[2].toFloat() }
    .toList()

private fun corners(drawable: String): List<Pair<Float, Float>> = pathData(drawable).flatMap(::points)

/** Un fichier lu depuis le dossier du module, qui est le répertoire courant des tests. */
private fun read(path: String): String {
    val file = File(path)
    check(file.exists()) { "${file.absolutePath} est introuvable : le repertoire courant des tests a change" }
    return file.readText()
}

private const val FOREGROUND = "ic_launcher_foreground.xml"
private const val MONOCHROME = "ic_launcher_monochrome.xml"
private const val CENTRE = 54f
private const val SAFE_RADIUS = 33f
private const val SLICES = 6
private const val TRIANGLE = 3
