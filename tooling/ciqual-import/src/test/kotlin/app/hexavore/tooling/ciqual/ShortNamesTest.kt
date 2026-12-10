package app.hexavore.tooling.ciqual

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

/**
 * Les titres courts, sans réseau : rien d'acquis n'est redemandé, les titres se rattachent
 * par code, ce qui ne raccourcit rien est écarté.
 */
class ShortNamesTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `un libelle deja lisible n est jamais demande`() {
        // Un libelle court n'est pas demande.
        val demandes = mutableListOf<String>()
        val names = ShortNames({ labels ->
            labels.forEach { demandes += it.code }
            emptyMap()
        })

        names.generate(listOf(COURT, LONG), emptyList())

        assertEquals(listOf(LONG.code), demandes, "seul le libelle a rallonge part")
    }

    @Test
    fun `ce qui est deja ecrit n est pas redemande`() {
        // Ce qui est acquis n'est pas redemande.
        val demandes = mutableListOf<String>()
        val names = ShortNames({ labels ->
            labels.forEach { demandes += it.code }
            emptyMap()
        })

        names.generate(listOf(LONG, AUTRE), listOf(CiqualShortName(LONG.code, "Blanc de poulet au four")))

        assertEquals(listOf(AUTRE.code), demandes)
    }

    @Test
    fun `un titre acquis survit a une passe qui ne rend rien`() {
        val acquis = CiqualShortName(LONG.code, "Blanc de poulet au four")

        val produits = ShortNames({ emptyMap() }).generate(listOf(LONG, AUTRE), listOf(acquis))

        assertEquals(listOf(acquis), produits)
    }

    @Test
    fun `un code qu on n a pas demande est ignore`() {
        // Un code inconnu est ignore.
        val names = ShortNames({ mapOf("99999" to "Inconnu au bataillon") })

        assertTrue(names.generate(listOf(LONG), emptyList()).isEmpty())
    }

    @Test
    fun `un titre plus long que le libelle est ecarte`() {
        // Un titre plus long est ecarte ; le libelle est court pour isoler la regle.
        val names = ShortNames({ mapOf(JUSTE_LONG.code to TITRE_PLUS_LONG) })

        assertTrue(TITRE_PLUS_LONG.length <= ShortNamesCsv.MAX_LENGTH, "sinon l autre regle ferait le travail")
        assertTrue(TITRE_PLUS_LONG.length > JUSTE_LONG.name.length)
        assertTrue(names.generate(listOf(JUSTE_LONG), emptyList()).isEmpty(), "ce n'est pas un raccourci")
    }

    @Test
    fun `un titre au-dela de la longueur maximale est ecarte`() {
        val trop = "T".repeat(ShortNamesCsv.MAX_LENGTH + 1)
        val names = ShortNames({ mapOf(LONG.code to trop) })

        assertTrue(names.generate(listOf(LONG), emptyList()).isEmpty(), "il se tronquerait dans une liste")
    }

    @Test
    fun `un titre vide est ecarte, et sera redemande`() {
        val names = ShortNames({ mapOf(LONG.code to "   ") })

        assertTrue(names.generate(listOf(LONG), emptyList()).isEmpty())
    }

    @Test
    fun `les libelles partent par lots`() {
        // Par lots.
        val lots = mutableListOf<Int>()
        val labels = (1..5).map { LongLabel("%05d".format(it), LONG.name) }
        val names = ShortNames(
            { lot ->
                lots += lot.size
                emptyMap()
            },
            batchSize = 2,
        )

        names.generate(labels, emptyList())

        assertEquals(listOf(2, 2, 1), lots)
    }

    @Test
    fun `chaque lot est annonce avec tout ce qui est acquis`() {
        // `onBatch` recoit tout l'acquis.
        val labels = (1..4).map { LongLabel("%05d".format(it), LONG.name) }
        val etats = mutableListOf<Int>()
        val names = ShortNames({ batch -> batch.associate { it.code to "Court" } }, batchSize = 2)

        names.generate(labels, emptyList()) { acquis -> etats += acquis.size }

        assertEquals(listOf(2, 4), etats, "le second appel voit aussi ce que le premier a rendu")
    }

    // --- La relecture de la reponse -------------------------------------------

    @Test
    fun `un preambule n emporte pas le lot`() {
        // Une ligne en trop est ignoree.
        val reponse = "Voici les titres :\n\n13039\tBlanc de poulet\n"

        assertEquals(mapOf("13039" to "Blanc de poulet"), parseShortNames(reponse))
    }

    @Test
    fun `un titre qui contient une virgule traverse entier`() {
        assertEquals(mapOf("13039" to "Poulet, blanc roti"), parseShortNames("13039\tPoulet, blanc roti"))
    }

    // --- Le fichier -----------------------------------------------------------

    @Test
    fun `un fichier absent rend une liste vide, sans echouer`() {
        // Un fichier absent est l'etat de depart.
        assertTrue(ShortNamesCsv.read(File(directory.toFile(), "absent.csv"), NAMES).isEmpty())
    }

    @Test
    fun `l aller-retour par le fichier ne perd rien`() {
        val titles = listOf(CiqualShortName(LONG.code, "Blanc de poulet au four"))
        val file = File(directory.toFile(), "short-names.csv")

        ShortNamesCsv.write(file, titles)

        assertEquals(titles, ShortNamesCsv.read(file, NAMES))
    }

    @Test
    fun `le fichier est ecrit trie par code`() {
        // Ecrit trie par code.
        val file = File(directory.toFile(), "short-names.csv")
        ShortNamesCsv.write(file, listOf(CiqualShortName(AUTRE.code, "Riz cuit"), CiqualShortName(LONG.code, "Poulet")))

        assertEquals(listOf(LONG.code, AUTRE.code).sorted(), ShortNamesCsv.read(file, NAMES).map { it.code })
    }

    @Test
    fun `un code inexistant arrete l import`() {
        val file = write("99999,Inconnu")

        val faute = assertThrows<IllegalStateException> { ShortNamesCsv.read(file, NAMES) }

        assertTrue(faute.message!!.contains("99999"), "la ligne fautive est nommee")
    }

    @Test
    fun `un titre plus long que son libelle arrete l import`() {
        // Un titre plus long, corrige a la main, est refuse a la lecture.
        val file = write("${JUSTE_LONG.code},$TITRE_PLUS_LONG")

        assertThrows<IllegalStateException> { ShortNamesCsv.read(file, NAMES) }
    }

    @Test
    fun `deux titres pour un meme code arretent l import`() {
        // Deux titres pour un code sont refuses.
        val file = write("${LONG.code},Blanc de poulet", "${LONG.code},Poulet au four")

        assertThrows<IllegalStateException> { ShortNamesCsv.read(file, NAMES) }
    }

    @Test
    fun `un titre du fichier qui contient une virgule traverse entier`() {
        // Coupe sur la premiere virgule.
        val file = write("${LONG.code},Poulet, blanc au four")

        assertEquals("Poulet, blanc au four", ShortNamesCsv.read(file, NAMES).single().shortName)
    }

    @Test
    fun `un titre de plus de quarante caracteres arrete l import`() {
        // Trop long : refuse.
        val trop = "T".repeat(ShortNamesCsv.MAX_LENGTH + 1)
        check(trop.length < LONG.name.length) { "sinon c'est l'autre regle qui refuserait" }

        assertThrows<IllegalStateException> { ShortNamesCsv.read(write("${LONG.code},$trop"), NAMES) }
    }

    @Test
    fun `un titre vide arrete l import`() {
        assertThrows<IllegalStateException> { ShortNamesCsv.read(write("${LONG.code},"), NAMES) }
    }

    @Test
    fun `une ligne sans separateur arrete l import`() {
        assertThrows<IllegalStateException> { ShortNamesCsv.read(write(LONG.code), NAMES) }
    }

    @Test
    fun `un en-tete inattendu arrete l import`() {
        val file = File(directory.toFile(), "short-names.csv")
        file.writeText("code,titre\n${LONG.code},Poulet\n")

        assertThrows<IllegalStateException> { ShortNamesCsv.read(file, NAMES) }
    }

    @Test
    fun `un fichier reduit a ses commentaires rend une liste vide`() {
        val file = File(directory.toFile(), "short-names.csv")
        file.writeText("# rien encore\n#\n")

        assertNull(ShortNamesCsv.read(file, NAMES).firstOrNull())
    }

    private fun write(vararg rows: String): File {
        val file = File(directory.toFile(), "short-names.csv")
        file.writeText("code_ciqual,titre_court\n" + rows.joinToString("\n") + "\n")
        return file
    }

    private companion object {
        val COURT = LongLabel("20009", "Bigorneau, cru")
        val LONG = LongLabel("36004", "Poulet, blanc, sans peau, cuit au four, sans matiere grasse ajoutee")
        val AUTRE = LongLabel("36005", "Riz blanc, cuit a l'eau, non sale, avec matiere grasse ajoutee")

        /**
         * Trente-deux caractères : un titre de trente-quatre le dépasse sans franchir
         * quarante.
         */
        val JUSTE_LONG = LongLabel("09104", "Riz blanc, cuit, sans sel ajoute")
        const val TITRE_PLUS_LONG = "Riz blanc cuit sans sel ni matiere"

        val NAMES = listOf(COURT, LONG, AUTRE, JUSTE_LONG).associate { it.code to it.name }
    }
}
