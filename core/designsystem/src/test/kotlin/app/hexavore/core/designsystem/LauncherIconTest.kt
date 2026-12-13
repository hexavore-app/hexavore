package app.hexavore.core.designsystem

import androidx.compose.ui.graphics.toArgb
import app.hexavore.core.designsystem.theme.macroColorScheme
import app.hexavore.domain.nutrition.Macro
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.math.hypot

/**
 * L'icône de lancement, que `tooling/icone/dessiner.py` écrit : elle tient dans les 66 dp
 * garantis sur 108, ses arcs portent les teintes des compteurs, et la variante thématique
 * reprend les mêmes tracés. Les fichiers sont lus comme du texte.
 */
class LauncherIconTest {
    @Test
    fun `tout le dessin tient dans le disque garanti visible`() {
        val debordements = pathData(FOREGROUND)
            .flatMap(::points)
            .map { hypot(it.first - CENTRE, it.second - CENTRE) }
            .filter { it > SAFE_RADIUS }

        assertTrue(debordements.isEmpty(), "des points sortent du disque de 66 : $debordements")
    }

    @Test
    fun `les arcs de la jauge portent les teintes des compteurs`() {
        val compteurs = macroColorScheme(dark = true).let { scheme ->
            Macro.entries.map { "#%08X".format(scheme[it].base.toArgb()) }.toSet()
        }

        val teintes = fillColors(FOREGROUND).filter { it in compteurs }

        assertEquals(ARCS, teintes.size, "une teinte de l'icône a quitté MacroColors.kt : relancer le générateur")
    }

    @Test
    fun `la variante monochrome reprend les memes traces`() {
        assertEquals(
            pathData(FOREGROUND),
            pathData(MONOCHROME),
            "l'icône thématique ne dessine plus la même figure que l'icône colorée",
        )
    }
}

/** Les tracés d'un vecteur, dans l'ordre du fichier. */
private fun pathData(drawable: String): List<String> = attribute(drawable, "pathData")

private fun fillColors(drawable: String): List<String> = attribute(drawable, "fillColor")

private fun attribute(drawable: String, name: String): List<String> = Regex("""android:$name="([^"]+)"""")
    .findAll(read("src/main/res/drawable/$drawable"))
    .map { it.groupValues[1] }
    .toList()

/** Les points d'un tracé, sans se soucier de la commande qui les porte : le générateur n'écrit que des absolus. */
private fun points(trace: String): List<Pair<Float, Float>> = Regex("""(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)""")
    .findAll(trace)
    .map { it.groupValues[1].toFloat() to it.groupValues[2].toFloat() }
    .toList()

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
private const val ARCS = 5
