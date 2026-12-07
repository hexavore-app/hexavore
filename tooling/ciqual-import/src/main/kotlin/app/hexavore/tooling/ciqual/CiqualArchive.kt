package app.hexavore.tooling.ciqual

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * L'archive de l'ANSES, lue sans décompresser : 69 Mo de XML en 2 Mo versionnables. Les
 * membres se trouvent par préfixe, l'ANSES datant ses fichiers.
 */
internal class CiqualArchive(file: File) : AutoCloseable {
    private val zip = ZipFile(file)

    /** Les aliments : code, nom, groupes. */
    fun foods(onRecord: (Map<String, String>) -> Unit) = read("alim_", "ALIM", onRecord)

    /** Les groupes et sous-groupes, pour donner un rayon à chaque aliment. */
    fun groups(onRecord: (Map<String, String>) -> Unit) = read("alim_grp_", "ALIM_GRP", onRecord)

    /** Les teneurs : un enregistrement par couple aliment / constituant. */
    fun compositions(onRecord: (Map<String, String>) -> Unit) = read("compo_", "COMPO", onRecord)

    /** Les constituants et leur intitulé, qui sert à vérifier les codes. */
    fun constituents(onRecord: (Map<String, String>) -> Unit) = read("const_", "CONST", onRecord)

    private fun read(prefix: String, element: String, onRecord: (Map<String, String>) -> Unit) {
        val entry = entry(prefix)
        zip.getInputStream(entry).use { XmlRecords.forEach(it, element, onRecord) }
    }

    private fun entry(prefix: String): ZipEntry {
        // `alim_` est aussi le prefixe de `alim_grp_`.
        val candidates =
            zip
                .entries()
                .asSequence()
                .filter { it.name.startsWith(prefix) && it.name.endsWith(".xml") }
                .filter { prefix != "alim_" || !it.name.startsWith("alim_grp_") }
                .toList()

        return candidates.singleOrNull()
            ?: error("Archive CIQUAL : ${candidates.size} entree(s) en $prefix*.xml, il en faut exactement une.")
    }

    override fun close() = zip.close()
}
