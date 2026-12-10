package app.hexavore.tooling.ciqual

import app.hexavore.domain.language.ContentLanguage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

/** La table des noms courants : chaque refus nomme la ligne. */
class CommonNamesCsvTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `un nom est lu normalise, et rattache a son code`() {
        // Lu normalise.
        val lus = CommonNamesCsv.read(write("18004,Café noir", "9104,riz"), LABELS)

        assertEquals(listOf(CiqualCommonName("18004", "cafe noir"), CiqualCommonName("9104", "riz")), lus)
    }

    @Test
    fun `plusieurs noms pour une meme fiche sont permis`() {
        val lus = CommonNamesCsv.read(write("9104,riz", "9104,riz blanc"), LABELS)

        assertEquals(listOf("riz", "riz blanc"), lus.map { it.name })
    }

    @Test
    fun `un fichier absent rend une liste vide`() {
        // Une langue sans table se classe sur ses seuls libelles : l'etat d'avant.
        assertTrue(CommonNamesCsv.read(File(directory.toFile(), "absent.csv"), LABELS).isEmpty())
    }

    @Test
    fun `un code inexistant arrete l import en nommant la ligne`() {
        val faute = assertThrows<IllegalStateException> {
            CommonNamesCsv.read(write("9104,riz", "99999,inconnu"), LABELS)
        }

        assertTrue(faute.message!!.contains(":3 "), "la ligne fautive est nommee : ${faute.message}")
        assertTrue(faute.message!!.contains("99999"))
    }

    @Test
    fun `un nom vide une fois normalise arrete l import`() {
        // Un nom vide une fois normalise est refuse.
        val faute = assertThrows<IllegalStateException> { CommonNamesCsv.read(write("9104,..."), LABELS) }

        assertTrue(faute.message!!.contains(":2 "), "la ligne fautive est nommee : ${faute.message}")
    }

    @Test
    fun `un nom qui designe deux fiches arrete l import`() {
        // Un nom donne deux fois, a la normalisation pres, est refuse.
        val faute = assertThrows<IllegalStateException> {
            CommonNamesCsv.read(write("18004,café", "18001,cafe"), LABELS)
        }

        assertTrue(faute.message!!.contains(":3 "), "la ligne du doublon est nommee : ${faute.message}")
        assertTrue(faute.message!!.contains("ligne 2"), "et celle qui portait deja le nom : ${faute.message}")
    }

    @Test
    fun `un meme nom ecrit deux fois pour une fiche arrete l import`() {
        // Meme pour la meme fiche.
        assertThrows<IllegalStateException> { CommonNamesCsv.read(write("22010,oeuf", "22010,œuf"), LABELS) }
    }

    @Test
    fun `un nom egal au libelle d une autre fiche arrete l import`() {
        // Un nom egal a un libelle est refuse.
        val faute = assertThrows<IllegalStateException> { CommonNamesCsv.read(write("9104,riz blanc cru"), LABELS) }

        assertTrue(faute.message!!.contains("9100"), "la fiche concurrente est nommee : ${faute.message}")
    }

    @Test
    fun `un nom egal au libelle de sa propre fiche arrete l import`() {
        // Il ne servirait a rien : le libelle est deja pese.
        val faute = assertThrows<IllegalStateException> {
            CommonNamesCsv.read(write("32140,Flocons d'avoine"), LABELS)
        }

        assertTrue(faute.message!!.contains(":2 "), "la ligne fautive est nommee : ${faute.message}")
    }

    @Test
    fun `une ligne sans separateur arrete l import`() {
        assertThrows<IllegalStateException> { CommonNamesCsv.read(write("9104"), LABELS) }
    }

    @Test
    fun `un en-tete inattendu arrete l import`() {
        val file = File(directory.toFile(), "common-names.csv")
        file.writeText("code_ciqual,titre_court\n9104,riz\n")

        assertThrows<IllegalStateException> { CommonNamesCsv.read(file, LABELS) }
    }

    /** Les fichiers livrés passent leur propre lecteur. */
    @Test
    fun `les fichiers livres se lisent sans refus`() {
        val catalogue = File(System.getProperty("user.dir")).resolve("../ciqual")
        val table = CiqualArchive(catalogue.resolve(CatalogueFiles.ARCHIVE)).use { CiqualReader(it).read() }
        val files = CatalogueFiles(catalogue, File("inutilise"))

        ContentLanguage.entries.forEach { language ->
            val names = CommonNamesCsv.read(
                files.commonNames(language),
                table.foods.associate { it.code to it.label(language).name },
            )
            assertTrue(names.isNotEmpty(), "le fichier ${language.tag} est livre")
        }
    }

    private fun write(vararg rows: String): File {
        val file = File(directory.toFile(), "common-names.csv")
        file.writeText("code_ciqual,nom_courant\n" + rows.joinToString("\n") + "\n")
        return file
    }

    private companion object {
        /** Des libellés de l'ANSES, en français. */
        val LABELS = mapOf(
            "9100" to "Riz blanc, cru",
            "9104" to "Riz blanc, cuit, sans sel ajouté",
            "18001" to "Café, moulu",
            "18004" to "Café, non instantané, sans sucres ajoutés, prêt à boire",
            "22010" to "Oeuf dur",
            "32140" to "Flocons d'avoine",
        )
    }
}
