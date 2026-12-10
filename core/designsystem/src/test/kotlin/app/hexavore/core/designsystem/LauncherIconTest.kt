package app.hexavore.core.designsystem

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.math.hypot

/**
 * L'icône de lancement : ses couleurs écrites en Kotlin et en ressources s'accordent, elle
 * tient dans les 66 dp garantis sur 108, et la variante thématique porte le même tracé. Les
 * fichiers sont lus comme du texte.
 */
class LauncherIconTest {
    @Test
    fun `les six teintes de l icone sont celles du theme`() {
        assertEquals(themeTints(), iconTints(), "les ressources et MacroColors.kt ont diverge")
    }

    @Test
    fun `les six quartiers tiennent dans le disque garanti visible`() {
        val debordements = corners(FOREGROUND)
            .map { hypot(it.first - CENTRE, it.second - CENTRE) }
            .filter { it > SAFE_RADIUS }

        assertTrue(debordements.isEmpty(), "des sommets sortent du disque de 66 : $debordements")
    }

    @Test
    fun `les six quartiers sont la, et six`() {
        assertEquals(MACROS, pathData(FOREGROUND).size)
        assertEquals(MACROS, iconTints().size)
    }

    @Test
    fun `la variante monochrome porte la meme figure`() {
        assertEquals(
            pathData(FOREGROUND),
            pathData(MONOCHROME),
            "l'icône thématique ne montre plus le même hexagone que l'icône colorée",
        )
    }
}

/** Les six teintes telles que le système les lira, rangées par nom de macro. */
private fun iconTints(): Map<String, String> = Regex("""<color name="neon_(\w+)">#FF([0-9A-Fa-f]{6})</color>""")
    .findAll(read("src/main/res/values/colors.xml"))
    .associate { it.groupValues[1] to it.groupValues[2].uppercase() }
    .filterKeys { it in MACRO_NAMES }

/** Les six teintes telles que Compose les peindra, rangées sous le même nom. */
private fun themeTints(): Map<String, String> {
    val source = read("src/main/kotlin/app/hexavore/core/designsystem/theme/MacroColors.kt")
    val block = source.substringAfter("private object MacroBaseColors {").substringBefore("\n}")

    return Regex("""val (\w+) = Color\(0xFF([0-9A-Fa-f]{6})\)""")
        .findAll(block)
        .associate { it.groupValues[1].lowercase() to it.groupValues[2].uppercase() }
}

/** Les tracés d'un vecteur, dans l'ordre du fichier. */
private fun pathData(drawable: String): List<String> = Regex("""android:pathData="([^"]+)"""")
    .findAll(read("src/main/res/drawable/$drawable"))
    .map { it.groupValues[1] }
    .toList()

/** Tous les points cités par les tracés, sans se soucier de la commande qui les porte. */
private fun corners(drawable: String): List<Pair<Float, Float>> = pathData(drawable).flatMap { trace ->
    Regex("""(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)""")
        .findAll(trace)
        .map { it.groupValues[1].toFloat() to it.groupValues[2].toFloat() }
        .toList()
}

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
private const val MACROS = 6
private val MACRO_NAMES = setOf("calories", "protein", "carbs", "sugars", "fat", "fiber")
