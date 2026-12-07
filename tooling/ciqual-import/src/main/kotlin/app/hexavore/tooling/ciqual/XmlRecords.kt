package app.hexavore.tooling.ciqual

import java.io.InputStream
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants
import javax.xml.stream.XMLStreamReader

/**
 * Lecture en flux des fichiers de l'ANSES : `compo.xml` (69 Mo) en arbre demanderait plus
 * d'un gigaoctet. Les quatre fichiers ont la même forme.
 */
internal object XmlRecords {
    private val FACTORY: XMLInputFactory =
        XMLInputFactory.newInstance().apply {
            // Aucune entite externe : le fichier vient du reseau.
            setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false)
            setProperty(XMLInputFactory.SUPPORT_DTD, false)
        }

    /**
     * Chaque enregistrement `element`, par ses feuilles. Une feuille auto-fermante (donnée
     * absente) rend une chaîne vide, lue comme inconnue.
     */
    fun forEach(input: InputStream, element: String, onRecord: (Map<String, String>) -> Unit) {
        val reader = FACTORY.createXMLStreamReader(input)
        try {
            reader.walk(element, onRecord)
        } finally {
            reader.close()
        }
    }

    private fun XMLStreamReader.walk(element: String, onRecord: (Map<String, String>) -> Unit) {
        var current: MutableMap<String, String>? = null
        var field: String? = null
        val text = StringBuilder()

        while (hasNext()) {
            when (next()) {
                XMLStreamConstants.START_ELEMENT ->
                    if (localName == element) {
                        current = mutableMapOf()
                    } else if (current != null) {
                        field = localName
                        text.setLength(0)
                    }

                XMLStreamConstants.CHARACTERS -> if (field != null) text.append(this.text)

                XMLStreamConstants.END_ELEMENT ->
                    if (localName == element) {
                        current?.let(onRecord)
                        current = null
                    } else if (field != null) {
                        current?.put(field, text.toString().trim())
                        field = null
                    }
            }
        }
    }
}
