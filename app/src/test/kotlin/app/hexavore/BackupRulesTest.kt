package app.hexavore

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Les règles de la sauvegarde d'Android, lues comme des fichiers : le journal suit
 * l'utilisateur, les clés jamais, et les photos seulement d'appareil à appareil, sous les
 * deux formats (Android 12 et plus, Android 11 et avant).
 */
class BackupRulesTest {
    @Test
    fun `seule une liste nommee part, et jamais les cles`() {
        val partants = sections().flatMap { (_, regles) -> regles.filter { it.include } }

        assertTrue(partants.none { it.path == "." }, "un domaine entier part : $partants")
        assertTrue(partants.none { it.path.startsWith(CLES) }, "les cles partent : $partants")
    }

    @Test
    fun `le journal part dans chaque section`() {
        sections().forEach { (nom, regles) ->
            assertTrue(
                regles.any { it.include && it.domain == "database" && it.path == JOURNAL },
                "le journal ne part pas dans $nom",
            )
        }
    }

    @Test
    fun `les photos ne vont jamais au nuage`() {
        val photos = sections().associate { (nom, regles) ->
            nom to regles.any { it.include && it.domain == "file" && it.path.startsWith(PHOTOS) }
        }
        assertEquals(mapOf("cloud-backup" to false, "device-transfer" to true, "full-backup-content" to true), photos)

        val anciennes = regles(lire(ANCIENNES).documentElement)
            .filter { it.include && it.domain == "file" }
        assertTrue(
            anciennes.all { it.flags == "deviceToDeviceTransfer" },
            "Android 11 et avant enverraient les photos au nuage : $anciennes",
        )
    }

    private data class Regle(val include: Boolean, val domain: String, val path: String, val flags: String)

    private fun sections(): List<Pair<String, List<Regle>>> {
        val recentes = lire(RECENTES).documentElement
        val parSection = listOf("cloud-backup", "device-transfer").map { nom ->
            nom to regles(recentes.getElementsByTagName(nom).item(0) as Element)
        }
        return parSection + ("full-backup-content" to regles(lire(ANCIENNES).documentElement))
    }

    private fun regles(section: Element): List<Regle> {
        val noeuds = section.childNodes
        return (0 until noeuds.length).mapNotNull { noeuds.item(it) as? Element }.map {
            Regle(
                include = it.tagName == "include",
                domain = it.getAttribute("domain"),
                path = it.getAttribute("path"),
                flags = it.getAttribute("requireFlags"),
            )
        }
    }

    private fun lire(nom: String) = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(XML, nom))

    private companion object {
        val XML = File("src/main/res/xml")
        const val RECENTES = "data_extraction_rules.xml"
        const val ANCIENNES = "backup_rules.xml"
        const val JOURNAL = "hexavore.db"
        const val CLES = "ai_settings"
        const val PHOTOS = "plats"
    }
}
